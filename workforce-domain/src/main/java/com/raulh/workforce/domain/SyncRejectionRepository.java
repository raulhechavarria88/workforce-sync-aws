package com.raulh.workforce.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SyncRejectionRepository extends JpaRepository<SyncRejection, Long> {

    List<SyncRejection> findBySyncRunIdOrderByLineNumber(Long syncRunId);

    @Modifying
    @Query("delete from SyncRejection r where r.syncRunId = :syncRunId")
    int deleteBySyncRunId(Long syncRunId);
}
