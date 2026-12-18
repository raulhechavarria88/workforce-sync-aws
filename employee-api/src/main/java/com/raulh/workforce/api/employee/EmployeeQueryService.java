package com.raulh.workforce.api.employee;

import com.raulh.workforce.api.web.NotFoundException;
import com.raulh.workforce.domain.Employee;
import com.raulh.workforce.domain.EmployeeRepository;
import com.raulh.workforce.domain.EmploymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EmployeeQueryService {

    private final EmployeeRepository employees;

    public EmployeeQueryService(EmployeeRepository employees) {
        this.employees = employees;
    }

    public Page<Employee> search(String department, EmploymentStatus status, Pageable pageable) {
        boolean byDepartment = department != null && !department.isBlank();
        if (byDepartment && status != null) {
            return employees.findByDepartmentIgnoreCaseAndStatus(department.trim(), status, pageable);
        }
        if (byDepartment) {
            return employees.findByDepartmentIgnoreCase(department.trim(), pageable);
        }
        if (status != null) {
            return employees.findByStatus(status, pageable);
        }
        return employees.findAll(pageable);
    }

    public Employee get(String externalId) {
        return employees.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Employee " + externalId + " was not found"));
    }
}
