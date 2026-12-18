package com.raulh.workforce.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

/**
 * Audit record for the import of one S3 object version.
 */
@Entity
@Table(name = "sync_run")
public class SyncRun {

    private static final int MAX_ERROR_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 63)
    private String bucket;

    @Column(name = "object_key", nullable = false, updatable = false, length = 1024)
    private String objectKey;

    @Column(name = "object_etag", nullable = false, updatable = false, length = 128)
    private String objectEtag;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SyncRunStatus status;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "inserted_rows", nullable = false)
    private int insertedRows;

    @Column(name = "updated_rows", nullable = false)
    private int updatedRows;

    @Column(name = "skipped_rows", nullable = false)
    private int skippedRows;

    @Column(name = "rejected_rows", nullable = false)
    private int rejectedRows;

    @Column(name = "error_message", length = MAX_ERROR_LENGTH)
    private String errorMessage;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected SyncRun() {
        // required by JPA
    }

    public SyncRun(String bucket, String objectKey, String objectEtag, Instant startedAt) {
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.objectKey = Objects.requireNonNull(objectKey, "objectKey");
        this.objectEtag = Objects.requireNonNull(objectEtag, "objectEtag");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
        this.status = SyncRunStatus.RUNNING;
    }

    public void restart(Instant now) {
        this.status = SyncRunStatus.RUNNING;
        this.totalRows = 0;
        this.insertedRows = 0;
        this.updatedRows = 0;
        this.skippedRows = 0;
        this.rejectedRows = 0;
        this.errorMessage = null;
        this.startedAt = now;
        this.finishedAt = null;
    }

    public void complete(int total, int inserted, int updated, int skipped, int rejected, Instant now) {
        this.status = SyncRunStatus.COMPLETED;
        this.totalRows = total;
        this.insertedRows = inserted;
        this.updatedRows = updated;
        this.skippedRows = skipped;
        this.rejectedRows = rejected;
        this.finishedAt = now;
    }

    public void fail(String message, Instant now) {
        this.status = SyncRunStatus.FAILED;
        this.errorMessage = message == null || message.length() <= MAX_ERROR_LENGTH
                ? message
                : message.substring(0, MAX_ERROR_LENGTH);
        this.finishedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getBucket() {
        return bucket;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getObjectEtag() {
        return objectEtag;
    }

    public SyncRunStatus getStatus() {
        return status;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getInsertedRows() {
        return insertedRows;
    }

    public int getUpdatedRows() {
        return updatedRows;
    }

    public int getSkippedRows() {
        return skippedRows;
    }

    public int getRejectedRows() {
        return rejectedRows;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
