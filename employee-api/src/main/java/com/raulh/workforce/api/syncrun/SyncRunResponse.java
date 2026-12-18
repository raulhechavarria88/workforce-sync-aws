package com.raulh.workforce.api.syncrun;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.raulh.workforce.domain.SyncRejection;
import com.raulh.workforce.domain.SyncRun;
import com.raulh.workforce.domain.SyncRunStatus;

import java.time.Instant;
import java.util.List;

public record SyncRunResponse(
        Long id,
        String bucket,
        String objectKey,
        SyncRunStatus status,
        int totalRows,
        int insertedRows,
        int updatedRows,
        int skippedRows,
        int rejectedRows,
        String errorMessage,
        Instant startedAt,
        Instant finishedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<Rejection> rejections) {

    public record Rejection(int lineNumber, String reason) {
    }

    static SyncRunResponse summary(SyncRun run) {
        return of(run, null);
    }

    static SyncRunResponse detail(SyncRun run, List<SyncRejection> rejections) {
        return of(run, rejections.stream().map(r -> new Rejection(r.getLineNumber(), r.getReason())).toList());
    }

    private static SyncRunResponse of(SyncRun run, List<Rejection> rejections) {
        return new SyncRunResponse(
                run.getId(),
                run.getBucket(),
                run.getObjectKey(),
                run.getStatus(),
                run.getTotalRows(),
                run.getInsertedRows(),
                run.getUpdatedRows(),
                run.getSkippedRows(),
                run.getRejectedRows(),
                run.getErrorMessage(),
                run.getStartedAt(),
                run.getFinishedAt(),
                rejections);
    }
}
