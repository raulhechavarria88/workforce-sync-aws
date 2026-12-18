package com.raulh.workforce.worker.ingest;

import com.raulh.workforce.domain.EmployeeSnapshot;
import com.raulh.workforce.domain.EmploymentStatus;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Streams the HR employee extract and validates each row without loading the whole file into memory.
 *
 * <p>Expected header: {@code employee_id,first_name,last_name,email,department,job_title,status,
 * hire_date,termination_date,updated_at}. Dates use ISO-8601 ({@code 2026-01-31}) and
 * {@code updated_at} is an ISO-8601 instant ({@code 2026-01-31T14:05:00Z}).
 */
@Component
public class EmployeeCsvParser {

    static final List<String> HEADERS = List.of(
            "employee_id", "first_name", "last_name", "email", "department",
            "job_title", "status", "hire_date", "termination_date", "updated_at");

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern EXTERNAL_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");
    private static final Set<String> REQUIRED = Set.of(
            "employee_id", "first_name", "last_name", "email", "status", "hire_date", "updated_at");

    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .get();

    /**
     * Parses the extract and emits rows in chunks of at most {@code chunkSize}.
     *
     * @throws InvalidFileException when the header does not match the expected layout
     */
    public void parse(Reader reader, int chunkSize, Consumer<List<CsvRow>> chunkConsumer) throws IOException {
        try (CSVParser parser = FORMAT.parse(reader)) {
            verifyHeader(parser.getHeaderNames());
            List<CsvRow> chunk = new ArrayList<>(chunkSize);
            Iterator<CSVRecord> records = parser.iterator();
            while (hasNext(records)) {
                chunk.add(toRow(records.next()));
                if (chunk.size() == chunkSize) {
                    chunkConsumer.accept(List.copyOf(chunk));
                    chunk.clear();
                }
            }
            if (!chunk.isEmpty()) {
                chunkConsumer.accept(List.copyOf(chunk));
            }
        }
    }

    private static boolean hasNext(Iterator<CSVRecord> records) throws IOException {
        try {
            return records.hasNext();
        } catch (UncheckedIOException ex) {
            throw ex.getCause();
        }
    }

    private static void verifyHeader(List<String> actual) {
        List<String> normalized = actual.stream().map(h -> h.toLowerCase(Locale.ROOT)).toList();
        if (!normalized.equals(HEADERS)) {
            throw new InvalidFileException("Unexpected CSV header " + actual + ", expected " + HEADERS);
        }
    }

    private static CsvRow toRow(CSVRecord record) {
        int lineNumber = Math.toIntExact(record.getRecordNumber() + 1);
        if (!record.isConsistent()) {
            return new CsvRow.Rejected(lineNumber,
                    "expected %d columns but found %d".formatted(HEADERS.size(), record.size()));
        }
        List<String> errors = new ArrayList<>();
        for (String column : REQUIRED) {
            if (record.get(column).isEmpty()) {
                errors.add(column + " is required");
            }
        }
        if (!errors.isEmpty()) {
            return new CsvRow.Rejected(lineNumber, String.join("; ", errors));
        }

        String externalId = record.get("employee_id");
        if (!EXTERNAL_ID.matcher(externalId).matches()) {
            errors.add("employee_id must be 1-64 letters, digits, '-' or '_'");
        }
        String email = record.get("email").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches() || email.length() > 254) {
            errors.add("email is not a valid address");
        }
        EmploymentStatus status = parseStatus(record.get("status"), errors);
        LocalDate hireDate = parseDate(record.get("hire_date"), "hire_date", errors);
        LocalDate terminationDate = record.get("termination_date").isEmpty()
                ? null
                : parseDate(record.get("termination_date"), "termination_date", errors);
        Instant updatedAt = parseInstant(record.get("updated_at"), errors);

        checkLength(record, "first_name", 100, errors);
        checkLength(record, "last_name", 100, errors);
        checkLength(record, "department", 100, errors);
        checkLength(record, "job_title", 150, errors);

        if (hireDate != null && terminationDate != null && terminationDate.isBefore(hireDate)) {
            errors.add("termination_date is before hire_date");
        }
        if (status == EmploymentStatus.TERMINATED && terminationDate == null && errors.isEmpty()) {
            errors.add("termination_date is required when status is TERMINATED");
        }
        if (!errors.isEmpty()) {
            return new CsvRow.Rejected(lineNumber, String.join("; ", errors));
        }

        return new CsvRow.Valid(lineNumber, new EmployeeSnapshot(
                externalId,
                record.get("first_name"),
                record.get("last_name"),
                email,
                blankToNull(record.get("department")),
                blankToNull(record.get("job_title")),
                status,
                hireDate,
                terminationDate,
                updatedAt));
    }

    private static EmploymentStatus parseStatus(String value, List<String> errors) {
        try {
            return EmploymentStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            errors.add("status must be one of ACTIVE, ON_LEAVE, TERMINATED");
            return null;
        }
    }

    private static LocalDate parseDate(String value, String column, List<String> errors) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            errors.add(column + " must be an ISO date (yyyy-MM-dd)");
            return null;
        }
    }

    private static Instant parseInstant(String value, List<String> errors) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ex) {
            errors.add("updated_at must be an ISO-8601 instant");
            return null;
        }
    }

    private static void checkLength(CSVRecord record, String column, int max, List<String> errors) {
        if (record.get(column).length() > max) {
            errors.add(column + " exceeds " + max + " characters");
        }
    }

    private static String blankToNull(String value) {
        return value.isEmpty() ? null : value;
    }

    public static class InvalidFileException extends RuntimeException {

        public InvalidFileException(String message) {
            super(message);
        }
    }
}
