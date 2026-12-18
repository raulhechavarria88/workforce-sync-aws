package com.raulh.workforce.worker.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Registers the shared domain model. Kept out of the application class so test slices stay lightweight.
 */
@Configuration(proxyBeanMethods = false)
@EntityScan(basePackages = "com.raulh.workforce.domain")
@EnableJpaRepositories(basePackages = "com.raulh.workforce.domain")
public class JpaConfig {
}
