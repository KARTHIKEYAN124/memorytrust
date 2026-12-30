package com.memorytrust.core.service;

import com.memorytrust.core.dto.PerformanceMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Performance Optimization Service for comprehensive database and query optimization.
 * Provides query plan analysis, index recommendations, connection pool optimization,
 * and query result caching strategies.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PerformanceOptimizationService {

    private final JdbcTemplate jdbcTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final DataSource dataSource;
    private final MeterRegistry meterRegistry;

    // Query statistics tracking
    private final ConcurrentHashMap<String, QueryStatistics> queryStats = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, PreparedStatementCache> preparedStatementCache = new ConcurrentHashMap<>();
    private final AtomicLong totalQueries = new AtomicLong(0);
    private final AtomicLong totalCacheMisses = new AtomicLong(0);
    private final AtomicLong totalCacheHits = new AtomicLong(0);

    /**
     * Analyzes query execution plan for performance optimization.
     */
    @Transactional(readOnly = true)
    public PerformanceMetrics.QueryPlanAnalysis analyzeQueryPlan(String query) {
        log.debug("Analyzing query plan for: {}", query);
        try {
            long startTime = System.nanoTime();

            List<Map<String, Object>> plan = jdbcTemplate.queryForList("EXPLAIN ANALYZE " + query);

            long duration = System.nanoTime() - startTime;
            long durationMs = duration / 1_000_000;

            recordQueryMetric(query, durationMs);

            return PerformanceMetrics.QueryPlanAnalysis.builder()
                    .query(query)
                    .executionTime(durationMs)
                    .plan(plan)
                    .analyzed(true)
                    .timestamp(System.currentTimeMillis())
                    .recommendations(generateRecommendations(query, plan))
                    .build();
        } catch (Exception e) {
            log.error("Error analyzing query plan: {}", query, e);
            return PerformanceMetrics.QueryPlanAnalysis.builder()
                    .query(query)
                    .analyzed(false)
                    .error(e.getMessage())
                    .build();
        }
    }

    /**
     * Provides index recommendations based on current database statistics.
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "indexRecommendations", unless = "#result == null")
    public PerformanceMetrics.IndexRecommendation getIndexRecommendations() {
        log.debug("Generating index recommendations");
        try {
            List<Map<String, Object>> unusedIndexes = findUnusedIndexes();
            List<Map<String, Object>> missingIndexes = findMissingIndexes();
            List<Map<String, Object>> bloatedIndexes = findBloatedIndexes();

            return PerformanceMetrics.IndexRecommendation.builder()
                    .unusedIndexes(unusedIndexes)
                    .missingIndexes(missingIndexes)
                    .bloatedIndexes(bloatedIndexes)
                    .totalRecommendations(unusedIndexes.size() + missingIndexes.size() + bloatedIndexes.size())
                    .generatedAt(System.currentTimeMillis())
                    .build();
        } catch (Exception e) {
            log.error("Error generating index recommendations", e);
            return PerformanceMetrics.IndexRecommendation.builder()
                    .totalRecommendations(0)
                    .error(e.getMessage())
                    .build();
        }
    }

    /**
     * Optimizes connection pool based on current metrics.
     */
    public PerformanceMetrics.ConnectionPoolOptimization optimizeConnectionPool() {
        log.debug("Optimizing connection pool settings");
        try {
            com.zaxxer.hikari.HikariDataSource hikariDataSource = (com.zaxxer.hikari.HikariDataSource) dataSource;

            int activeConnections = hikariDataSource.getHikariPoolMXBean().getActiveConnections();
            int idleConnections = hikariDataSource.getHikariPoolMXBean().getIdleConnections();
            int totalConnections = activeConnections + idleConnections;

            PerformanceMetrics.PoolOptimizationRecommendation recommendation =
                    recommendPoolSettings(activeConnections, idleConnections, totalConnections);

            return PerformanceMetrics.ConnectionPoolOptimization.builder()
                    .activeConnections(activeConnections)
                    .idleConnections(idleConnections)
                    .totalConnections(totalConnections)
                    .recommendation(recommendation)
                    .optimizationTime(System.currentTimeMillis())
                    .build();
        } catch (Exception e) {
            log.error("Error optimizing connection pool", e);
            return PerformanceMetrics.ConnectionPoolOptimization.builder()
                    .error(e.getMessage())
                    .recommendation(PerformanceMetrics.PoolOptimizationRecommendation.builder()
                            .recommendedMaxPoolSize(10)
                            .recommendedMinIdle(2)
                            .build())
                    .build();
        }
    }

    /**
     * Caches prepared statement for reuse to reduce parsing overhead.
     */
    public void cachePreparedStatement(String key, String sql) {
        log.debug("Caching prepared statement with key: {}", key);
        PreparedStatementCache cache = PreparedStatementCache.builder()
                .key(key)
                .sql(sql)
                .createdAt(System.currentTimeMillis())
                .usageCount(0L)
                .build();
        preparedStatementCache.put(key, cache);
        recordPreparedStatementCached(key);
    }

    /**
     * Retrieves cached prepared statement by key.
     */
    public Optional<String> getPreparedStatement(String key) {
        PreparedStatementCache cache = preparedStatementCache.get(key);
        if (cache != null) {
            cache.incrementUsage();
            recordPreparedStatementHit(key);
            return Optional.of(cache.getSql());
        }
        recordPreparedStatementMiss(key);
        return Optional.empty();
    }

    /**
     * Provides query result caching strategy recommendations.
     */
    public PerformanceMetrics.QueryCachingStrategy getQueryCachingStrategy() {
        log.debug("Generating query caching strategy");

        long totalHits = totalCacheHits.get();
        long totalMisses = totalCacheMisses.get();
        long total = totalHits + totalMisses;

        double hitRatio = total > 0 ? (double) totalHits / total : 0.0;

        return PerformanceMetrics.QueryCachingStrategy.builder()
                .cacheHitRatio(hitRatio)
                .cacheHits(totalHits)
                .cacheMisses(totalMisses)
                .totalQueries(totalQueries.get())
                .recommendTTL(recommendCacheTTL(hitRatio))
                .recommendCacheSize(recommendCacheSize())
                .strategy(determineCachingStrategy(hitRatio))
                .generatedAt(System.currentTimeMillis())
                .build();
    }

    /**
     * Records query execution metrics for analysis.
     */
    public void recordQueryMetric(String query, long executionTimeMs) {
        totalQueries.incrementAndGet();

        String querySignature = hashQuery(query);
        queryStats.compute(querySignature, (k, v) -> {
            if (v == null) {
                v = new QueryStatistics();
            }
            v.recordExecution(executionTimeMs);
            return v;
        });

        Timer.Sample sample = Timer.start(meterRegistry);
        sample.stop(Timer.builder("memory.query.execution")
                .tag("query_type", getQueryType(query))
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry));
    }

    /**
     * Records cache hit for metrics.
     */
    public void recordCacheHit(String cacheKey) {
        totalCacheHits.incrementAndGet();
        Counter.builder("memory.cache.hits")
                .tag("cache_key", cacheKey)
                .register(meterRegistry)
                .increment();
    }

    /**
     * Records cache miss for metrics.
     */
    public void recordCacheMiss(String cacheKey) {
        totalCacheMisses.incrementAndGet();
        Counter.builder("memory.cache.misses")
                .tag("cache_key", cacheKey)
                .register(meterRegistry)
                .increment();
    }

    /**
     * Gets statistics for all tracked queries.
     */
    public Map<String, QueryStatistics> getQueryStatistics() {
        return new HashMap<>(queryStats);
    }

    /**
     * Gets slow queries from statistics.
     */
    public List<Map<String, Object>> getSlowQueries(long thresholdMs) {
        return queryStats.entrySet().stream()
                .filter(e -> e.getValue().getAverageExecutionTime() > thresholdMs)
                .map(e -> Map.<String, Object>of(
                        "querySignature", e.getKey(),
                        "averageTime", e.getValue().getAverageExecutionTime(),
                        "maxTime", e.getValue().getMaxExecutionTime(),
                        "executionCount", e.getValue().getExecutionCount()
                ))
                .sorted((a, b) -> Long.compare((long)b.get("maxTime"), (long)a.get("maxTime")))
                .collect(Collectors.toList());
    }

    // ==================== PRIVATE HELPER METHODS ====================

    private List<Map<String, Object>> findUnusedIndexes() {
        try {
            String query = "SELECT schemaname, tablename, indexname, idx_scan FROM pg_stat_user_indexes " +
                    "WHERE idx_scan < 50 AND indexname NOT LIKE 'pg_toast%' ORDER BY idx_scan ASC";
            return jdbcTemplate.queryForList(query);
        } catch (Exception e) {
            log.error("Error finding unused indexes", e);
            return Collections.emptyList();
        }
    }

    private List<Map<String, Object>> findMissingIndexes() {
        try {
            String query = "SELECT schemaname, tablename, attname, n_distinct FROM pg_stats " +
                    "WHERE schemaname NOT IN ('pg_catalog', 'information_schema') " +
                    "AND n_distinct > 100 ORDER BY n_distinct DESC LIMIT 20";
            return jdbcTemplate.queryForList(query);
        } catch (Exception e) {
            log.error("Error finding missing indexes", e);
            return Collections.emptyList();
        }
    }

    private List<Map<String, Object>> findBloatedIndexes() {
        try {
            String query = "SELECT schemaname, tablename, indexname, " +
                    "pg_size_pretty(pg_relation_size(indexrelid)) AS index_size FROM pg_stat_user_indexes " +
                    "WHERE pg_relation_size(indexrelid) > 1000000 ORDER BY pg_relation_size(indexrelid) DESC";
            return jdbcTemplate.queryForList(query);
        } catch (Exception e) {
            log.error("Error finding bloated indexes", e);
            return Collections.emptyList();
        }
    }

    private List<String> generateRecommendations(String query, List<Map<String, Object>> plan) {
        List<String> recommendations = new ArrayList<>();

        String queryUpper = query.toUpperCase();
        if (queryUpper.contains("SEQUENTIAL SCAN")) {
            recommendations.add("Add index to avoid full table scans");
        }
        if (queryUpper.contains("SORT")) {
            recommendations.add("Consider indexing sort columns");
        }
        if (queryUpper.contains("HASH JOIN")) {
            recommendations.add("Monitor memory usage for hash joins");
        }

        return recommendations;
    }

    private PerformanceMetrics.PoolOptimizationRecommendation recommendPoolSettings(
            int active, int idle, int total) {

        int recommendedMaxPoolSize = Math.min(Math.max(active + idle + 5, 10), 50);
        int recommendedMinIdle = Math.max(active / 2, 2);

        return PerformanceMetrics.PoolOptimizationRecommendation.builder()
                .recommendedMaxPoolSize(recommendedMaxPoolSize)
                .recommendedMinIdle(recommendedMinIdle)
                .connectionTimeoutMs(20000)
                .idleTimeoutMs(300000)
                .maxLifetimeMs(1200000)
                .build();
    }

    private long recommendCacheTTL(double hitRatio) {
        if (hitRatio > 0.8) return 3600000; // 1 hour for high hit ratio
        if (hitRatio > 0.5) return 1800000; // 30 minutes for medium hit ratio
        return 600000; // 10 minutes for low hit ratio
    }

    private long recommendCacheSize() {
        return 1000L; // Recommend cache for up to 1000 entries
    }

    private String determineCachingStrategy(double hitRatio) {
        if (hitRatio > 0.8) return "AGGRESSIVE_CACHING";
        if (hitRatio > 0.5) return "MODERATE_CACHING";
        return "CONSERVATIVE_CACHING";
    }

    private String hashQuery(String query) {
        return Integer.toString(query.hashCode());
    }

    private String getQueryType(String query) {
        String upper = query.toUpperCase().trim();
        if (upper.startsWith("SELECT")) return "SELECT";
        if (upper.startsWith("INSERT")) return "INSERT";
        if (upper.startsWith("UPDATE")) return "UPDATE";
        if (upper.startsWith("DELETE")) return "DELETE";
        return "OTHER";
    }

    private void recordPreparedStatementCached(String key) {
        Counter.builder("memory.prepared_statement.cached")
                .tag("key", key)
                .register(meterRegistry)
                .increment();
    }

    private void recordPreparedStatementHit(String key) {
        Counter.builder("memory.prepared_statement.hits")
                .tag("key", key)
                .register(meterRegistry)
                .increment();
    }

    private void recordPreparedStatementMiss(String key) {
        Counter.builder("memory.prepared_statement.misses")
                .tag("key", key)
                .register(meterRegistry)
                .increment();
    }

    // ==================== INNER CLASSES ====================

    @lombok.Data
    @lombok.NoArgsConstructor
    public static class QueryStatistics {
        private long executionCount = 0;
        private long totalExecutionTime = 0;
        private long maxExecutionTime = 0;
        private long minExecutionTime = Long.MAX_VALUE;

        public void recordExecution(long executionTime) {
            executionCount++;
            totalExecutionTime += executionTime;
            maxExecutionTime = Math.max(maxExecutionTime, executionTime);
            minExecutionTime = Math.min(minExecutionTime, executionTime);
        }

        public long getAverageExecutionTime() {
            return executionCount > 0 ? totalExecutionTime / executionCount : 0;
        }
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class PreparedStatementCache {
        private String key;
        private String sql;
        private long createdAt;
        private long usageCount;

        public void incrementUsage() {
            this.usageCount++;
        }
    }
}
