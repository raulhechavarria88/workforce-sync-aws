package com.raulh.workforce.worker.messaging;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts object references from S3 event notifications delivered directly to SQS.
 *
 * <p>S3 URL-encodes object keys in notifications (spaces become {@code +}), so keys are decoded here.
 * The {@code s3:TestEvent} that S3 sends when a notification is configured yields an empty list.
 */
@Component
public class S3EventParser {

    private static final String OBJECT_CREATED_PREFIX = "ObjectCreated:";

    private final ObjectMapper objectMapper;

    public S3EventParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<S3ObjectRef> parse(String messageBody) {
        JsonNode root;
        try {
            root = objectMapper.readTree(messageBody);
        } catch (JacksonException ex) {
            throw new InvalidEventException("Message body is not valid JSON", ex);
        }
        JsonNode records = root.path("Records");
        if (!records.isArray()) {
            if ("s3:TestEvent".equals(root.path("Event").asString(null))) {
                return List.of();
            }
            throw new InvalidEventException("Message is not an S3 event notification");
        }

        List<S3ObjectRef> refs = new ArrayList<>(records.size());
        for (JsonNode event : records) {
            String eventName = event.path("eventName").asString("");
            if (!eventName.startsWith(OBJECT_CREATED_PREFIX)) {
                continue;
            }
            String bucket = requiredText(event.path("s3").path("bucket").path("name"), "s3.bucket.name");
            String rawKey = requiredText(event.path("s3").path("object").path("key"), "s3.object.key");
            String etag = requiredText(event.path("s3").path("object").path("eTag"), "s3.object.eTag");
            refs.add(new S3ObjectRef(bucket, URLDecoder.decode(rawKey, StandardCharsets.UTF_8), etag));
        }
        return List.copyOf(refs);
    }

    private static String requiredText(JsonNode node, String field) {
        String value = node.asString(null);
        if (value == null || value.isBlank()) {
            throw new InvalidEventException("S3 event is missing " + field);
        }
        return value;
    }

    public static class InvalidEventException extends RuntimeException {

        public InvalidEventException(String message) {
            super(message);
        }

        public InvalidEventException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
