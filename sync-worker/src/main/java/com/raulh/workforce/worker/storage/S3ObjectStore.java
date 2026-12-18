package com.raulh.workforce.worker.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;

import java.io.InputStream;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "s3", matchIfMissing = true)
public class S3ObjectStore implements ObjectStore {

    private final S3Client s3Client;

    public S3ObjectStore(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public InputStream open(String bucket, String key) {
        return s3Client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
    }
}
