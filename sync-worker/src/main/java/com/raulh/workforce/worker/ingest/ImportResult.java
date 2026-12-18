package com.raulh.workforce.worker.ingest;

/**
 * Summary of one import attempt.
 */
public record ImportResult(
        Outcome outcome,
        Long syncRunId,
        int totalRows,
        int insertedRows,
        int updatedRows,
        int skippedRows,
        int rejectedRows) {

    public enum Outcome {
        /** The file was processed and its rows applied. */
        IMPORTED,
        /** The same object version was already imported, typically an SQS redelivery. */
        ALREADY_IMPORTED,
        /** The file itself is unusable (for example a wrong header) and will not be retried. */
        REJECTED_FILE
    }

    static ImportResult alreadyImported(Long syncRunId) {
        return new ImportResult(Outcome.ALREADY_IMPORTED, syncRunId, 0, 0, 0, 0, 0);
    }

    static ImportResult rejectedFile(Long syncRunId) {
        return new ImportResult(Outcome.REJECTED_FILE, syncRunId, 0, 0, 0, 0, 0);
    }
}
