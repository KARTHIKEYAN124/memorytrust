package com.memorytrust.core.service;

import io.micrometer.core.instrument.*;
import io.micrometer.core.instrument.config.MeterFilter;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Prometheus Metrics Service for MemoryTrust
 *
 * Tracks:
 * - Memory operation metrics (ingestion, retrieval, repair)
 * - API latency (P50, P95, P99)
 * - Database query metrics
 * - Cache efficiency (hit/miss ratios)
 * - Kafka producer/consumer lag
 * - Security event metrics
 * - System health indicators
 *
 * Uses Micrometer for Prometheus exposure
 */
@Service
@Slf4j
public class PrometheusMetricsService {

    private final MeterRegistry meterRegistry;

    // Memory operation metrics
    private Counter memoryIngestCounter;
    private Counter memoryRetrievalCounter;
    private Counter memoryRepairCounter;
    private Counter repairSuccessCounter;
    private Counter repairFailureCounter;
    private Timer repairDurationTimer;

    // API latency metrics
    private Timer apiLatencyTimer;
    private DistributionSummary apiLatencySummary;

    // Database metrics
    private Timer databaseQueryTimer;
    private Counter databaseErrorCounter;
    private AtomicLong activeConnections;

    // Cache metrics
    private Counter cacheHitCounter;
    private Counter cacheMissCounter;
    private AtomicLong cacheSize;

    // Kafka metrics
    private AtomicLong kafkaProducerLag;
    private AtomicLong kafkaConsumerLag;
    private Counter kafkaMessagesPublished;
    private Counter kafkaMessagesConsumed;

    // Security metrics
    private Counter securityEventCounter;
    private Counter unauthorizedAccessCounter;
    private Counter auditLogCounter;
    private Counter threatDetectedCounter;

    // Business metrics
    private AtomicLong totalMemoriesStored;
    private AtomicLong activeMemories;
    private AtomicLong expiredMemories;
    private Counter memoryContradictionDetected;

