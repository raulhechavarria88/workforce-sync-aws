package com.raulh.workforce.worker.ingest;

import com.raulh.workforce.domain.EmploymentStatus;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmployeeCsvParserTest {

    private static final String HEADER =
            "employee_id,first_name,last_name,email,department,job_title,status,hire_date,termination_date,updated_at\n";

    private final EmployeeCsvParser parser = new EmployeeCsvParser();

    @Test
    void parsesValidRowAndNormalizesValues() throws IOException {
        List<CsvRow> rows = parseAll(HEADER
                + "E-100, Ada ,Lovelace,ADA@Example.com,Engineering,,active,2020-01-15,,2026-03-01T10:00:00Z\n");

        assertThat(rows).singleElement().isInstanceOfSatisfying(CsvRow.Valid.class, valid -> {
            assertThat(valid.lineNumber()).isEqualTo(2);
            assertThat(valid.snapshot().externalId()).isEqualTo("E-100");
            assertThat(valid.snapshot().firstName()).isEqualTo("Ada");
            assertThat(valid.snapshot().email()).isEqualTo("ada@example.com");
            assertThat(valid.snapshot().jobTitle()).isNull();
            assertThat(valid.snapshot().status()).isEqualTo(EmploymentStatus.ACTIVE);
            assertThat(valid.snapshot().hireDate()).isEqualTo(LocalDate.of(2020, 1, 15));
            assertThat(valid.snapshot().terminationDate()).isNull();
            assertThat(valid.snapshot().sourceUpdatedAt()).isEqualTo(Instant.parse("2026-03-01T10:00:00Z"));
        });
    }

    @Test
    void acceptsQuotedFieldsContainingCommas() throws IOException {
        List<CsvRow> rows = parseAll(HEADER
                + "E-1,Grace,Hopper,grace@example.com,\"Research, Navy\",Rear Admiral,ACTIVE,2019-05-01,,2026-03-01T10:00:00Z\n");

        assertThat(rows).singleElement().isInstanceOfSatisfying(CsvRow.Valid.class,
                valid -> assertThat(valid.snapshot().department()).isEqualTo("Research, Navy"));
    }

    @Test
    void rejectsRowsWithMissingRequiredFields() throws IOException {
        List<CsvRow> rows = parseAll(HEADER + "E-2,,Smith,,Ops,,ACTIVE,2020-01-01,,2026-03-01T10:00:00Z\n");

        assertThat(rows).singleElement().isInstanceOfSatisfying(CsvRow.Rejected.class, rejected -> {
            assertThat(rejected.lineNumber()).isEqualTo(2);
            assertThat(rejected.reason()).contains("first_name is required").contains("email is required");
        });
    }

    @Test
    void collectsEveryFormatErrorForARow() throws IOException {
        List<CsvRow> rows = parseAll(HEADER
                + "bad id!,Joe,Smith,not-an-email,Ops,,RETIRED,01/02/2020,,yesterday\n");

        assertThat(rows).singleElement().isInstanceOfSatisfying(CsvRow.Rejected.class, rejected ->
                assertThat(rejected.reason())
                        .contains("employee_id must be")
                        .contains("email is not a valid address")
                        .contains("status must be one of")
                        .contains("hire_date must be an ISO date")
                        .contains("updated_at must be an ISO-8601 instant"));
    }

    @Test
    void rejectsTerminationBeforeHireAndTerminatedWithoutDate() throws IOException {
        List<CsvRow> rows = parseAll(HEADER
                + "E-3,Joe,Smith,joe@example.com,Ops,,TERMINATED,2020-01-01,2019-12-31,2026-03-01T10:00:00Z\n"
                + "E-4,Ann,Lee,ann@example.com,Ops,,TERMINATED,2020-01-01,,2026-03-01T10:00:00Z\n");

        assertThat(rows).hasSize(2);
        assertThat(((CsvRow.Rejected) rows.get(0)).reason()).isEqualTo("termination_date is before hire_date");
        assertThat(((CsvRow.Rejected) rows.get(1)).reason())
                .isEqualTo("termination_date is required when status is TERMINATED");
    }

    @Test
    void rejectsRowsWithWrongColumnCount() throws IOException {
        List<CsvRow> rows = parseAll(HEADER + "E-5,Joe,Smith\n");

        assertThat(rows).singleElement().isInstanceOfSatisfying(CsvRow.Rejected.class,
                rejected -> assertThat(rejected.reason()).isEqualTo("expected 10 columns but found 3"));
    }

    @Test
    void emitsRowsInChunksOfTheRequestedSize() throws IOException {
        StringBuilder csv = new StringBuilder(HEADER);
        for (int i = 0; i < 5; i++) {
            csv.append("E-%d,First,Last,user%d@example.com,Ops,,ACTIVE,2020-01-01,,2026-03-01T10:00:00Z\n"
                    .formatted(i, i));
        }
        List<Integer> chunkSizes = new ArrayList<>();

        parser.parse(new StringReader(csv.toString()), 2, chunk -> chunkSizes.add(chunk.size()));

        assertThat(chunkSizes).containsExactly(2, 2, 1);
    }

    @Test
    void failsTheWholeFileWhenTheHeaderIsWrong() {
        assertThatThrownBy(() -> parseAll("id,name\n1,Joe\n"))
                .isInstanceOf(EmployeeCsvParser.InvalidFileException.class)
                .hasMessageContaining("Unexpected CSV header");
    }

    private List<CsvRow> parseAll(String csv) throws IOException {
        List<CsvRow> rows = new ArrayList<>();
        parser.parse(new StringReader(csv), 100, rows::addAll);
        return rows;
    }
}
