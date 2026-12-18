package com.raulh.workforce.worker.messaging;

import com.raulh.workforce.domain.EmployeeRepository;
import com.raulh.workforce.domain.SyncRunRepository;
import com.raulh.workforce.domain.SyncRunStatus;
import com.raulh.workforce.worker.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end check of the consumer against ElasticMQ, an SQS-compatible broker.
 */
@Testcontainers
@SpringBootTest(properties = {
        "storage.type=local",
        "worker.polling-enabled=true",
        "worker.wait-time-seconds=1",
        "aws.region=us-east-1"
})
@Import(PostgresTestConfiguration.class)
class SqsQueueConsumerIntegrationTest {

    private static final String QUEUE = "employee-file-events";
    private static final Path STORAGE_ROOT = createStorageRoot();

    static {
        // ElasticMQ accepts any credentials; the SDK still requires some to sign requests.
        System.setProperty("aws.accessKeyId", "test");
        System.setProperty("aws.secretAccessKey", "test");
    }

    @Container
    static final GenericContainer<?> elasticMq = new GenericContainer<>("softwaremill/elasticmq-native:1.6.15")
            .withExposedPorts(9324)
            .waitingFor(Wait.forListeningPort());

    @Autowired
    private SqsClient sqsClient;

    @Autowired
    private EmployeeRepository employees;

    @Autowired
    private SyncRunRepository syncRuns;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String endpoint = "http://%s:%d".formatted(elasticMq.getHost(), elasticMq.getMappedPort(9324));
        String queueUrl = createQueue(endpoint);
        registry.add("aws.sqs-endpoint", () -> endpoint);
        registry.add("worker.queue-url", () -> queueUrl);
        registry.add("storage.local-root", STORAGE_ROOT::toString);
    }

    @Test
    void importsTheFileAndDeletesTheMessage() throws IOException {
        Path file = STORAGE_ROOT.resolve("inbound/employees.csv");
        Files.createDirectories(file.getParent());
        Files.writeString(file, """
                employee_id,first_name,last_name,email,department,job_title,status,hire_date,termination_date,updated_at
                E-500,Katherine,Johnson,katherine@example.com,Flight Research,Mathematician,ACTIVE,2015-06-01,,2026-03-01T10:00:00Z
                """, StandardCharsets.UTF_8);
        String queueUrl = sqsClient.getQueueUrl(b -> b.queueName(QUEUE)).queueUrl();

        sqsClient.sendMessage(b -> b.queueUrl(queueUrl).messageBody("""
                {"Records":[{"eventName":"ObjectCreated:Put",
                  "s3":{"bucket":{"name":"inbound"},"object":{"key":"employees.csv","eTag":"e1","size":10}}}]}
                """));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(employees.findByExternalId("E-500")).isPresent();
            assertThat(syncRuns.findAll()).singleElement()
                    .extracting(run -> run.getStatus()).isEqualTo(SyncRunStatus.COMPLETED);
            assertThat(approximateMessages(queueUrl)).isZero();
        });
    }

    private int approximateMessages(String queueUrl) {
        Map<QueueAttributeName, String> attributes = sqsClient.getQueueAttributes(b -> b
                        .queueUrl(queueUrl)
                        .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES,
                                QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE))
                .attributes();
        return Integer.parseInt(attributes.get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES))
                + Integer.parseInt(attributes.get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE));
    }

    private static String createQueue(String endpoint) {
        try (SqsClient client = SqsClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
                .build()) {
            return client.createQueue(b -> b.queueName(QUEUE)).queueUrl();
        }
    }

    private static Path createStorageRoot() {
        try {
            return Files.createTempDirectory("workforce-sqs");
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
