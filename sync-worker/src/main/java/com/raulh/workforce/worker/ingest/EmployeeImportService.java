package com.raulh.workforce.worker.ingest;

import com.raulh.workforce.domain.Employee;
import com.raulh.workforce.domain.EmployeeRepository;
import com.raulh.workforce.domain.EmployeeSnapshot;
import com.raulh.workforce.domain.SyncRejection;
import com.raulh.workforce.domain.SyncRejectionRepository;
import com.raulh.workforce.domain.SyncRun;
import com.raulh.workforce.domain.SyncRunRepository;
import com.raulh.workforce.domain.SyncRunStatus;
import com.raulh.workforce.worker.config.WorkerProperties;
import com.raulh.workforce.worker.messaging.S3ObjectRef;
import com.raulh.workforce.worker.storage.ObjectStore;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Imports one HR extract from object storage into the employee table.
 *
 * <p>Guarantees:
 * <ul>
 *   <li><b>Idempotent per object version</b>: a completed {@link SyncRun} for the same bucket, key and ETag
 *       short-circuits SQS redeliveries.</li>
 *   <li><b>Last writer wins per employee</b>: a row is applied only when its {@code updated_at} is newer
 *       than the stored value, so out-of-order files cannot overwrite fresher data.</li>
 *   <li><b>Bounded transactions</b>: rows are committed in chunks of {@code worker.batch-size}; a retried
 *       file re-applies committed chunks as no-ops because of the rule above.</li>
 * </ul>
 */
@Service
public class EmployeeImportService {

    private static final Logger log = LoggerFactory.getLogger(EmployeeImportService.class);
    private static final char BYTE_ORDER_MARK = '\uFEFF';

