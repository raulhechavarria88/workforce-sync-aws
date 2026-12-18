package com.raulh.workforce.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A single CSV row that failed validation during a sync run.
 */
@Entity
@Table(name = "sync_rejection")
public class SyncRejection {

    private static final int MAX_REASON_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sync_run_id", nullable = false, updatable = false)
    private Long syncRunId;

    @Column(name = "line_number", nullable = false, updatable = false)
    private int lineNumber;

    @Column(nullable = false, updatable = false, length = MAX_REASON_LENGTH)
    private String reason;

    protected SyncRejection() {
        // required by JPA
    }

    public SyncRejection(Long syncRunId, int lineNumber, String reason) {
        this.syncRunId = syncRunId;
        this.lineNumber = lineNumber;
        this.reason = reason.length() <= MAX_REASON_LENGTH ? reason : reason.substring(0, MAX_REASON_LENGTH);
    }

    public Long getId() {
        return id;
    }

    public Long getSyncRunId() {
        return syncRunId;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getReason() {
        return reason;
    }
}
