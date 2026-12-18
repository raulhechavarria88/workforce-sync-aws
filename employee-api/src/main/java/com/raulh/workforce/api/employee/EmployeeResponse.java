package com.raulh.workforce.api.employee;

import com.raulh.workforce.domain.Employee;
import com.raulh.workforce.domain.EmploymentStatus;

import java.time.Instant;
import java.time.LocalDate;

public record EmployeeResponse(
        String employeeId,
        String firstName,
        String lastName,
        String email,
        String department,
        String jobTitle,
        EmploymentStatus status,
        LocalDate hireDate,
        LocalDate terminationDate,
        Instant sourceUpdatedAt,
        Instant updatedAt) {

    static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getExternalId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getDepartment(),
                employee.getJobTitle(),
                employee.getStatus(),
                employee.getHireDate(),
                employee.getTerminationDate(),
                employee.getSourceUpdatedAt(),
                employee.getUpdatedAt());
    }
}
