package com.raulh.workforce.api.syncrun;

import com.raulh.workforce.api.web.NotFoundException;
import com.raulh.workforce.api.web.PageResponse;
import com.raulh.workforce.domain.SyncRejectionRepository;
import com.raulh.workforce.domain.SyncRun;
import com.raulh.workforce.domain.SyncRunRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sync-runs")
@Transactional(readOnly = true)
public class SyncRunController {

    private final SyncRunRepository syncRuns;
    private final SyncRejectionRepository rejections;

    public SyncRunController(SyncRunRepository syncRuns, SyncRejectionRepository rejections) {
        this.syncRuns = syncRuns;
        this.rejections = rejections;
    }

    @GetMapping
    public PageResponse<SyncRunResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startedAt", "id"));
        return PageResponse.from(syncRuns.findAll(pageable), SyncRunResponse::summary);
    }

    @GetMapping("/{id}")
    public SyncRunResponse get(@PathVariable Long id) {
        SyncRun run = syncRuns.findById(id)
                .orElseThrow(() -> new NotFoundException("Sync run " + id + " was not found"));
        return SyncRunResponse.detail(run, rejections.findBySyncRunIdOrderByLineNumber(id));
    }
}
