package com.raulh.workforce.worker.ingest;

/**
 * Transient import failure; the triggering message should be retried.
 */
public class ImportFailedException extends RuntimeException {

    public ImportFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
