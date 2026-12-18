package com.raulh.workforce.worker.messaging;

import com.raulh.workforce.worker.config.WorkerProperties;
import com.raulh.workforce.worker.ingest.EmployeeImportService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.MessageSystemAttributeName;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

import java.time.Duration;
import java.util.List;

/**
 * Long-polls the inbound queue on a virtual thread and hands every S3 notification to the importer.
 *
 * <p>A message is deleted only after all of its objects were imported. On failure the message becomes
 * visible again once its visibility timeout expires and, after the queue's {@code maxReceiveCount},
 * the redrive policy moves it to the dead-letter queue.
 */
@Component
@ConditionalOnProperty(name = "worker.polling-enabled", havingValue = "true")
public class SqsQueueConsumer implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(SqsQueueConsumer.class);
    private static final Duration SHUTDOWN_GRACE = Duration.ofSeconds(30);

    private final SqsClient sqsClient;
    private final S3EventParser eventParser;
    private final EmployeeImportService importService;
    private final WorkerProperties properties;
    private final Counter processedCounter;
    private final Counter failedCounter;

    private volatile boolean running;
    private Thread pollerThread;

    public SqsQueueConsumer(SqsClient sqsClient,
                            S3EventParser eventParser,
                            EmployeeImportService importService,
                            WorkerProperties properties,
                            MeterRegistry meterRegistry) {
        Assert.hasText(properties.queueUrl(), "worker.queue-url must be set when polling is enabled");
        this.sqsClient = sqsClient;
        this.eventParser = eventParser;
        this.importService = importService;
        this.properties = properties;
        this.processedCounter = meterRegistry.counter("workforce.sqs.messages", "outcome", "processed");
        this.failedCounter = meterRegistry.counter("workforce.sqs.messages", "outcome", "failed");
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        pollerThread = Thread.ofVirtual().name("sqs-consumer").start(this::pollLoop);
        log.info("SQS consumer started for {}", properties.queueUrl());
    }

    @Override
    public synchronized void stop() {
        running = false;
        if (pollerThread != null) {
            // Let the in-flight receive call and message finish so no import is cut off mid-transaction.
            try {
                if (!pollerThread.join(SHUTDOWN_GRACE.plusSeconds(properties.waitTimeSeconds()))) {
                    pollerThread.interrupt();
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            pollerThread = null;
        }
        log.info("SQS consumer stopped");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void pollLoop() {
        while (running) {
            try {
                receive().forEach(this::handle);
            } catch (SdkException ex) {
                if (!running) {
                    return;
                }
                log.warn("Failed to receive messages from SQS, retrying in {}", properties.errorBackoff(), ex);
                sleep();
            }
        }
    }

    private List<Message> receive() {
        ReceiveMessageRequest request = ReceiveMessageRequest.builder()
                .queueUrl(properties.queueUrl())
                .maxNumberOfMessages(properties.maxMessages())
                .waitTimeSeconds(properties.waitTimeSeconds())
                .messageSystemAttributeNames(MessageSystemAttributeName.APPROXIMATE_RECEIVE_COUNT)
                .build();
        return sqsClient.receiveMessage(request).messages();
    }

    /**
     * Processes one message. Package-private so tests can drive it without the polling thread.
     */
    void handle(Message message) {
        try {
            for (S3ObjectRef ref : eventParser.parse(message.body())) {
                importService.importObject(ref);
            }
            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(properties.queueUrl())
                    .receiptHandle(message.receiptHandle())
                    .build());
            processedCounter.increment();
        } catch (RuntimeException ex) {
            failedCounter.increment();
            log.error("Failed to process message {} (receive count {}), leaving it for redelivery",
                    message.messageId(),
                    message.attributes().get(MessageSystemAttributeName.APPROXIMATE_RECEIVE_COUNT),
                    ex);
        }
    }

    private void sleep() {
        try {
            Thread.sleep(properties.errorBackoff());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
