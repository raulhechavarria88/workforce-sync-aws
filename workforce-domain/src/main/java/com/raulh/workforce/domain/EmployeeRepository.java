package com.raulh.workforce.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByExternalId(String externalId);

    List<Employee> findByExternalIdIn(Collection<String> externalIds);

    Page<Employee> findByDepartmentIgnoreCase(String department, Pageable pageable);

    Page<Employee> findByStatus(EmploymentStatus status, Pageable pageable);

    Page<Employee> findByDepartmentIgnoreCaseAndStatus(String department, EmploymentStatus status, Pageable pageable);
}
