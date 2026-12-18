package com.raulh.workforce.api.employee;

import com.raulh.workforce.api.web.NotFoundException;
import com.raulh.workforce.domain.Employee;
import com.raulh.workforce.domain.EmployeeSnapshot;
import com.raulh.workforce.domain.EmploymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EmployeeController.class)
class EmployeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeQueryService queryService;

    @Test
    void returnsEmployeeByExternalId() throws Exception {
        given(queryService.get("E-1")).willReturn(employee("E-1", "Ada"));

        mockMvc.perform(get("/api/v1/employees/E-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value("E-1"))
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.hireDate").value("2020-01-15"));
    }

    @Test
    void returnsProblemDetailWhenEmployeeIsMissing() throws Exception {
        given(queryService.get("E-404")).willThrow(new NotFoundException("Employee E-404 was not found"));

        mockMvc.perform(get("/api/v1/employees/E-404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.detail").value("Employee E-404 was not found"));
    }

    @Test
    void listsEmployeesWithFiltersAndPaging() throws Exception {
        given(queryService.search(eq("Engineering"), eq(EmploymentStatus.ACTIVE), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(employee("E-1", "Ada")), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/employees")
                        .param("department", "Engineering")
                        .param("status", "ACTIVE")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].employeeId").value("E-1"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void rejectsUnknownStatus() throws Exception {
        mockMvc.perform(get("/api/v1/employees").param("status", "RETIRED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("Failed to convert 'status' with value: 'RETIRED'"));
    }

    @Test
    void rejectsPageSizeAboveTheLimit() throws Exception {
        mockMvc.perform(get("/api/v1/employees").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.status").value(400));
    }

    private static Employee employee(String externalId, String firstName) {
        Employee employee = new Employee(externalId);
        employee.applyIfNewer(new EmployeeSnapshot(externalId, firstName, "Lovelace", "ada@example.com",
                "Engineering", "Analyst", EmploymentStatus.ACTIVE, LocalDate.of(2020, 1, 15), null,
                Instant.parse("2026-03-01T10:00:00Z")), Instant.parse("2026-03-01T10:05:00Z"));
        return employee;
    }
}
