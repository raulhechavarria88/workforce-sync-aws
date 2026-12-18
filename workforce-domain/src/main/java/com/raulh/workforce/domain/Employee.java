package com.raulh.workforce.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Employee record synchronized from the upstream HR system, keyed by its external identifier.
 */
@Entity
@Table(name = "employee")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, updatable = false, length = 64)
    private String externalId;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(length = 100)
    private String department;

    @Column(name = "job_title", length = 150)
    private String jobTitle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmploymentStatus status;

    @Column(name = "hire_date", nullable = false)
    private LocalDate hireDate;

    @Column(name = "termination_date")
    private LocalDate terminationDate;

    @Column(name = "source_updated_at", nullable = false)
    private Instant sourceUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected Employee() {
        // required by JPA
    }

    public Employee(String externalId) {
        this.externalId = Objects.requireNonNull(externalId, "externalId");
    }

    /**
     * Applies the given snapshot when it is newer than the data already stored.
     *
     * @return {@code true} when the snapshot was applied, {@code false} when it was stale
     */
    public boolean applyIfNewer(EmployeeSnapshot snapshot, Instant now) {
        if (!externalId.equals(snapshot.externalId())) {
            throw new IllegalArgumentException(
                    "Snapshot for %s cannot be applied to %s".formatted(snapshot.externalId(), externalId));
        }
        if (sourceUpdatedAt != null && !snapshot.sourceUpdatedAt().isAfter(sourceUpdatedAt)) {
            return false;
        }
        this.firstName = snapshot.firstName();
        this.lastName = snapshot.lastName();
        this.email = snapshot.email();
        this.department = snapshot.department();
        this.jobTitle = snapshot.jobTitle();
        this.status = snapshot.status();
        this.hireDate = snapshot.hireDate();
        this.terminationDate = snapshot.terminationDate();
        this.sourceUpdatedAt = snapshot.sourceUpdatedAt();
        if (createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        return true;
    }

    public Long getId() {
        return id;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getDepartment() {
        return department;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public EmploymentStatus getStatus() {
        return status;
    }

    public LocalDate getHireDate() {
        return hireDate;
    }

    public LocalDate getTerminationDate() {
        return terminationDate;
    }

    public Instant getSourceUpdatedAt() {
        return sourceUpdatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
