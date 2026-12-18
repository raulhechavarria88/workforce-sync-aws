package com.raulh.workforce.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Validated, immutable view of one employee row received from the upstream HR system.
 */
public record EmployeeSnapshot(
        String externalId,
        String firstName,
        String lastName,
        String email,
        String department,
        String jobTitle,
        EmploymentStatus status,
        LocalDate hireDate,
        LocalDate terminationDate,
        Instant sourceUpdatedAt) {

    public EmployeeSnapshot {
        Objects.requireNonNull(externalId, "externalId");
        Objects.requireNonNull(firstName, "firstName");
        Objects.requireNonNull(lastName, "lastName");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(hireDate, "hireDate");
        Objects.requireNonNull(sourceUpdatedAt, "sourceUpdatedAt");
    }
}
