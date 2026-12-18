package com.raulh.workforce.worker.messaging;

import java.util.Objects;

/**
 * Identifies one version of an S3 object referenced by an event notification.
 */
public record S3ObjectRef(String bucket, String key, String etag) {

    public S3ObjectRef {
        Objects.requireNonNull(bucket, "bucket");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(etag, "etag");
    }
}
