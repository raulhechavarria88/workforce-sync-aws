package com.raulh.workforce.api;

import com.raulh.workforce.domain.Employee;
import com.raulh.workforce.domain.EmployeeRepository;
import com.raulh.workforce.domain.EmployeeSnapshot;
import com.raulh.workforce.domain.EmploymentStatus;
import com.raulh.workforce.domain.SyncRejection;
import com.raulh.workforce.domain.SyncRejectionRepository;
import com.raulh.workforce.domain.SyncRun;
import com.raulh.workforce.domain.SyncRunRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the full application against PostgreSQL, including the Flyway migrations and Hibernate schema validation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(EmployeeApiIntegrationTest.Containers.class)
class EmployeeApiIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17-alpine");
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmployeeRepository employees;

    @Autowired
    private SyncRunRepository syncRuns;

    @Autowired
    private SyncRejectionRepository rejections;

    @BeforeEach
    void seed() {
        rejections.deleteAllInBatch();
        syncRuns.deleteAllInBatch();
        employees.deleteAllInBatch();
        employees.save(employee("E-1", "Ada", "Lovelace", "Engineering", EmploymentStatus.ACTIVE));
        employees.save(employee("E-2", "Grace", "Hopper", "Research", EmploymentStatus.ACTIVE));
        employees.save(employee("E-3", "Alan", "Turing", "engineering", EmploymentStatus.ON_LEAVE));
    }

    @Test
    void filtersByDepartmentIgnoringCaseAndSortsByName() throws Exception {
        mockMvc.perform(get("/api/v1/employees").param("department", "ENGINEERING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].lastName").value("Lovelace"))
                .andExpect(jsonPath("$.content[1].lastName").value("Turing"));
    }

    @Test
    void filtersByDepartmentAndStatus() throws Exception {
        mockMvc.perform(get("/api/v1/employees").param("department", "engineering").param("status", "ON_LEAVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeId").value("E-3"));
    }

    @Test
    void returnsSyncRunWithRejections() throws Exception {
        SyncRun run = new SyncRun("inbound", "employees.csv", "etag-1", Instant.parse("2026-03-01T10:00:00Z"));
        run.complete(3, 2, 0, 0, 1, Instant.parse("2026-03-01T10:00:05Z"));
        Long runId = syncRuns.save(run).getId();
        rejections.save(new SyncRejection(runId, 4, "email is not a valid address"));

        mockMvc.perform(get("/api/v1/sync-runs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(runId))
                .andExpect(jsonPath("$.content[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.content[0].rejections").doesNotExist());

        mockMvc.perform(get("/api/v1/sync-runs/{id}", runId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedRows").value(1))
                .andExpect(jsonPath("$.rejections[0].lineNumber").value(4))
                .andExpect(jsonPath("$.rejections[0].reason").value("email is not a valid address"));
    }

    @Test
    void returnsNotFoundForUnknownSyncRun() throws Exception {
        mockMvc.perform(get("/api/v1/sync-runs/{id}", 999_999))
                .andExpect(status().isNotFound());
    }

    @Test
    void exposesHealthEndpoint() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private static Employee employee(String id, String first, String last, String department,
                                     EmploymentStatus status) {
        Employee employee = new Employee(id);
        employee.applyIfNewer(new EmployeeSnapshot(id, first, last, first.toLowerCase() + "@example.com",
                department, null, status, LocalDate.of(2020, 1, 1), null,
                Instant.parse("2026-03-01T10:00:00Z")), Instant.parse("2026-03-01T10:00:00Z"));
        return employee;
    }
}
