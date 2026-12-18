package com.raulh.workforce.worker.ingest;

import com.raulh.workforce.domain.EmployeeSnapshot;

/**
 * Outcome of parsing a single CSV data row: either a valid snapshot or a rejection reason.
 */
public sealed interface CsvRow {

    int lineNumber();

    record Valid(int lineNumber, EmployeeSnapshot snapshot) implements CsvRow {
    }

    record Rejected(int lineNumber, String reason) implements CsvRow {
    }
}
