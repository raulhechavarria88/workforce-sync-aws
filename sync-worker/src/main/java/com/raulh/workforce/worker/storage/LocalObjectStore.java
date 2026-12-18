package com.raulh.workforce.worker.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * File-system backed store for local development, laid out as {@code <root>/<bucket>/<key>}.
 */
@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "local")
public class LocalObjectStore implements ObjectStore {

    private final Path root;

    public LocalObjectStore(@Value("${storage.local-root}") Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    public InputStream open(String bucket, String key) throws IOException {
        Path resolved = root.resolve(bucket).resolve(key).normalize();
        if (!resolved.startsWith(root)) {
            throw new IOException("Object path escapes the storage root: " + bucket + "/" + key);
        }
        return Files.newInputStream(resolved);
    }
}