    private final ObjectStore objectStore;
    private final EmployeeCsvParser parser;
    private final EmployeeRepository employees;
    private final SyncRunRepository syncRuns;
    private final SyncRejectionRepository rejections;
    private final TransactionTemplate transactionTemplate;
    private final WorkerProperties properties;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public EmployeeImportService(ObjectStore objectStore,
                                 EmployeeCsvParser parser,
                                 EmployeeRepository employees,
                                 SyncRunRepository syncRuns,
                                 SyncRejectionRepository rejections,
                                 TransactionTemplate transactionTemplate,
                                 WorkerProperties properties,
                                 MeterRegistry meterRegistry,
                                 Clock clock) {
        this.objectStore = objectStore;
        this.parser = parser;
        this.employees = employees;
        this.syncRuns = syncRuns;
        this.rejections = rejections;
        this.transactionTemplate = transactionTemplate;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    public ImportResult importObject(S3ObjectRef ref) {
        SyncRun run = transactionTemplate.execute(status -> startRun(ref));
        if (run.getStatus() == SyncRunStatus.COMPLETED) {
            log.info("Skipping s3://{}/{} ({}), already imported by run {}",
                    ref.bucket(), ref.key(), ref.etag(), run.getId());
            return ImportResult.alreadyImported(run.getId());
        }

        Long runId = run.getId();
        RowCounts counts = new RowCounts();
        try (Reader reader = openReader(ref)) {
            parser.parse(reader, properties.batchSize(),
                    chunk -> transactionTemplate.executeWithoutResult(status -> applyChunk(runId, chunk, counts)));
        } catch (EmployeeCsvParser.InvalidFileException ex) {
            markFailed(runId, ex.getMessage());
            log.warn("Rejected s3://{}/{}: {}", ref.bucket(), ref.key(), ex.getMessage());
            meterRegistry.counter("workforce.import.files", "outcome", "rejected").increment();
            return ImportResult.rejectedFile(runId);
        } catch (IOException | RuntimeException ex) {
            markFailed(runId, ex.toString());
            meterRegistry.counter("workforce.import.files", "outcome", "failed").increment();
            throw new ImportFailedException("Import of s3://%s/%s failed".formatted(ref.bucket(), ref.key()), ex);
        }

        transactionTemplate.executeWithoutResult(status -> syncRuns.findById(runId).orElseThrow()
                .complete(counts.total, counts.inserted, counts.updated, counts.skipped, counts.rejected,
                        clock.instant()));
        meterRegistry.counter("workforce.import.files", "outcome", "imported").increment();
        log.info("Imported s3://{}/{} in run {}: total={} inserted={} updated={} skipped={} rejected={}",
                ref.bucket(), ref.key(), runId,
                counts.total, counts.inserted, counts.updated, counts.skipped, counts.rejected);
        return new ImportResult(ImportResult.Outcome.IMPORTED, runId,
                counts.total, counts.inserted, counts.updated, counts.skipped, counts.rejected);
    }

    private SyncRun startRun(S3ObjectRef ref) {
        Instant now = clock.instant();
        return syncRuns.findByBucketAndObjectKeyAndObjectEtag(ref.bucket(), ref.key(), ref.etag())
                .map(existing -> {
                    if (existing.getStatus() != SyncRunStatus.COMPLETED) {
                        rejections.deleteBySyncRunId(existing.getId());
                        existing.restart(now);
                    }
                    return existing;
                })
                .orElseGet(() -> syncRuns.save(new SyncRun(ref.bucket(), ref.key(), ref.etag(), now)));
    }

    private void applyChunk(Long runId, List<CsvRow> chunk, RowCounts counts) {
        Instant now = clock.instant();
        List<EmployeeSnapshot> snapshots = new ArrayList<>(chunk.size());
        List<SyncRejection> rejected = new ArrayList<>();
        for (CsvRow row : chunk) {
            switch (row) {
                case CsvRow.Valid valid -> snapshots.add(valid.snapshot());
                case CsvRow.Rejected invalid -> rejected.add(new SyncRejection(runId, invalid.lineNumber(), invalid.reason()));
            }
        }

        Map<String, Employee> byExternalId = employees.findByExternalIdIn(
                        snapshots.stream().map(EmployeeSnapshot::externalId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Employee::getExternalId, Function.identity()));

        int inserted = 0;
        int updated = 0;
        int skipped = 0;
        Map<String, Employee> created = new HashMap<>();
        for (EmployeeSnapshot snapshot : snapshots) {
            Employee employee = byExternalId.get(snapshot.externalId());
            boolean isNew = employee == null;
            if (isNew) {
                employee = new Employee(snapshot.externalId());
                byExternalId.put(snapshot.externalId(), employee);
                created.put(snapshot.externalId(), employee);
            }
            if (!employee.applyIfNewer(snapshot, now)) {
                skipped++;
            } else if (isNew) {
                inserted++;
            } else {
                updated++;
            }
        }
        employees.saveAll(created.values());
        rejections.saveAll(rejected);

        // Counters are only advanced after the chunk's writes are flushed without error.
        employees.flush();
        counts.add(chunk.size(), inserted, updated, skipped, rejected.size());
    }

    private void markFailed(Long runId, String message) {
        try {
            transactionTemplate.executeWithoutResult(status -> syncRuns.findById(runId).orElseThrow()
                    .fail(message, clock.instant()));
        } catch (RuntimeException ex) {
            log.error("Could not mark sync run {} as failed", runId, ex);
        }
    }

    private Reader openReader(S3ObjectRef ref) throws IOException {
        InputStream stream = objectStore.open(ref.bucket(), ref.key());
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        try {
            reader.mark(1);
            if (reader.read() != BYTE_ORDER_MARK) {
                reader.reset();
            }
            return reader;
        } catch (IOException ex) {
            reader.close();
            throw ex;
        }
    }

    private static final class RowCounts {
        private int total;
        private int inserted;
        private int updated;
        private int skipped;
        private int rejected;

        void add(int total, int inserted, int updated, int skipped, int rejected) {
            this.total += total;
            this.inserted += inserted;
            this.updated += updated;
            this.skipped += skipped;
            this.rejected += rejected;
        }
    }
}
