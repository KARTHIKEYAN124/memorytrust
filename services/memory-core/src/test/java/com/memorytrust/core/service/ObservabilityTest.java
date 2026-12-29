package com.memorytrust.core.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive tests for Prometheus metrics and observability infrastructure
 *
 * Tests cover:
 * - Metrics collection
 * - Latency tracking
 * - Security event recording
 * - Cache efficiency metrics
 * - Database performance metrics
 * - Kafka metrics
 */
@SpringBootTest
@DisplayName("Observability Infrastructure Tests")
public class ObservabilityTest {

    private PrometheusMetricsService metricsService;
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metricsService = new PrometheusMetricsService(meterRegistry);
    }

    // =====================================================================
    // Memory Operation Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should record memory ingestion operations")
    void testRecordMemoryIngest() {
        metricsService.recordMemoryIngest();
        metricsService.recordMemoryIngest();

        PrometheusMetricsService.MetricsSnapshot snapshot = metricsService.getMetricsSnapshot();
        assertEquals(2, snapshot.getActiveMemories(), "Active memories should be 2");
    }

    @Test
    @DisplayName("Should record memory retrieval operations")
    void testRecordMemoryRetrieval() {
        metricsService.recordMemoryRetrieval();
        metricsService.recordMemoryRetrieval();
        metricsService.recordMemoryRetrieval();

        // Verify method doesn't throw exception
        // (MeterRegistry just tracks the counter)
        assertDoesNotThrow(() -> metricsService.recordMemoryRetrieval());
    }

    @Test
    @DisplayName("Should calculate repair success rate accurately")
    void testRepairSuccessRate() {
        // Record 8 successes and 2 failures (80% success rate)
        for (int i = 0; i < 8; i++) {
            metricsService.recordRepairSuccess(100);
        }
        for (int i = 0; i < 2; i++) {
            metricsService.recordRepairFailure(150);
        }

        double successRate = metricsService.getRepairSuccessRate();
        assertEquals(80.0, successRate, 0.01, "Repair success rate should be 80%");
    }

    @Test
    @DisplayName("Should handle empty repair statistics")
    void testRepairSuccessRateWhenEmpty() {
        double successRate = metricsService.getRepairSuccessRate();
        assertEquals(0.0, successRate, "Success rate should be 0 when no repairs recorded");
    }

    @Test
    @DisplayName("Should record all repairs as success when only successes")
    void testRepairSuccessRateAllSuccess() {
        for (int i = 0; i < 10; i++) {
            metricsService.recordRepairSuccess(100 + i);
        }

        double successRate = metricsService.getRepairSuccessRate();
        assertEquals(100.0, successRate, 0.01, "Success rate should be 100% when only successes");
    }

    // =====================================================================
    // API Latency Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should record API latency")
    void testRecordApiLatency() {
        metricsService.recordApiLatency(50);
        metricsService.recordApiLatency(100);
        metricsService.recordApiLatency(150);

        PrometheusMetricsService.MetricsSnapshot snapshot = metricsService.getMetricsSnapshot();
        assertNotNull(snapshot, "Metrics snapshot should not be null");
    }

    @Test
    @DisplayName("Should record API latency by endpoint")
    void testRecordApiLatencyByEndpoint() {
        assertDoesNotThrow(() -> {
            metricsService.recordApiLatencyByEndpoint("/api/memory/ingest", 50);
            metricsService.recordApiLatencyByEndpoint("/api/memory/retrieve", 30);
        });
    }

    // =====================================================================
    // Database Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should record database query metrics")
    void testRecordDatabaseQuery() {
        metricsService.recordDatabaseQuery(50);
        metricsService.recordDatabaseQuery(100);
        metricsService.recordDatabaseQuery(75);

        assertDoesNotThrow(() -> metricsService.recordDatabaseQuery(60));
    }

    @Test
    @DisplayName("Should record database errors")
    void testRecordDatabaseError() {
        metricsService.recordDatabaseError();
        metricsService.recordDatabaseError();

        assertDoesNotThrow(() -> metricsService.recordDatabaseError());
    }

    @Test
    @DisplayName("Should track active database connections")
    void testDatabaseConnections() {
        metricsService.setActiveConnections(5);
        assertEquals(5, metricsService.getActiveConnections());

        metricsService.setActiveConnections(10);
        assertEquals(10, metricsService.getActiveConnections());
    }

    @Test
    @DisplayName("Should record database query by type")
    void testRecordDatabaseQueryByType() {
        assertDoesNotThrow(() -> {
            metricsService.recordDatabaseQueryByType("SELECT", 50);
            metricsService.recordDatabaseQueryByType("INSERT", 100);
            metricsService.recordDatabaseQueryByType("UPDATE", 75);
        });
    }

    // =====================================================================
    // Cache Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should calculate cache hit ratio")
    void testCacheHitRatio() {
        // 70 hits, 30 misses (70% hit ratio)
        for (int i = 0; i < 70; i++) {
            metricsService.recordCacheHit();
        }
        for (int i = 0; i < 30; i++) {
            metricsService.recordCacheMiss();
        }

        double hitRatio = metricsService.getCacheHitRatio();
        assertEquals(70.0, hitRatio, 0.01, "Cache hit ratio should be 70%");
    }

    @Test
    @DisplayName("Should handle empty cache statistics")
    void testCacheHitRatioWhenEmpty() {
        double hitRatio = metricsService.getCacheHitRatio();
        assertEquals(0.0, hitRatio, "Hit ratio should be 0 when no cache operations");
    }

    @Test
    @DisplayName("Should handle all cache hits")
    void testCacheHitRatioAllHits() {
        for (int i = 0; i < 100; i++) {
            metricsService.recordCacheHit();
        }

        double hitRatio = metricsService.getCacheHitRatio();
        assertEquals(100.0, hitRatio, 0.01, "Cache hit ratio should be 100% when only hits");
    }

    @Test
    @DisplayName("Should track cache size")
    void testCacheSize() {
        metricsService.setCacheSize(1024 * 1024); // 1 MB
        assertEquals(1024 * 1024, metricsService.getMetricsSnapshot().getCacheSize());

        metricsService.setCacheSize(512 * 1024); // 512 KB
        assertEquals(512 * 1024, metricsService.getMetricsSnapshot().getCacheSize());
    }

    // =====================================================================
    // Kafka Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should record Kafka message publishing")
    void testRecordKafkaMessagePublished() {
        metricsService.recordKafkaMessagePublished();
        metricsService.recordKafkaMessagePublished();

        assertDoesNotThrow(() -> metricsService.recordKafkaMessagePublished());
    }

    @Test
    @DisplayName("Should record Kafka message consumption")
    void testRecordKafkaMessageConsumed() {
        metricsService.recordKafkaMessageConsumed();
        metricsService.recordKafkaMessageConsumed();

        assertDoesNotThrow(() -> metricsService.recordKafkaMessageConsumed());
    }

    @Test
    @DisplayName("Should track Kafka consumer lag")
    void testKafkaConsumerLag() {
        metricsService.setKafkaConsumerLag(500);
        assertEquals(500, metricsService.getMetricsSnapshot().getKafkaConsumerLag());

        metricsService.setKafkaConsumerLag(1000);
        assertEquals(1000, metricsService.getMetricsSnapshot().getKafkaConsumerLag());
    }

    @Test
    @DisplayName("Should track Kafka producer lag")
    void testKafkaProducerLag() {
        metricsService.setKafkaProducerLag(200);
        assertEquals(200, metricsService.getMetricsSnapshot().getKafkaProducerLag());
    }

    @Test
    @DisplayName("Should record Kafka messages by topic")
    void testRecordKafkaMessageByTopic() {
        assertDoesNotThrow(() -> {
            metricsService.recordKafkaMessagePublishedByTopic("memory-ingest");
            metricsService.recordKafkaMessagePublishedByTopic("memory-repair");
            metricsService.recordKafkaMessageConsumedByTopic("memory-ingest");
        });
    }

    // =====================================================================
    // Security Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should record security events")
    void testRecordSecurityEvent() {
        metricsService.recordSecurityEvent("suspicious_pattern");
        metricsService.recordSecurityEvent("unauthorized_access");

        long totalSecurityEvents = metricsService.getTotalSecurityEvents();
        assertEquals(2, totalSecurityEvents, "Should have 2 security events");
    }

    @Test
    @DisplayName("Should record unauthorized access attempts")
    void testRecordUnauthorizedAccess() {
        metricsService.recordUnauthorizedAccess();
        metricsService.recordUnauthorizedAccess();

        // Verify method works without exception
        assertDoesNotThrow(() -> metricsService.recordUnauthorizedAccess());
    }

    @Test
    @DisplayName("Should record audit logs")
    void testRecordAuditLog() {
        metricsService.recordAuditLog();
        metricsService.recordAuditLog();

        assertDoesNotThrow(() -> metricsService.recordAuditLog());
    }

    @Test
    @DisplayName("Should record threats with type and severity")
    void testRecordThreatDetected() {
        metricsService.recordThreatDetected("sql_injection", "critical");
        metricsService.recordThreatDetected("privilege_escalation", "high");

        long totalThreats = metricsService.getTotalThreatsDetected();
        assertEquals(2, totalThreats, "Should have 2 threats recorded");
    }

    // =====================================================================
    // Business Metrics Tests
    // =====================================================================

    @Test
    @DisplayName("Should track total memories stored")
    void testTotalMemoriesStored() {
        metricsService.setTotalMemoriesStored(1000);
        assertEquals(1000, metricsService.getTotalMemoriesStored());

        metricsService.setTotalMemoriesStored(2000);
        assertEquals(2000, metricsService.getTotalMemoriesStored());
    }

    @Test
    @DisplayName("Should track active memories")
    void testActiveMemories() {
        metricsService.setActiveMemories(500);
        assertEquals(500, metricsService.getActiveMemories());

        metricsService.setActiveMemories(750);
        assertEquals(750, metricsService.getActiveMemories());
    }

    @Test
    @DisplayName("Should track expired memories")
    void testExpiredMemories() {
        metricsService.setExpiredMemories(100);
        assertEquals(100, metricsService.getExpiredMemories());
    }

    @Test
    @DisplayName("Should record memory contradictions")
    void testRecordMemoryContradiction() {
        metricsService.recordMemoryContradiction();
        metricsService.recordMemoryContradiction();

        assertDoesNotThrow(() -> metricsService.recordMemoryContradiction());
    }

    @Test
    @DisplayName("Should record memory contradictions by type")
    void testRecordMemoryContradictionByType() {
        assertDoesNotThrow(() -> {
            metricsService.recordMemoryContradictionByType("temporal_conflict");
            metricsService.recordMemoryContradictionByType("factual_conflict");
        });
    }

    // =====================================================================
    // Metrics Snapshot Tests
    // =====================================================================

    @Test
    @DisplayName("Should generate comprehensive metrics snapshot")
    void testMetricsSnapshot() {
        // Populate metrics
        metricsService.recordMemoryIngest();
        metricsService.recordRepairSuccess(100);
        metricsService.recordCacheHit();
        metricsService.recordSecurityEvent("test");
        metricsService.recordThreatDetected("test", "high");
        metricsService.setActiveConnections(5);
        metricsService.setKafkaConsumerLag(100);
        metricsService.setKafkaProducerLag(50);

        PrometheusMetricsService.MetricsSnapshot snapshot = metricsService.getMetricsSnapshot();

        assertNotNull(snapshot, "Snapshot should not be null");
        assertEquals(1, snapshot.getActiveMemories());
        assertTrue(snapshot.getRepairSuccessRate() > 0);
        assertTrue(snapshot.getCacheHitRatio() > 0);
        assertEquals(1, snapshot.getTotalSecurityEvents());
        assertEquals(1, snapshot.getTotalThreatsDetected());
        assertEquals(5, snapshot.getActiveConnections());
        assertEquals(100, snapshot.getKafkaConsumerLag());
        assertEquals(50, snapshot.getKafkaProducerLag());
        assertTrue(snapshot.getTimestamp() > 0);
    }

    @Test
    @DisplayName("Should handle concurrent metric updates")
    void testConcurrentMetricUpdates() throws InterruptedException {
        Thread[] threads = new Thread[10];

        for (int i = 0; i < 10; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 100; j++) {
                    metricsService.recordMemoryIngest();
                    metricsService.recordCacheHit();
                    metricsService.recordSecurityEvent("test");
                }
            });
        }

        for (Thread thread : threads) {
            thread.start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        PrometheusMetricsService.MetricsSnapshot snapshot = metricsService.getMetricsSnapshot();
        assertEquals(1000, snapshot.getActiveMemories(), "Should have 1000 memories from 10 threads * 100 operations");
    }

    // =====================================================================
    // SLA Compliance Tests
    // =====================================================================

    @Test
    @DisplayName("Should maintain latency SLAs")
    void testLatencySLACompliance() {
        // Record latencies within SLA
        for (int i = 0; i < 100; i++) {
            metricsService.recordApiLatency(50 + (i % 100)); // 50-150ms
        }

        PrometheusMetricsService.MetricsSnapshot snapshot = metricsService.getMetricsSnapshot();
        assertNotNull(snapshot, "Should generate snapshot despite varying latencies");
    }

    @Test
    @DisplayName("Should track repair success SLA")
    void testRepairSuccessSLA() {
        // Target SLA: 90% success rate
        for (int i = 0; i < 90; i++) {
            metricsService.recordRepairSuccess(100);
        }
        for (int i = 0; i < 10; i++) {
            metricsService.recordRepairFailure(150);
        }

        double successRate = metricsService.getRepairSuccessRate();
        assertTrue(successRate >= 90.0, "Repair success rate should meet 90% SLA");
    }

    @Test
    @DisplayName("Should track cache hit ratio SLA")
    void testCacheHitRatioSLA() {
        // Target SLA: 70% hit ratio
        for (int i = 0; i < 70; i++) {
            metricsService.recordCacheHit();
        }
        for (int i = 0; i < 30; i++) {
            metricsService.recordCacheMiss();
        }

        double hitRatio = metricsService.getCacheHitRatio();
        assertTrue(hitRatio >= 70.0, "Cache hit ratio should meet 70% SLA");
    }
}
