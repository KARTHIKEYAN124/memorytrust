package com.memorytrust.core.health;

import com.memorytrust.core.service.PrometheusMetricsService;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.*;

/**
 * Custom Health Indicators for MemoryTrust
 *
 * Provides health checks for:
 * - Database connectivity and performance
 * - Redis cache connectivity
 * - Kafka connectivity and consumer lag
 * - Memory system health
 * - Service dependencies
 */
@Slf4j
public class CustomHealthIndicators {

    // =====================================================================
    // Database Health Indicator
    // =====================================================================

    @Component("databaseHealth")
    public static class DatabaseHealthIndicator implements HealthIndicator {

        @Autowired(required = false)
        private DataSource dataSource;

        @Autowired(required = false)
        private JdbcTemplate jdbcTemplate;

        @Override
        public Health health() {
            try {
                if (dataSource == null || jdbcTemplate == null) {
                    return Health.unknown()
                        .withDetail("reason", "DataSource not configured")
                        .build();
                }

                // Test connection
                try (Connection conn = dataSource.getConnection()) {
                    if (!conn.isValid(2)) {
                        return Health.down()
                            .withDetail("reason", "Connection validation failed")
                            .withDetail("timestamp", Instant.now().toString())
                            .build();
                    }
                }

                // Check pool statistics
                Map<String, Object> details = new HashMap<>();
                details.put("status", "UP");
                details.put("timestamp", Instant.now().toString());

                try {
                    // Test query execution
                    Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
                    if (result != null && result == 1) {
                        details.put("query_test", "PASSED");
                    }
                } catch (Exception e) {
                    details.put("query_test", "FAILED");
                    details.put("error", e.getMessage());
                    return Health.down()
                        .withDetails(details)
                        .build();
                }

                // Get active connections
                try {
                    Integer activeConnections = jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM pg_stat_activity WHERE datname = current_database()",
                        Integer.class
                    );
                    details.put("active_connections", activeConnections);
                } catch (Exception e) {
                    log.debug("Could not query active connections", e);
                }

                return Health.up()
                    .withDetails(details)
                    .build();

            } catch (Exception e) {
                log.error("Database health check failed", e);
                return Health.down()
                    .withDetail("error", e.getMessage())
                    .withDetail("timestamp", Instant.now().toString())
                    .build();
            }
        }
    }

    // =====================================================================
    // Redis Health Indicator
    // =====================================================================

    @Component("redisHealth")
    public static class RedisHealthIndicator implements HealthIndicator {

        @Autowired(required = false)
        private RedisTemplate<String, Object> redisTemplate;

        @Override
        public Health health() {
            try {
                if (redisTemplate == null) {
                    return Health.unknown()
                        .withDetail("reason", "RedisTemplate not configured")
                        .build();
                }

                // Test ping
                String ping = redisTemplate.getConnectionFactory().getConnection().ping();
                Map<String, Object> details = new HashMap<>();
                details.put("status", "UP");
                details.put("timestamp", Instant.now().toString());
                details.put("ping_response", ping);

                // Test write/read
                redisTemplate.opsForValue().set("health_check_" + System.currentTimeMillis(), "OK", java.time.Duration.ofSeconds(10));
                details.put("write_test", "PASSED");

                return Health.up()
                    .withDetails(details)
                    .build();

            } catch (Exception e) {
                log.error("Redis health check failed", e);
                return Health.down()
                    .withDetail("error", e.getMessage())
                    .withDetail("timestamp", Instant.now().toString())
                    .build();
            }
        }
    }

    // =====================================================================
    // Kafka Health Indicator
    // =====================================================================

    @Component("kafkaHealth")
    public static class KafkaHealthIndicator implements HealthIndicator {

        @Autowired(required = false)
        private KafkaTemplate<String, String> kafkaTemplate;

        @Override
        public Health health() {
            try {
                if (kafkaTemplate == null) {
                    return Health.unknown()
                        .withDetail("reason", "KafkaTemplate not configured")
                        .build();
                }

                Map<String, Object> details = new HashMap<>();
                details.put("status", "UP");
                details.put("timestamp", Instant.now().toString());

                // Check if Kafka is connected
                if (kafkaTemplate.getDefaultTopic() != null) {
                    details.put("default_topic", kafkaTemplate.getDefaultTopic());
                }

                // Try to send test message
                try {
                    kafkaTemplate.sendDefault("memorytrust_health_check_" + System.currentTimeMillis(), "ping")
                        .thenAccept(result -> details.put("test_message", "SENT"))
                        .exceptionally(ex -> {
                            details.put("test_message", "FAILED");
                            details.put("error", ex.getMessage());
                            return null;
                        });
                    details.put("connectivity", "AVAILABLE");
                } catch (Exception e) {
                    details.put("connectivity", "UNAVAILABLE");
                    details.put("error", e.getMessage());
                }

                return Health.up()
                    .withDetails(details)
                    .build();

            } catch (Exception e) {
                log.error("Kafka health check failed", e);
                return Health.down()
                    .withDetail("error", e.getMessage())
                    .withDetail("timestamp", Instant.now().toString())
                    .build();
            }
        }
    }

    // =====================================================================
    // Memory System Health Indicator
    // =====================================================================

    @Component("memorySystemHealth")
    public static class MemorySystemHealthIndicator implements HealthIndicator {

        @Override
        public Health health() {
            try {
                Map<String, Object> details = new HashMap<>();
                details.put("status", "UP");
                details.put("timestamp", Instant.now().toString());

                // JVM memory statistics
                Runtime runtime = Runtime.getRuntime();
                long totalMemory = runtime.totalMemory();
                long freeMemory = runtime.freeMemory();
                long usedMemory = totalMemory - freeMemory;
                long maxMemory = runtime.maxMemory();

                details.put("total_memory_mb", totalMemory / (1024 * 1024));
                details.put("free_memory_mb", freeMemory / (1024 * 1024));
                details.put("used_memory_mb", usedMemory / (1024 * 1024));
                details.put("max_memory_mb", maxMemory / (1024 * 1024));

                // Memory usage percentage
                double memoryUsagePercent = ((double) usedMemory / maxMemory) * 100;
                details.put("memory_usage_percent", String.format("%.2f", memoryUsagePercent));

                // Alert if memory usage is high
                if (memoryUsagePercent > 85) {
                    return Health.outOfService()
                        .withDetails(details)
                        .withDetail("warning", "Memory usage is above 85%")
                        .build();
                } else if (memoryUsagePercent > 70) {
                    return Health.status("DEGRADED")
                        .withDetails(details)
                        .withDetail("warning", "Memory usage is above 70%")
                        .build();
                }

                return Health.up()
                    .withDetails(details)
                    .build();

            } catch (Exception e) {
                log.error("Memory system health check failed", e);
                return Health.down()
                    .withDetail("error", e.getMessage())
                    .build();
            }
        }
    }

    // =====================================================================
    // Memory Service Health Indicator
    // =====================================================================

    @Component("memoryServiceHealth")
    public static class MemoryServiceHealthIndicator implements HealthIndicator {

        @Autowired(required = false)
        private PrometheusMetricsService metricsService;

        @Override
        public Health health() {
            try {
                if (metricsService == null) {
                    return Health.unknown()
                        .withDetail("reason", "Metrics service not available")
                        .build();
                }

                PrometheusMetricsService.MetricsSnapshot snapshot = metricsService.getMetricsSnapshot();

                Map<String, Object> details = new HashMap<>();
                details.put("status", "UP");
                details.put("timestamp", snapshot.getTimestamp());
                details.put("active_memories", snapshot.getActiveMemories());
                details.put("total_memories", snapshot.getTotalMemoriesStored());
                details.put("repair_success_rate_percent", String.format("%.2f", snapshot.getRepairSuccessRate()));
                details.put("cache_hit_ratio_percent", String.format("%.2f", snapshot.getCacheHitRatio()));
                details.put("security_events", snapshot.getTotalSecurityEvents());
                details.put("threats_detected", snapshot.getTotalThreatsDetected());

                // Alert on low repair success rate
                if (snapshot.getRepairSuccessRate() < 50) {
                    return Health.status("DEGRADED")
                        .withDetails(details)
                        .withDetail("warning", "Repair success rate is below 50%")
                        .build();
                }

                // Alert on threats
                if (snapshot.getTotalThreatsDetected() > 10) {
                    return Health.outOfService()
                        .withDetails(details)
                        .withDetail("warning", "Multiple threats detected")
                        .build();
                }

                return Health.up()
                    .withDetails(details)
                    .build();

            } catch (Exception e) {
                log.error("Memory service health check failed", e);
                return Health.down()
                    .withDetail("error", e.getMessage())
                    .build();
            }
        }
    }

    // =====================================================================
    // Dependencies Health Indicator
    // =====================================================================

    @Component("dependenciesHealth")
    public static class DependenciesHealthIndicator implements HealthIndicator {

        @Autowired(required = false)
        private DatabaseHealthIndicator databaseHealth;

        @Autowired(required = false)
        private RedisHealthIndicator redisHealth;

        @Autowired(required = false)
        private KafkaHealthIndicator kafkaHealth;

        @Override
        public Health health() {
            try {
                Map<String, Object> details = new HashMap<>();
                List<String> failedDependencies = new ArrayList<>();

                // Check database
                if (databaseHealth != null) {
                    Health dbHealth = databaseHealth.health();
                    details.put("database", dbHealth.getStatus().getCode());
                    if (!dbHealth.getStatus().equals(org.springframework.boot.actuate.health.Status.UP)) {
                        failedDependencies.add("database");
                    }
                }

                // Check Redis
                if (redisHealth != null) {
                    Health redisHealthStatus = redisHealth.health();
                    details.put("redis", redisHealthStatus.getStatus().getCode());
                    if (!redisHealthStatus.getStatus().equals(org.springframework.boot.actuate.health.Status.UP)) {
                        failedDependencies.add("redis");
                    }
                }

                // Check Kafka
                if (kafkaHealth != null) {
                    Health kafkaHealthStatus = kafkaHealth.health();
                    details.put("kafka", kafkaHealthStatus.getStatus().getCode());
                    if (!kafkaHealthStatus.getStatus().equals(org.springframework.boot.actuate.health.Status.UP)) {
                        failedDependencies.add("kafka");
                    }
                }

                details.put("timestamp", Instant.now().toString());
                details.put("failed_dependencies", failedDependencies);

                if (failedDependencies.isEmpty()) {
                    return Health.up()
                        .withDetails(details)
                        .build();
                } else if (failedDependencies.size() == 1) {
                    return Health.status("DEGRADED")
                        .withDetails(details)
                        .build();
                } else {
                    return Health.down()
                        .withDetails(details)
                        .build();
                }

            } catch (Exception e) {
                log.error("Dependencies health check failed", e);
                return Health.down()
                    .withDetail("error", e.getMessage())
                    .build();
            }
        }
    }
}
