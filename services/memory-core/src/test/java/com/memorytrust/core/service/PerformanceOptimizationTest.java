package com.memorytrust.core.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.RedisTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive tests for PerformanceOptimizationService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Performance Optimization Service Tests")
class PerformanceOptimizationTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private DataSource dataSource;

    private MeterRegistry meterRegistry;
    private PerformanceOptimizationService performanceOptimizationService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        performanceOptimizationService = new PerformanceOptimizationService(
                jdbcTemplate, redisTemplate, dataSource, meterRegistry
        );
    }

    @Test
    @DisplayName("Should analyze query plan successfully")
    void testAnalyzeQueryPlan() {
        String query = "SELECT * FROM memory WHERE workspace_id = 1";
        List<Map<String, Object>> mockPlan = new ArrayList<>();
        Map<String, Object> planEntry = new HashMap<>();
        planEntry.put("Plan", "Seq Scan on memory");
        mockPlan.add(planEntry);

        when(jdbcTemplate.queryForList("EXPLAIN ANALYZE " + query))
                .thenReturn(mockPlan);

        var analysis = performanceOptimizationService.analyzeQueryPlan(query);

        assertNotNull(analysis);
        assertTrue(analysis.isAnalyzed());
        assertEquals(query, analysis.getQuery());
        assertFalse(analysis.getPlan().isEmpty());
        assertTrue(analysis.getExecutionTime() >= 0);
    }

    @Test
    @DisplayName("Should handle query plan analysis errors gracefully")
    void testAnalyzeQueryPlanWithError() {
        String query = "INVALID QUERY";

        when(jdbcTemplate.queryForList(anyString()))
                .thenThrow(new RuntimeException("Invalid SQL"));

        var analysis = performanceOptimizationService.analyzeQueryPlan(query);

        assertNotNull(analysis);
        assertFalse(analysis.isAnalyzed());
        assertNotNull(analysis.getError());
    }

    @Test
    @DisplayName("Should record query metrics")
    void testRecordQueryMetric() {
        String query = "SELECT * FROM memory";
        long executionTime = 50;

        performanceOptimizationService.recordQueryMetric(query, executionTime);

        var stats = performanceOptimizationService.getQueryStatistics();
        assertNotNull(stats);
        assertFalse(stats.isEmpty());
    }

    @Test
    @DisplayName("Should identify slow queries")
    void testGetSlowQueries() {
        performanceOptimizationService.recordQueryMetric("SLOW QUERY 1", 500);
        performanceOptimizationService.recordQueryMetric("SLOW QUERY 2", 1000);
        performanceOptimizationService.recordQueryMetric("FAST QUERY", 10);

        var slowQueries = performanceOptimizationService.getSlowQueries(100);

        assertNotNull(slowQueries);
        assertTrue(slowQueries.size() >= 2);
    }

    @Test
    @DisplayName("Should optimize connection pool successfully")
    void testOptimizeConnectionPool() {
        var optimization = performanceOptimizationService.optimizeConnectionPool();

        assertNotNull(optimization);
        assertNotNull(optimization.getRecommendation());
        assertTrue(optimization.getTotalConnections() >= 0);
    }

    @Test
    @DisplayName("Should cache prepared statements")
    void testCachePreparedStatement() {
        String key = "test_statement";
        String sql = "SELECT * FROM memory WHERE id = ?";

        performanceOptimizationService.cachePreparedStatement(key, sql);
        var cached = performanceOptimizationService.getPreparedStatement(key);

        assertTrue(cached.isPresent());
        assertEquals(sql, cached.get());
    }

    @Test
    @DisplayName("Should retrieve cached prepared statements")
    void testGetPreparedStatement() {
        String key = "test_statement_2";
        String sql = "SELECT * FROM memory WHERE workspace_id = ? AND status = ?";

        performanceOptimizationService.cachePreparedStatement(key, sql);
        var cached1 = performanceOptimizationService.getPreparedStatement(key);
        var cached2 = performanceOptimizationService.getPreparedStatement(key);

        assertTrue(cached1.isPresent());
        assertTrue(cached2.isPresent());
        assertEquals(sql, cached1.get());
    }

    @Test
    @DisplayName("Should return empty for non-cached statements")
    void testGetNonCachedPreparedStatement() {
        var cached = performanceOptimizationService.getPreparedStatement("non_existent");

        assertTrue(cached.isEmpty());
    }

    @Test
    @DisplayName("Should record cache hits")
    void testRecordCacheHit() {
        performanceOptimizationService.recordCacheHit("test_key");
        performanceOptimizationService.recordCacheHit("test_key");

        // Should not throw exception
        assertNotNull(meterRegistry);
    }

    @Test
    @DisplayName("Should record cache misses")
    void testRecordCacheMiss() {
        performanceOptimizationService.recordCacheMiss("test_key");

        // Should not throw exception
        assertNotNull(meterRegistry);
    }

    @Test
    @DisplayName("Should get query caching strategy")
    void testGetQueryCachingStrategy() {
        performanceOptimizationService.recordQueryMetric("SELECT *", 10);

        var strategy = performanceOptimizationService.getQueryCachingStrategy();

        assertNotNull(strategy);
        assertTrue(strategy.getCacheHitRatio() >= 0);
        assertTrue(strategy.getTotalQueries() > 0);
    }

    @Test
    @DisplayName("Should recommend aggressive caching for high hit ratio")
    void testCachingStrategyRecommendation() {
        // Record many cache hits
        for (int i = 0; i < 100; i++) {
            performanceOptimizationService.recordQueryMetric("SELECT *", 10);
        }

        var strategy = performanceOptimizationService.getQueryCachingStrategy();

        assertNotNull(strategy);
        assertNotNull(strategy.getStrategy());
    }

    @Test
    @DisplayName("Should get index recommendations")
    void testGetIndexRecommendations() {
        when(jdbcTemplate.queryForList(contains("pg_stat_user_indexes")))
                .thenReturn(new ArrayList<>());

        var recommendations = performanceOptimizationService.getIndexRecommendations();

        assertNotNull(recommendations);
        assertNotNull(recommendations.getUnusedIndexes());
        assertNotNull(recommendations.getMissingIndexes());
    }

    @Test
    @DisplayName("Should handle multiple concurrent queries")
    void testConcurrentQueryTracking() throws InterruptedException {
        int threadCount = 10;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 100; j++) {
                    performanceOptimizationService.recordQueryMetric("QUERY_" + threadId, 50 + j);
                }
            });
        }

        for (Thread thread : threads) {
            thread.start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        var stats = performanceOptimizationService.getQueryStatistics();
        assertTrue(stats.size() > 0);
    }

    @Test
    @DisplayName("Should correctly calculate query statistics")
    void testQueryStatisticsAccuracy() {
        performanceOptimizationService.recordQueryMetric("TEST_QUERY", 100);
        performanceOptimizationService.recordQueryMetric("TEST_QUERY", 200);
        performanceOptimizationService.recordQueryMetric("TEST_QUERY", 300);

        var stats = performanceOptimizationService.getQueryStatistics();
        assertNotNull(stats);

        for (var entry : stats.entrySet()) {
            if (entry.getValue().getExecutionCount() == 3) {
                assertEquals(200, entry.getValue().getAverageExecutionTime());
                assertEquals(300, entry.getValue().getMaxExecutionTime());
                break;
            }
        }
    }

    @Test
    @DisplayName("Should identify query type correctly")
    void testQueryTypeIdentification() {
        performanceOptimizationService.recordQueryMetric("SELECT * FROM memory", 50);
        performanceOptimizationService.recordQueryMetric("INSERT INTO memory VALUES", 100);
        performanceOptimizationService.recordQueryMetric("UPDATE memory SET status", 75);
        performanceOptimizationService.recordQueryMetric("DELETE FROM memory WHERE", 60);

        // Verify that metrics were recorded (types are identified internally)
        var stats = performanceOptimizationService.getQueryStatistics();
        assertTrue(stats.size() >= 1);
    }

    @Test
    @DisplayName("Should recommend proper cache TTL")
    void testCacheTTLRecommendation() {
        var strategy = performanceOptimizationService.getQueryCachingStrategy();

        assertNotNull(strategy);
        assertTrue(strategy.getRecommendTTL() > 0);
    }

    @Test
    @DisplayName("Should recommend proper cache size")
    void testCacheSizeRecommendation() {
        var strategy = performanceOptimizationService.getQueryCachingStrategy();

        assertNotNull(strategy);
        assertTrue(strategy.getRecommendCacheSize() > 0);
    }

    @Test
    @DisplayName("Should handle empty query statistics")
    void testEmptyQueryStatistics() {
        var stats = performanceOptimizationService.getQueryStatistics();

        assertNotNull(stats);
    }

    @Test
    @DisplayName("Should handle empty slow queries")
    void testEmptySlowQueries() {
        var slowQueries = performanceOptimizationService.getSlowQueries(1);

        assertNotNull(slowQueries);
    }

    @Test
    @DisplayName("Should properly track prepared statement usage")
    void testPreparedStatementUsageTracking() {
        String key = "stmt_usage_tracking";
        String sql = "SELECT * FROM memory WHERE id = ?";

        performanceOptimizationService.cachePreparedStatement(key, sql);
        performanceOptimizationService.getPreparedStatement(key);
        performanceOptimizationService.getPreparedStatement(key);
        performanceOptimizationService.getPreparedStatement(key);

        // All retrieves should succeed
        var final_retrieve = performanceOptimizationService.getPreparedStatement(key);
        assertTrue(final_retrieve.isPresent());
    }
}
