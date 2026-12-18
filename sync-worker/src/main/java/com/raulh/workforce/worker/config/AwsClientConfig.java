package com.raulh.workforce.worker.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

@Configuration(proxyBeanMethods = false)
public class AwsClientConfig {

    @Bean(destroyMethod = "close")
    SqsClient sqsClient(AwsProperties properties) {
        SqsClientBuilder builder = SqsClient.builder();
        if (StringUtils.hasText(properties.region())) {
            builder.region(Region.of(properties.region()));
        }
        if (properties.sqsEndpoint() != null) {
            builder.endpointOverride(properties.sqsEndpoint());
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "storage.type", havingValue = "s3", matchIfMissing = true)
    S3Client s3Client(AwsProperties properties) {
        S3ClientBuilder builder = S3Client.builder().forcePathStyle(properties.s3PathStyle());
        if (StringUtils.hasText(properties.region())) {
            builder.region(Region.of(properties.region()));
        }
        if (properties.s3Endpoint() != null) {
            builder.endpointOverride(properties.s3Endpoint());
        }
        return builder.build();
    }
}
