package com.example.inspection.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Tests run against a real PostgreSQL 16 in Docker, not H2: locking, partial indexes and
 * CHECK constraints behave exactly as in production. @ServiceConnection wires the datasource.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16-alpine");
    }

    /** Replaces the system clock so tests can move time (e.g. past the cancellation deadline). */
    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock();
    }
}
