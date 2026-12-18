package com.raulh.workforce.worker.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Tuning for the SQS consumer and the import pipeline.
 *
 * @param queueUrl          URL of the queue that receives S3 object-created notifications
 * @param pollingEnabled    whether the background SQS consumer starts with the application
 * @param maxMessages       messages requested per receive call (SQS allows 1 to 10)
 * @param waitTimeSeconds   long-polling wait per receive call (SQS allows 0 to 20)
 * @param batchSize         rows committed per database transaction
 * @param errorBackoff      pause after an unexpected SQS error before polling again
 */
@Validated
@ConfigurationProperties(prefix = "worker")
public record WorkerProperties(
        String queueUrl,
        boolean pollingEnabled,
        @Min(1) @Max(10) int maxMessages,
        @Min(0) @Max(20) int waitTimeSeconds,
        @Min(1) @Max(5000) int batchSize,
        @NotNull Duration errorBackoff) {
}
