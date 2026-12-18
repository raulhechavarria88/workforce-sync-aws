package com.raulh.workforce.worker.ingest;

import com.raulh.workforce.domain.Employee;
import com.raulh.workforce.domain.EmployeeRepository;
import com.raulh.workforce.domain.EmploymentStatus;
import com.raulh.workforce.domain.SyncRejectionRepository;
import com.raulh.workforce.domain.SyncRun;
import com.raulh.workforce.domain.SyncRunRepository;
import com.raulh.workforce.domain.SyncRunStatus;
import com.raulh.workforce.worker.PostgresTestConfiguration;
import com.raulh.workforce.worker.messaging.S3ObjectRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "storage.type=local",
        "worker.polling-enabled=false",
        "worker.batch-size=2",
        "aws.region=us-east-1"
})
@Import(PostgresTestConfiguration.class)
class EmployeeImportServiceIntegrationTest {

    private static final String BUCKET = "inbound";
    private static final String HEADER =
            "employee_id,first_name,last_name,email,department,job_title,status,hire_date,termination_date,updated_at\n";
    private static final Path STORAGE_ROOT = createStorageRoot();

    @Autowired
    private EmployeeImportService importService;

    @Autowired
    private EmployeeRepository employees;

    @Autowired
    private SyncRunRepository syncRuns;

    @Autowired
    private SyncRejectionRepository rejections;

    @DynamicPropertySource
    static void storageRoot(DynamicPropertyRegistry registry) {
        registry.add("storage.local-root", STORAGE_ROOT::toString);
    }

    @BeforeEach
    void cleanDatabase() {
        rejections.deleteAllInBatch();
        syncRuns.deleteAllInBatch();
        employees.deleteAllInBatch();
    }

    @Test
    void importsValidRowsAcrossChunksAndRecordsRejections() throws IOException {
        S3ObjectRef ref = write("batch-1.csv", "etag-1", HEADER
                + "E-1,Ada,Lovelace,ada@example.com,Engineering,Analyst,ACTIVE,2020-01-15,,2026-03-01T10:00:00Z\n"
                + "E-2,Grace,Hopper,grace@example.com,Research,Admiral,ACTIVE,2019-05-01,,2026-03-01T10:00:00Z\n"
                + "E-3,,Missing,missing@example.com,Ops,,ACTIVE,2021-01-01,,2026-03-01T10:00:00Z\n"
                + "E-4,Alan,Turing,alan@example.com,Research,,TERMINATED,2018-02-01,2025-12-31,2026-03-01T10:00:00Z\n");

        ImportResult result = importService.importObject(ref);

        assertThat(result.outcome()).isEqualTo(ImportResult.Outcome.IMPORTED);
        assertThat(result.totalRows()).isEqualTo(4);
        assertThat(result.insertedRows()).isEqualTo(3);
        assertThat(result.rejectedRows()).isEqualTo(1);
        assertThat(employees.count()).isEqualTo(3);
        assertThat(employees.findByExternalId("E-4")).get()
                .extracting(Employee::getStatus, Employee::getTerminationDate)
                .containsExactly(EmploymentStatus.TERMINATED, LocalDate.of(2025, 12, 31));

        SyncRun run = syncRuns.findById(result.syncRunId()).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(SyncRunStatus.COMPLETED);
        assertThat(run.getFinishedAt()).isNotNull();
        assertThat(rejections.findBySyncRunIdOrderByLineNumber(run.getId()))
                .singleElement()
                .satisfies(r -> {
                    assertThat(r.getLineNumber()).isEqualTo(4);
                    assertThat(r.getReason()).isEqualTo("first_name is required");
                });
    }

    @Test
    void skipsRedeliveryOfTheSameObjectVersion() throws IOException {
        S3ObjectRef ref = write("batch-2.csv", "etag-2", HEADER
                + "E-1,Ada,Lovelace,ada@example.com,Engineering,,ACTIVE,2020-01-15,,2026-03-01T10:00:00Z\n");

        ImportResult first = importService.importObject(ref);
        ImportResult second = importService.importObject(ref);

        assertThat(second.outcome()).isEqualTo(ImportResult.Outcome.ALREADY_IMPORTED);
        assertThat(second.syncRunId()).isEqualTo(first.syncRunId());
        assertThat(syncRuns.count()).isEqualTo(1);
    }

