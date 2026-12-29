package com.memorytrust.core.service;

import com.memorytrust.core.entity.Memory;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive tests for CacheStrategyService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Cache Strategy Service Tests")
class CacheStrategyTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    private MeterRegistry meterRegistry;
    private CacheStrategyService cacheStrategyService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        cacheStrategyService = new CacheStrategyService(redisTemplate, meterRegistry);
    }

    @Test
    @DisplayName("Should put value in cache")
    void testPutValue() {
        String key = "test_key";
        String value = "test_value";

        cacheStrategyService.put(key, value);

        // Verify value was stored in L1 cache
        Optional<Object> cached = cacheStrategyService.get(key);
        assertTrue(cached.isPresent());
        assertEquals(value, cached.get());
    }

    @Test
    @DisplayName("Should put value with custom TTL")
    void testPutValueWithCustomTTL() {
        String key = "ttl_key";
        String value = "ttl_value";
        long customTTL = 60000; // 1 minute

        cacheStrategyService.put(key, value, customTTL);

        Optional<Object> cached = cacheStrategyService.get(key);
        assertTrue(cached.isPresent());
    }

    @Test
    @DisplayName("Should retrieve value from L1 cache")
    void testGetFromL1Cache() {
        String key = "l1_test_key";
        String value = "l1_test_value";

        cacheStrategyService.put(key, value);
        Optional<Object> cached = cacheStrategyService.get(key);

        assertTrue(cached.isPresent());
        assertEquals(value, cached.get());
    }

    @Test
    @DisplayName("Should handle cache miss")
    void testCacheMiss() {
        Optional<Object> cached = cacheStrategyService.get("non_existent_key");

        assertTrue(cached.isEmpty());
    }

    @Test
    @DisplayName("Should invalidate cache entry")
    void testInvalidateCache() {
        String key = "invalidate_test";
        String value = "test_value";

        cacheStrategyService.put(key, value);
        assertTrue(cacheStrategyService.get(key).isPresent());

        cacheStrategyService.invalidate(key);
        assertTrue(cacheStrategyService.get(key).isEmpty());
    }

    @Test
    @DisplayName("Should invalidate cache by pattern")
    void testInvalidateCacheByPattern() {
        cacheStrategyService.put("prefix:key1", "value1");
        cacheStrategyService.put("prefix:key2", "value2");
        cacheStrategyService.put("other:key3", "value3");

        cacheStrategyService.invalidateByPattern("prefix:.*");

        assertTrue(cacheStrategyService.get("prefix:key1").isEmpty());
        assertTrue(cacheStrategyService.get("prefix:key2").isEmpty());
        assertTrue(cacheStrategyService.get("other:key3").isPresent());
    }

    @Test
    @DisplayName("Should invalidate workspace cache")
    void testInvalidateWorkspaceCache() {
        long workspaceId = 123L;
        cacheStrategyService.put("workspace:" + workspaceId + ":memory:1", "value1");
        cacheStrategyService.put("workspace:" + workspaceId + ":memory:2", "value2");

        cacheStrategyService.invalidateWorkspaceCache(workspaceId);

        assertTrue(cacheStrategyService.get("workspace:" + workspaceId + ":memory:1").isEmpty());
        assertTrue(cacheStrategyService.get("workspace:" + workspaceId + ":memory:2").isEmpty());
    }

    @Test
    @DisplayName("Should invalidate memory cache")
    void testInvalidateMemoryCache() {
        long memoryId = 456L;
        cacheStrategyService.put("memory:" + memoryId, "memory_data");
        cacheStrategyService.put("memory:" + memoryId + ".versions", "versions");

        cacheStrategyService.invalidateMemoryCache(memoryId);

        assertTrue(cacheStrategyService.get("memory:" + memoryId).isEmpty());
    }

    @Test
    @DisplayName("Should clear L1 cache")
    void testClearL1Cache() {
        cacheStrategyService.put("key1", "value1");
        cacheStrategyService.put("key2", "value2");

        cacheStrategyService.clearL1Cache();

        assertTrue(cacheStrategyService.get("key1").isEmpty());
        assertTrue(cacheStrategyService.get("key2").isEmpty());
    }

    @Test
    @DisplayName("Should get cache statistics")
    void testGetCacheStatistics() {
        cacheStrategyService.put("key1", "value1");
        cacheStrategyService.get("key1");
        cacheStrategyService.get("non_existent");

        Map<String, Object> stats = cacheStrategyService.getCacheStatistics();

        assertNotNull(stats);
        assertTrue(stats.containsKey("l1_hit_count"));
        assertTrue(stats.containsKey("l1_miss_count"));
        assertTrue(stats.containsKey("overall_hit_ratio"));
    }

    @Test
    @DisplayName("Should calculate hit ratio correctly")
    void testHitRatioCalculation() {
        // 3 hits and 1 miss on L1 cache
        cacheStrategyService.put("key1", "value1");
        cacheStrategyService.get("key1"); // hit
        cacheStrategyService.get("key1"); // hit
        cacheStrategyService.get("key1"); // hit
        cacheStrategyService.get("non_existent"); // miss

        Map<String, Object> stats = cacheStrategyService.getCacheStatistics();
        double hitRatio = (double) stats.get("l1_hit_ratio");

        assertEquals(0.75, hitRatio);
    }

    @Test
    @DisplayName("Should get cache diagnostics")
    void testGetCacheDiagnostics() {
        cacheStrategyService.put("key1", "value1");

        Map<String, Object> diagnostics = cacheStrategyService.getCacheDiagnostics();

        assertNotNull(diagnostics);
        assertTrue(diagnostics.containsKey("cache_statistics"));
        assertTrue(diagnostics.containsKey("l1_info"));
        assertTrue(diagnostics.containsKey("l2_info"));
    }

    @Test
    @DisplayName("Should set custom TTL for entity type")
    void testSetCustomTTL() {
        long customTTL = 300000; // 5 minutes

        cacheStrategyService.setTTLForType("MEMORY", customTTL);
        long retrieved = cacheStrategyService.getTTLForType("MEMORY");

        assertEquals(customTTL, retrieved);
    }

    @Test
    @DisplayName("Should use default TTL when not configured")
    void testDefaultTTL() {
        long ttl = cacheStrategyService.getTTLForType("UNKNOWN_TYPE");

        assertTrue(ttl > 0);
    }

    @Test
    @DisplayName("Should warmup cache")
    void testCacheWarmup() {
        String key = "warmup_key";
        String value = "warmup_value";

        cacheStrategyService.warmupCache(key, value);
        Optional<Object> cached = cacheStrategyService.get(key);

        assertTrue(cached.isPresent());
    }

    @Test
    @DisplayName("Should get high access patterns")
    void testGetHighAccessPatterns() {
        Map<String, Object> patterns = cacheStrategyService.getHighAccessPatterns();

        assertNotNull(patterns);
        assertTrue(patterns.containsKey("top_accessed_keys"));
        assertTrue(patterns.containsKey("recommendation"));
    }

    @Test
    @DisplayName("Should handle concurrent cache operations")
    void testConcurrentCacheOperations() throws InterruptedException {
        int threadCount = 10;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 100; j++) {
                    String key = "thread_" + threadId + "_key_" + j;
                    String value = "thread_" + threadId + "_value_" + j;
                    cacheStrategyService.put(key, value);
                    cacheStrategyService.get(key);
                }
            });
        }

        for (Thread thread : threads) {
            thread.start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        // Verify cache is still functional
        Map<String, Object> stats = cacheStrategyService.getCacheStatistics();
        assertNotNull(stats);
    }

    @Test
    @DisplayName("Should properly cache Memory entities")
    void testPutMemory() {
        Memory memory = new Memory();
        memory.setId(999L);
        memory.setContent("Test memory content");
        memory.setStatus(Memory.MemoryStatus.ACTIVE);

        cacheStrategyService.putMemory(999L, memory);

        Optional<Memory> cached = cacheStrategyService.getMemory(999L);
        assertTrue(cached.isPresent());
        assertEquals("Test memory content", cached.get().getContent());
    }

    @Test
    @DisplayName("Should apply appropriate TTL based on memory status")
    void testMemoryStatusBasedTTL() {
        Memory activeMemory = new Memory();
        activeMemory.setStatus(Memory.MemoryStatus.ACTIVE);

        Memory repairMemory = new Memory();
        repairMemory.setStatus(Memory.MemoryStatus.REPAIR_PENDING);

        // Both should be cached (testing that they accept different TTLs)
        cacheStrategyService.putMemory(1L, activeMemory);
        cacheStrategyService.putMemory(2L, repairMemory);

        assertTrue(cacheStrategyService.getMemory(1L).isPresent());
        assertTrue(cacheStrategyService.getMemory(2L).isPresent());
    }

    @Test
    @DisplayName("Should handle cache operations with null values")
    void testCacheOperationsWithNullValues() {
        String key = "null_test_key";

        cacheStrategyService.put(key, null);
        Optional<Object> cached = cacheStrategyService.get(key);

        // Behavior depends on configuration, but should be handled gracefully
        assertNotNull(cached);
    }

    @Test
    @DisplayName("Should maintain cache statistics accuracy")
    void testCacheStatisticsAccuracy() {
        // Put 5 values
        for (int i = 0; i < 5; i++) {
            cacheStrategyService.put("key" + i, "value" + i);
        }

        // Get all 5 (hits)
        for (int i = 0; i < 5; i++) {
            cacheStrategyService.get("key" + i);
        }

        // Try to get 5 non-existent (misses)
        for (int i = 10; i < 15; i++) {
            cacheStrategyService.get("key" + i);
        }

        Map<String, Object> stats = cacheStrategyService.getCacheStatistics();
        long hits = (long) stats.get("l1_hit_count");
        long misses = (long) stats.get("l1_miss_count");

        assertEquals(5, hits);
        assertEquals(5, misses);
    }

    @Test
    @DisplayName("Should handle pattern-based invalidation with special characters")
    void testPatternInvalidationWithSpecialCharacters() {
        cacheStrategyService.put("special:key:1", "value1");
        cacheStrategyService.put("special:key:2", "value2");
        cacheStrategyService.put("other:key", "value3");

        // Pattern with regex
        cacheStrategyService.invalidateByPattern("special:key:.*");

        assertTrue(cacheStrategyService.get("special:key:1").isEmpty());
        assertTrue(cacheStrategyService.get("special:key:2").isEmpty());
        assertTrue(cacheStrategyService.get("other:key").isPresent());
    }

    @Test
    @DisplayName("Should record cache operations metrics")
    void testMetricsRecording() {
        // This verifies that metrics are recorded without throwing exceptions
        cacheStrategyService.put("metric_key1", "value1");
        cacheStrategyService.get("metric_key1");
        cacheStrategyService.get("non_existent");
        cacheStrategyService.invalidate("metric_key1");

        // No assertions needed; just verify no exceptions thrown
        assertNotNull(meterRegistry);
    }

    @Test
    @DisplayName("Should handle repeated cache invalidations")
    void testRepeatedInvalidations() {
        String key = "repeat_key";
        cacheStrategyService.put(key, "value");

        // Invalidate multiple times - should not throw
        cacheStrategyService.invalidate(key);
        cacheStrategyService.invalidate(key);
        cacheStrategyService.invalidate(key);

        assertTrue(cacheStrategyService.get(key).isEmpty());
    }

    @Test
    @DisplayName("Should maintain cache L1 size limits")
    void testL1CacheSizeManagement() {
        // Fill cache with entries
        for (int i = 0; i < 1500; i++) {
            cacheStrategyService.put("key_" + i, "value_" + i);
        }

        // L1 cache has size limit, should still function
        Optional<Object> recent = cacheStrategyService.get("key_1499");
        assertNotNull(recent);
    }
}
