package com.raulh.workforce.api.employee;

import com.raulh.workforce.api.web.PageResponse;
import com.raulh.workforce.domain.EmploymentStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private final EmployeeQueryService queryService;

    public EmployeeController(EmployeeQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public PageResponse<EmployeeResponse> list(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) EmploymentStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("lastName", "firstName", "externalId"));
        return PageResponse.from(queryService.search(department, status, pageable), EmployeeResponse::from);
    }

    @GetMapping("/{employeeId}")
    public EmployeeResponse get(@PathVariable String employeeId) {
        return EmployeeResponse.from(queryService.get(employeeId));
    }
}