    @Test
    void appliesOnlyNewerSnapshots() throws IOException {
        importService.importObject(write("v2.csv", "etag-v2", HEADER
                + "E-1,Ada,Lovelace,ada@example.com,Engineering,Lead,ACTIVE,2020-01-15,,2026-03-02T10:00:00Z\n"));

        ImportResult stale = importService.importObject(write("v1.csv", "etag-v1", HEADER
                + "E-1,Ada,Lovelace,ada@example.com,Engineering,Junior,ACTIVE,2020-01-15,,2026-03-01T10:00:00Z\n"));
        ImportResult newer = importService.importObject(write("v3.csv", "etag-v3", HEADER
                + "E-1,Ada,Byron,ada@example.com,Engineering,Director,ON_LEAVE,2020-01-15,,2026-03-03T10:00:00Z\n"));

        assertThat(stale.skippedRows()).isEqualTo(1);
        assertThat(newer.updatedRows()).isEqualTo(1);
        Employee employee = employees.findByExternalId("E-1").orElseThrow();
        assertThat(employee.getLastName()).isEqualTo("Byron");
        assertThat(employee.getJobTitle()).isEqualTo("Director");
        assertThat(employee.getStatus()).isEqualTo(EmploymentStatus.ON_LEAVE);
    }

    @Test
    void treatsDuplicateRowsInOneFileAsSequentialUpdates() throws IOException {
        ImportResult result = importService.importObject(write("dupes.csv", "etag-d", HEADER
                + "E-9,Old,Name,old@example.com,Ops,,ACTIVE,2020-01-01,,2026-03-01T10:00:00Z\n"
                + "E-9,New,Name,new@example.com,Ops,,ACTIVE,2020-01-01,,2026-03-01T11:00:00Z\n"));

        assertThat(result.insertedRows()).isEqualTo(1);
        assertThat(result.updatedRows()).isEqualTo(1);
        assertThat(employees.findByExternalId("E-9")).get()
                .extracting(Employee::getFirstName).isEqualTo("New");
    }

    @Test
    void marksFileWithWrongHeaderAsFailedWithoutRetrying() throws IOException {
        ImportResult result = importService.importObject(write("bad.csv", "etag-bad", "id,name\n1,Joe\n"));

        assertThat(result.outcome()).isEqualTo(ImportResult.Outcome.REJECTED_FILE);
        SyncRun run = syncRuns.findById(result.syncRunId()).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(SyncRunStatus.FAILED);
        assertThat(run.getErrorMessage()).contains("Unexpected CSV header");
    }

    @Test
    void marksRunFailedAndRethrowsWhenTheObjectCannotBeRead() {
        S3ObjectRef missing = new S3ObjectRef(BUCKET, "does-not-exist.csv", "etag-missing");

        assertThatThrownBy(() -> importService.importObject(missing)).isInstanceOf(ImportFailedException.class);

        SyncRun run = syncRuns.findByBucketAndObjectKeyAndObjectEtag(BUCKET, "does-not-exist.csv", "etag-missing")
                .orElseThrow();
        assertThat(run.getStatus()).isEqualTo(SyncRunStatus.FAILED);
    }

    @Test
    void stripsUtf8ByteOrderMark() throws IOException {
        ImportResult result = importService.importObject(write("bom.csv", "etag-bom", "\uFEFF" + HEADER
                + "E-7,Ada,Lovelace,ada@example.com,Engineering,,ACTIVE,2020-01-15,,2026-03-01T10:00:00Z\n"));

        assertThat(result.insertedRows()).isEqualTo(1);
    }

    private static S3ObjectRef write(String key, String etag, String content) throws IOException {
        Path file = STORAGE_ROOT.resolve(BUCKET).resolve(key);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return new S3ObjectRef(BUCKET, key, etag);
    }

    private static Path createStorageRoot() {
        try {
            return Files.createTempDirectory("workforce-storage");
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
