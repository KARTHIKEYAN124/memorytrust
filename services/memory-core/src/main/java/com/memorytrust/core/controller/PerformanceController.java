package com.memorytrust.core.controller;

import com.memorytrust.core.dto.PerformanceMetrics;
import com.memorytrust.core.service.BatchProcessingService;
import com.memorytrust.core.service.CacheStrategyService;
import com.memorytrust.core.service.PerformanceOptimizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Performance Controller for performance monitoring and optimization endpoints.
 * Provides endpoints for query profiling, latency metrics, throughput monitoring,
 * and batch processing management.
 */
@Slf4j
@RestController
@RequestMapping("/v1/performance")
@RequiredArgsConstructor
public class PerformanceController {

    private final PerformanceOptimizationService performanceOptimizationService;
    private final CacheStrategyService cacheStrategyService;
    private final BatchProcessingService batchProcessingService;

    /**
     * Analyzes a query execution plan.
     * GET /v1/performance/query-plan?query={sql_query}
     */
    @GetMapping("/query-plan")
    public ResponseEntity<PerformanceMetrics.QueryPlanAnalysis> analyzeQueryPlan(
            @RequestParam String query) {
        log.info("Analyzing query plan for: {}", query);

        PerformanceMetrics.QueryPlanAnalysis analysis =
                performanceOptimizationService.analyzeQueryPlan(query);

        return ResponseEntity.ok(analysis);
    }

    /**
     * Gets index recommendations based on database statistics.
     * GET /v1/performance/index-recommendations
     */
    @GetMapping("/index-recommendations")
    public ResponseEntity<PerformanceMetrics.IndexRecommendation> getIndexRecommendations() {
        log.info("Fetching index recommendations");

        PerformanceMetrics.IndexRecommendation recommendations =
                performanceOptimizationService.getIndexRecommendations();

        return ResponseEntity.ok(recommendations);
    }

    /**
     * Optimizes connection pool settings.
     * GET /v1/performance/connection-pool
     */
    @GetMapping("/connection-pool")
    public ResponseEntity<PerformanceMetrics.ConnectionPoolOptimization> optimizeConnectionPool() {
        log.info("Optimizing connection pool");

        PerformanceMetrics.ConnectionPoolOptimization optimization =
                performanceOptimizationService.optimizeConnectionPool();

        return ResponseEntity.ok(optimization);
    }

    /**
     * Gets query caching strategy recommendations.
     * GET /v1/performance/caching-strategy
     */
    @GetMapping("/caching-strategy")
    public ResponseEntity<PerformanceMetrics.QueryCachingStrategy> getCachingStrategy() {
        log.info("Fetching caching strategy recommendations");

        PerformanceMetrics.QueryCachingStrategy strategy =
                performanceOptimizationService.getQueryCachingStrategy();

        return ResponseEntity.ok(strategy);
    }

