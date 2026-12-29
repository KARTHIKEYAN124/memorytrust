package com.memorytrust.core.dto;

import lombok.*;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Performance Metrics DTOs for comprehensive performance monitoring.
 */
public class PerformanceMetrics {

    /**
     * Query Plan Analysis DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QueryPlanAnalysis implements Serializable {
        private String query;
        private long executionTime;
        private List<Map<String, Object>> plan;
        private boolean analyzed;
        private long timestamp;
        private List<String> recommendations;
        private String error;
    }

    /**
     * Index Recommendation DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IndexRecommendation implements Serializable {
        private List<Map<String, Object>> unusedIndexes;
        private List<Map<String, Object>> missingIndexes;
        private List<Map<String, Object>> bloatedIndexes;
        private long totalRecommendations;
        private long generatedAt;
        private String error;
    }

    /**
     * Connection Pool Optimization DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConnectionPoolOptimization implements Serializable {
        private int activeConnections;
        private int idleConnections;
        private int totalConnections;
        private PoolOptimizationRecommendation recommendation;
        private long optimizationTime;
        private String error;
    }

    /**
     * Pool Optimization Recommendation DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PoolOptimizationRecommendation implements Serializable {
        private int recommendedMaxPoolSize;
        private int recommendedMinIdle;
        private long connectionTimeoutMs;
        private long idleTimeoutMs;
        private long maxLifetimeMs;
    }

    /**
     * Query Caching Strategy DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QueryCachingStrategy implements Serializable {
        private double cacheHitRatio;
        private long cacheHits;
        private long cacheMisses;
        private long totalQueries;
        private long recommendTTL;
        private long recommendCacheSize;
        private String strategy;
        private long generatedAt;
    }

    /**
     * Latency Metrics DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LatencyMetrics implements Serializable {
        private long p50LatencyMs;
        private long p95LatencyMs;
        private long p99LatencyMs;
        private long maxLatencyMs;
        private long minLatencyMs;
        private double averageLatencyMs;
        private long totalRequestCount;
        private long timestamp;
    }

    /**
     * Throughput Metrics DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ThroughputMetrics implements Serializable {
        private long operationsPerSecond;
        private long totalOperations;
        private long successfulOperations;
        private long failedOperations;
        private double successRate;
        private long windowStartTime;
        private long windowEndTime;
        private String operationType;
    }

    /**
     * Query Execution Metrics DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QueryExecutionMetrics implements Serializable {
        private String queryType;
        private long totalExecutions;
        private long totalTimeMs;
        private long maxTimeMs;
        private long minTimeMs;
        private double averageTimeMs;
        private long cacheHits;
        private long cacheMisses;
        private double cacheHitRatio;
    }

    /**
     * Database Health Check DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DatabaseHealthCheck implements Serializable {
        private boolean healthy;
        private String status;
        private long responseTimeMs;
        private long connectionCount;
        private long tableCount;
        private long totalIndexes;
        private String message;
        private long timestamp;
    }

    /**
     * Performance Report DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PerformanceReport implements Serializable {
        private LatencyMetrics latencyMetrics;
        private ThroughputMetrics throughputMetrics;
        private QueryCachingStrategy cachingStrategy;
        private ConnectionPoolOptimization connectionPoolMetrics;
        private List<QueryExecutionMetrics> topSlowQueries;
        private DatabaseHealthCheck databaseHealth;
        private Map<String, Object> recommendations;
        private long generatedAt;
    }

    /**
     * Performance Optimization Recommendation DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationRecommendation implements Serializable {
        private String category; // INDEXING, CACHING, QUERY, POOLING, etc.
        private String description;
        private String action;
        private double expectedImprovement; // percentage improvement
        private int priority; // 1-5, where 5 is highest
        private long generatedAt;
    }
}
