package com.raulh.workforce.worker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * AWS client settings. Endpoint overrides are only used for local development against emulators.
 *
 * @param region           AWS region; when blank the SDK default region provider chain is used
 * @param sqsEndpoint      optional SQS endpoint override
 * @param s3Endpoint       optional S3 endpoint override
 * @param s3PathStyle      force path-style S3 addressing, required by most S3 emulators
 */
@ConfigurationProperties(prefix = "aws")
public record AwsProperties(String region, URI sqsEndpoint, URI s3Endpoint, boolean s3PathStyle) {
}