    /**
     * Gets slow queries from monitoring data.
     * GET /v1/performance/slow-queries?threshold={milliseconds}
     */
    @GetMapping("/slow-queries")
    public ResponseEntity<?> getSlowQueries(
            @RequestParam(defaultValue = "100") long threshold) {
        log.info("Fetching slow queries with threshold: {} ms", threshold);

        return ResponseEntity.ok(Map.of(
                "threshold_ms", threshold,
                "slow_queries", performanceOptimizationService.getSlowQueries(threshold),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets detailed query statistics.
     * GET /v1/performance/query-statistics
     */
    @GetMapping("/query-statistics")
    public ResponseEntity<?> getQueryStatistics() {
        log.info("Fetching query statistics");

        return ResponseEntity.ok(Map.of(
                "query_statistics", performanceOptimizationService.getQueryStatistics(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets cache statistics and diagnostics.
     * GET /v1/performance/cache-stats
     */
    @GetMapping("/cache-stats")
    public ResponseEntity<?> getCacheStatistics() {
        log.info("Fetching cache statistics");

        return ResponseEntity.ok(Map.of(
                "statistics", cacheStrategyService.getCacheStatistics(),
                "diagnostics", cacheStrategyService.getCacheDiagnostics(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets detailed cache diagnostics.
     * GET /v1/performance/cache-diagnostics
     */
    @GetMapping("/cache-diagnostics")
    public ResponseEntity<?> getCacheDiagnostics() {
        log.info("Fetching cache diagnostics");

        return ResponseEntity.ok(cacheStrategyService.getCacheDiagnostics());
    }

    /**
     * Clears the L1 in-memory cache.
     * POST /v1/performance/cache/clear-l1
     */
    @PostMapping("/cache/clear-l1")
    public ResponseEntity<?> clearL1Cache() {
        log.info("Clearing L1 cache");
        cacheStrategyService.clearL1Cache();

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "L1 cache cleared",
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Invalidates specific cache entry.
     * POST /v1/performance/cache/invalidate
     */
    @PostMapping("/cache/invalidate")
    public ResponseEntity<?> invalidateCache(
            @RequestParam String key) {
        log.info("Invalidating cache for key: {}", key);
        cacheStrategyService.invalidate(key);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Cache entry invalidated",
                "key", key,
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Invalidates cache by pattern.
     * POST /v1/performance/cache/invalidate-pattern
     */
    @PostMapping("/cache/invalidate-pattern")
    public ResponseEntity<?> invalidateCacheByPattern(
            @RequestParam String pattern) {
        log.info("Invalidating cache entries matching pattern: {}", pattern);
        cacheStrategyService.invalidateByPattern(pattern);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Cache entries invalidated",
                "pattern", pattern,
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets batch processing queue statistics.
     * GET /v1/performance/batch/queue-stats
     */
    @GetMapping("/batch/queue-stats")
    public ResponseEntity<?> getQueueStatistics() {
        log.info("Fetching batch queue statistics");

        return ResponseEntity.ok(Map.of(
                "queue_statistics", batchProcessingService.getQueueStatistics(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets detailed batch processing statistics.
     * GET /v1/performance/batch/statistics
     */
    @GetMapping("/batch/statistics")
    public ResponseEntity<?> getBatchStatistics() {
        log.info("Fetching batch processing statistics");

        return ResponseEntity.ok(Map.of(
                "batch_statistics", batchProcessingService.getBatchProcessingStatistics(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets active batch jobs.
     * GET /v1/performance/batch/active
     */
    @GetMapping("/batch/active")
    public ResponseEntity<?> getActiveBatchJobs() {
        log.info("Fetching active batch jobs");

        return ResponseEntity.ok(Map.of(
                "active_jobs", batchProcessingService.getActiveBatchJobs(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets completed batch jobs.
     * GET /v1/performance/batch/completed
     */
    @GetMapping("/batch/completed")
    public ResponseEntity<?> getCompletedBatchJobs() {
        log.info("Fetching completed batch jobs");

        return ResponseEntity.ok(Map.of(
                "completed_jobs", batchProcessingService.getCompletedBatchJobs(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * Gets specific batch job status.
     * GET /v1/performance/batch/jobs/{jobId}
     */
    @GetMapping("/batch/jobs/{jobId}")
    public ResponseEntity<?> getBatchJobStatus(
            @PathVariable String jobId) {
        log.info("Fetching batch job status for: {}", jobId);

        return batchProcessingService.getJobStatus(jobId)
                .map(status -> ResponseEntity.ok(Map.of(
                        "job_status", status,
                        "timestamp", System.currentTimeMillis()
                )))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                        "error", "Job not found",
                        "jobId", jobId
                )));
    }

    /**
     * Gets comprehensive performance report.
     * GET /v1/performance/report
     */
    @GetMapping("/report")
    public ResponseEntity<?> getPerformanceReport() {
        log.info("Generating comprehensive performance report");

        Map<String, Object> report = Map.of(
                "query_metrics", Map.of(
                        "statistics", performanceOptimizationService.getQueryStatistics(),
                        "slow_queries", performanceOptimizationService.getSlowQueries(100),
                        "caching_strategy", performanceOptimizationService.getQueryCachingStrategy()
                ),
                "cache_metrics", Map.of(
                        "statistics", cacheStrategyService.getCacheStatistics(),
                        "high_access_patterns", cacheStrategyService.getHighAccessPatterns()
                ),
                "database_metrics", Map.of(
                        "index_recommendations", performanceOptimizationService.getIndexRecommendations(),
                        "connection_pool", performanceOptimizationService.optimizeConnectionPool()
                ),
                "batch_processing_metrics", Map.of(
                        "queue_stats", batchProcessingService.getQueueStatistics(),
                        "batch_statistics", batchProcessingService.getBatchProcessingStatistics(),
                        "active_jobs", batchProcessingService.getActiveBatchJobs()
                ),
                "timestamp", System.currentTimeMillis()
        );

        return ResponseEntity.ok(report);
    }

    /**
     * Health check endpoint for performance monitoring.
     * GET /v1/performance/health
     */
    @GetMapping("/health")
    public ResponseEntity<?> performanceHealth() {
        log.debug("Performance health check");

        Map<String, Object> cacheStats = cacheStrategyService.getCacheStatistics();
        Map<String, Object> queueStats = batchProcessingService.getQueueStatistics();

        boolean healthy = true;
        String status = "HEALTHY";
        String message = "All systems operational";

        double cacheHitRatio = (double) cacheStats.getOrDefault("overall_hit_ratio", 0.0);
        if (cacheHitRatio < 0.3) {
            status = "DEGRADED";
            message = "Cache hit ratio below 30%";
        }

        return ResponseEntity.ok(Map.of(
                "status", status,
                "message", message,
                "healthy", healthy,
                "cache_health", Map.of(
                        "hit_ratio", cacheHitRatio
                ),
                "queue_health", Map.of(
                        "queue_size", queueStats.get("queueSize"),
                        "active_jobs", queueStats.get("activeBatchJobs")
                ),
                "timestamp", System.currentTimeMillis()
        ));
    }
}