    @Autowired
    public PrometheusMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        initializeMetrics();
    }

    /**
     * Initialize all Prometheus metrics
     */
    private void initializeMetrics() {
        log.info("Initializing Prometheus metrics");

        // Memory operation metrics
        memoryIngestCounter = Counter.builder("memorytrust_memory_ingest_total")
            .description("Total number of memory ingestion operations")
            .tag("service", "memory-core")
            .register(meterRegistry);

        memoryRetrievalCounter = Counter.builder("memorytrust_memory_retrieval_total")
            .description("Total number of memory retrieval operations")
            .tag("service", "memory-core")
            .register(meterRegistry);

        memoryRepairCounter = Counter.builder("memorytrust_memory_repair_total")
            .description("Total number of memory repair operations initiated")
            .tag("service", "memory-core")
            .register(meterRegistry);

        repairSuccessCounter = Counter.builder("memorytrust_repair_success_total")
            .description("Total number of successful memory repairs")
            .tag("service", "memory-core")
            .register(meterRegistry);

        repairFailureCounter = Counter.builder("memorytrust_repair_failure_total")
            .description("Total number of failed memory repairs")
            .tag("service", "memory-core")
            .register(meterRegistry);

        repairDurationTimer = Timer.builder("memorytrust_repair_duration")
            .description("Duration of memory repair operations (milliseconds)")
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(meterRegistry);

        // API latency metrics
        apiLatencyTimer = Timer.builder("memorytrust_api_latency")
            .description("API request latency in milliseconds")
            .publishPercentiles(0.5, 0.95, 0.99)
            .record(10, TimeUnit.MILLISECONDS) // Initialize with baseline
            .register(meterRegistry);

        apiLatencySummary = DistributionSummary.builder("memorytrust_api_latency_summary")
            .description("API request latency distribution")
            .baseUnit("milliseconds")
            .scale(1.0)
            .register(meterRegistry);

        // Database metrics
        databaseQueryTimer = Timer.builder("memorytrust_database_query_duration")
            .description("Database query execution time (milliseconds)")
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(meterRegistry);

        databaseErrorCounter = Counter.builder("memorytrust_database_errors_total")
            .description("Total number of database errors")
            .tag("service", "memory-core")
            .register(meterRegistry);

        activeConnections = meterRegistry.gauge(
            "memorytrust_database_connections_active",
            new AtomicLong(0)
        );

        // Cache metrics
        cacheHitCounter = Counter.builder("memorytrust_cache_hits_total")
            .description("Total number of cache hits")
            .tag("service", "memory-core")
            .register(meterRegistry);

        cacheMissCounter = Counter.builder("memorytrust_cache_misses_total")
            .description("Total number of cache misses")
            .tag("service", "memory-core")
            .register(meterRegistry);

        cacheSize = meterRegistry.gauge(
            "memorytrust_cache_size_bytes",
            new AtomicLong(0)
        );

        // Kafka metrics
        kafkaProducerLag = meterRegistry.gauge(
            "memorytrust_kafka_producer_lag_messages",
            new AtomicLong(0)
        );

        kafkaConsumerLag = meterRegistry.gauge(
            "memorytrust_kafka_consumer_lag_messages",
            new AtomicLong(0)
        );

        kafkaMessagesPublished = Counter.builder("memorytrust_kafka_messages_published_total")
            .description("Total number of messages published to Kafka")
            .tag("service", "memory-core")
            .register(meterRegistry);

        kafkaMessagesConsumed = Counter.builder("memorytrust_kafka_messages_consumed_total")
            .description("Total number of messages consumed from Kafka")
            .tag("service", "memory-core")
            .register(meterRegistry);

        // Security metrics
        securityEventCounter = Counter.builder("memorytrust_security_events_total")
            .description("Total number of security events detected")
            .tag("service", "memory-core")
            .register(meterRegistry);

        unauthorizedAccessCounter = Counter.builder("memorytrust_unauthorized_access_total")
            .description("Total number of unauthorized access attempts")
            .tag("service", "memory-core")
            .register(meterRegistry);

        auditLogCounter = Counter.builder("memorytrust_audit_logs_total")
            .description("Total number of audit log entries")
            .tag("service", "memory-core")
            .register(meterRegistry);

        threatDetectedCounter = Counter.builder("memorytrust_threats_detected_total")
            .description("Total number of threats detected")
            .tag("service", "memory-core")
            .register(meterRegistry);

        // Business metrics
        totalMemoriesStored = meterRegistry.gauge(
            "memorytrust_total_memories_stored",
            new AtomicLong(0)
        );

        activeMemories = meterRegistry.gauge(
            "memorytrust_active_memories",
            new AtomicLong(0)
        );

        expiredMemories = meterRegistry.gauge(
            "memorytrust_expired_memories",
            new AtomicLong(0)
        );

        memoryContradictionDetected = Counter.builder("memorytrust_memory_contradictions_detected_total")
            .description("Total number of memory contradictions detected")
            .tag("service", "memory-core")
            .register(meterRegistry);

        log.info("Prometheus metrics initialized successfully");
    }

    // =====================================================================
    // Memory Operation Metrics
    // =====================================================================

    public void recordMemoryIngest() {
        memoryIngestCounter.increment();
        activeMemories.incrementAndGet();
    }

    public void recordMemoryRetrieval() {
        memoryRetrievalCounter.increment();
    }

    public void recordMemoryRepair() {
        memoryRepairCounter.increment();
    }

    public void recordRepairSuccess(long durationMs) {
        repairSuccessCounter.increment();
        repairDurationTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void recordRepairFailure(long durationMs) {
        repairFailureCounter.increment();
        repairDurationTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public double getRepairSuccessRate() {
        double successes = repairSuccessCounter.count();
        double failures = repairFailureCounter.count();
        double total = successes + failures;
        return total > 0 ? (successes / total) * 100 : 0;
    }

    // =====================================================================
    // API Latency Metrics
    // =====================================================================

    public void recordApiLatency(long durationMs) {
        apiLatencyTimer.record(durationMs, TimeUnit.MILLISECONDS);
        apiLatencySummary.record(durationMs);
    }

    public void recordApiLatencyByEndpoint(String endpoint, long durationMs) {
        Timer.builder("memorytrust_api_latency_by_endpoint")
            .description("API latency by endpoint")
            .tag("endpoint", endpoint)
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(meterRegistry)
            .record(durationMs, TimeUnit.MILLISECONDS);
    }

    // =====================================================================
    // Database Metrics
    // =====================================================================

    public void recordDatabaseQuery(long durationMs) {
        databaseQueryTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void recordDatabaseError() {
        databaseErrorCounter.increment();
    }

    public void setActiveConnections(long count) {
        activeConnections.set(count);
    }

    public void recordDatabaseQueryByType(String queryType, long durationMs) {
        Timer.builder("memorytrust_database_query_duration_by_type")
            .description("Database query duration by type")
            .tag("query_type", queryType)
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(meterRegistry)
            .record(durationMs, TimeUnit.MILLISECONDS);
    }

    // =====================================================================
    // Cache Metrics
    // =====================================================================

    public void recordCacheHit() {
        cacheHitCounter.increment();
    }

    public void recordCacheMiss() {
        cacheMissCounter.increment();
    }

    public void setCacheSize(long bytes) {
        cacheSize.set(bytes);
    }

    public double getCacheHitRatio() {
        double hits = cacheHitCounter.count();
        double misses = cacheMissCounter.count();
        double total = hits + misses;
        return total > 0 ? (hits / total) * 100 : 0;
    }

    // =====================================================================
    // Kafka Metrics
    // =====================================================================

    public void recordKafkaMessagePublished() {
        kafkaMessagesPublished.increment();
    }

    public void recordKafkaMessageConsumed() {
        kafkaMessagesConsumed.increment();
    }

    public void setKafkaProducerLag(long lag) {
        kafkaProducerLag.set(lag);
    }

    public void setKafkaConsumerLag(long lag) {
        kafkaConsumerLag.set(lag);
    }

    public void recordKafkaMessagePublishedByTopic(String topic) {
        Counter.builder("memorytrust_kafka_messages_published_by_topic")
            .description("Messages published by Kafka topic")
            .tag("topic", topic)
            .register(meterRegistry)
            .increment();
    }

    public void recordKafkaMessageConsumedByTopic(String topic) {
        Counter.builder("memorytrust_kafka_messages_consumed_by_topic")
            .description("Messages consumed by Kafka topic")
            .tag("topic", topic)
            .register(meterRegistry)
            .increment();
    }

    // =====================================================================
    // Security Metrics
    // =====================================================================

    public void recordSecurityEvent(String eventType) {
        securityEventCounter.increment();
        Counter.builder("memorytrust_security_events_by_type")
            .description("Security events by type")
            .tag("event_type", eventType)
            .register(meterRegistry)
            .increment();
    }

    public void recordUnauthorizedAccess() {
        unauthorizedAccessCounter.increment();
    }

    public void recordAuditLog() {
        auditLogCounter.increment();
    }

    public void recordThreatDetected(String threatType, String severity) {
        threatDetectedCounter.increment();
        Counter.builder("memorytrust_threats_by_type")
            .description("Threats detected by type and severity")
            .tag("threat_type", threatType)
            .tag("severity", severity)
            .register(meterRegistry)
            .increment();
    }

    // =====================================================================
    // Business Metrics
    // =====================================================================

    public void setTotalMemoriesStored(long count) {
        totalMemoriesStored.set(count);
    }

    public void setActiveMemories(long count) {
        activeMemories.set(count);
    }

    public void setExpiredMemories(long count) {
        expiredMemories.set(count);
    }

    public void recordMemoryContradiction() {
        memoryContradictionDetected.increment();
    }

    public void recordMemoryContradictionByType(String contradictionType) {
        Counter.builder("memorytrust_memory_contradictions_by_type")
            .description("Memory contradictions by type")
            .tag("contradiction_type", contradictionType)
            .register(meterRegistry)
            .increment();
    }

    // =====================================================================
    // Query Methods
    // =====================================================================

    public long getTotalMemoriesStored() {
        return totalMemoriesStored.get();
    }

    public long getActiveMemories() {
        return activeMemories.get();
    }

    public long getExpiredMemories() {
        return expiredMemories.get();
    }

    public long getTotalSecurityEvents() {
        return (long) securityEventCounter.count();
    }

    public long getTotalThreatsDetected() {
        return (long) threatDetectedCounter.count();
    }

    public long getActiveConnections() {
        return activeConnections.get();
    }

    /**
     * Get comprehensive metrics summary
     */
    public MetricsSnapshot getMetricsSnapshot() {
        return MetricsSnapshot.builder()
            .timestamp(System.currentTimeMillis())
            .totalMemoriesStored(getTotalMemoriesStored())
            .activeMemories(getActiveMemories())
            .expiredMemories(getExpiredMemories())
            .repairSuccessRate(getRepairSuccessRate())
            .cacheHitRatio(getCacheHitRatio())
            .totalSecurityEvents(getTotalSecurityEvents())
            .totalThreatsDetected(getTotalThreatsDetected())
            .activeConnections(getActiveConnections())
            .kafkaConsumerLag(kafkaConsumerLag.get())
            .kafkaProducerLag(kafkaProducerLag.get())
            .cacheSize(cacheSize.get())
            .build();
    }

    // =====================================================================
    // Metrics Snapshot DTO
    // =====================================================================

    @lombok.Data
    @lombok.Builder
    public static class MetricsSnapshot {
        private long timestamp;
        private long totalMemoriesStored;
        private long activeMemories;
        private long expiredMemories;
        private double repairSuccessRate;
        private double cacheHitRatio;
        private long totalSecurityEvents;
        private long totalThreatsDetected;
        private long activeConnections;
        private long kafkaConsumerLag;
        private long kafkaProducerLag;
        private long cacheSize;
    }
}
