package com.raulh.workforce.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SyncRunRepository extends JpaRepository<SyncRun, Long> {

    Optional<SyncRun> findByBucketAndObjectKeyAndObjectEtag(String bucket, String objectKey, String objectEtag);
}
