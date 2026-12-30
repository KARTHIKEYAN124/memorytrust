package com.memorytrust.core.service;

import com.memorytrust.core.entity.Memory;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cache Strategy Manager for multi-level caching across L1 (in-memory) and L2 (Redis).
 * Manages cache invalidation, TTL configuration, and hit/miss metrics.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CacheStrategyService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final MeterRegistry meterRegistry;

    // L1 In-Memory Cache
    private final Map<String, CacheEntry<Object>> l1Cache = new ConcurrentHashMap<>();

    // Cache statistics
    private final AtomicLong l1Hits = new AtomicLong(0);
    private final AtomicLong l1Misses = new AtomicLong(0);
    private final AtomicLong l2Hits = new AtomicLong(0);
    private final AtomicLong l2Misses = new AtomicLong(0);

    // Default TTL configurations (in milliseconds)
    private static final long DEFAULT_L1_TTL = 5 * 60 * 1000;    // 5 minutes
    private static final long DEFAULT_L2_TTL = 30 * 60 * 1000;   // 30 minutes
    private static final long MEMORY_ENTITY_TTL = 15 * 60 * 1000; // 15 minutes

    // Max cache sizes
    private static final int MAX_L1_CACHE_SIZE = 1000;
    private static final int MAX_L2_CACHE_SIZE = 100000;

    private final Map<String, Long> ttlConfigByType = new ConcurrentHashMap<>();

    /**
     * Puts a value in the cache hierarchy (L1 -> L2).
     */
    @Transactional
    public void put(String key, Object value) {
        put(key, value, DEFAULT_L1_TTL);
    }

    /**
     * Puts a value in the cache hierarchy with custom TTL.
     */
    @Transactional
    public void put(String key, Object value, long ttlMs) {
        log.debug("Caching value for key: {}", key);

        // Store in L1 cache
        if (l1Cache.size() < MAX_L1_CACHE_SIZE) {
            l1Cache.put(key, new CacheEntry<>(value, System.currentTimeMillis(), ttlMs));
        }

        // Store in L2 cache (Redis)
        try {
            redisTemplate.opsForValue().set(key, value, ttlMs, TimeUnit.MILLISECONDS);
            recordCacheOperation("l2_put", key, true);
        } catch (Exception e) {
            log.error("Error storing value in L2 cache for key: {}", key, e);
            recordCacheOperation("l2_put", key, false);
        }
    }

    /**
     * Puts a Memory entity in cache with optimized TTL.
     */
    @Transactional
    public void putMemory(Long memoryId, Memory memory) {
        String key = "memory:" + memoryId;
        long ttl = getTTLForMemoryStatus(memory.getStatus());
        put(key, memory, ttl);
        log.debug("Cached memory {} with TTL {} ms", memoryId, ttl);
    }

    /**
     * Gets a value from the cache hierarchy (L1 -> L2).
     */
    @Transactional(readOnly = true)
    public Optional<Object> get(String key) {
        // Check L1 cache first
        CacheEntry<Object> l1Entry = l1Cache.get(key);
        if (l1Entry != null) {
            if (!l1Entry.isExpired()) {
                l1Hits.incrementAndGet();
                recordCacheHit("l1", key);
                return Optional.ofNullable(l1Entry.getValue());
            } else {
                l1Cache.remove(key);
                l1Misses.incrementAndGet();
                recordCacheMiss("l1", key);
            }
        } else {
            l1Misses.incrementAndGet();
            recordCacheMiss("l1", key);
        }

        // Check L2 cache (Redis)
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                l2Hits.incrementAndGet();
                recordCacheHit("l2", key);

                // Refresh L1 cache
                if (l1Cache.size() < MAX_L1_CACHE_SIZE) {
                    l1Cache.put(key, new CacheEntry<>(value, System.currentTimeMillis(), DEFAULT_L1_TTL));
                }

                return Optional.of(value);
            } else {
                l2Misses.incrementAndGet();
                recordCacheMiss("l2", key);
            }
        } catch (Exception e) {
            log.error("Error retrieving value from L2 cache for key: {}", key, e);
            l2Misses.incrementAndGet();
        }

        return Optional.empty();
    }

    /**
     * Gets a Memory entity from cache.
     */
    @Transactional(readOnly = true)
    public Optional<Memory> getMemory(Long memoryId) {
        String key = "memory:" + memoryId;
        Optional<Object> cached = get(key);
        return cached.map(obj -> (Memory) obj);
    }

    /**
     * Invalidates a specific cache entry.
     */
    @Transactional
    public void invalidate(String key) {
        log.debug("Invalidating cache entry for key: {}", key);

        // Remove from L1 cache
        l1Cache.remove(key);

        // Remove from L2 cache (Redis)
        try {
            redisTemplate.delete(key);
            recordCacheOperation("invalidate", key, true);
        } catch (Exception e) {
            log.error("Error invalidating L2 cache entry for key: {}", key, e);
        }
    }

    /**
     * Invalidates all cache entries matching a pattern.
     */
    @Transactional
    public void invalidateByPattern(String pattern) {
        log.debug("Invalidating cache entries matching pattern: {}", pattern);

        // Invalidate from L1 cache
        String regex = pattern.startsWith("^") ? pattern : "^" + pattern.replace("*", ".*");
        l1Cache.keySet().removeIf(key -> key.matches(regex));

        // Invalidate from L2 cache (Redis)
        try {
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                recordCacheOperation("invalidate_pattern", pattern, true);
            }
        } catch (Exception e) {
            log.error("Error invalidating L2 cache entries for pattern: {}", pattern, e);
        }
    }

    /**
     * Invalidates all cache entries for a workspace.
     */
    @Transactional
    public void invalidateWorkspaceCache(Long workspaceId) {
        String pattern = "workspace:" + workspaceId + ":*";
        invalidateByPattern(pattern);
        log.info("Invalidated all cache entries for workspace: {}", workspaceId);
    }

    /**
     * Invalidates all cache entries for a memory and related entries.
     */
    @Transactional
    public void invalidateMemoryCache(Long memoryId) {
        String keyPattern = "memory:" + memoryId + ".*";
        invalidateByPattern(keyPattern);
        invalidate("memory:" + memoryId);
        log.info("Invalidated all cache entries for memory: {}", memoryId);
    }

    /**
     * Clears all L1 cache entries.
     */
    @Transactional
    public void clearL1Cache() {
        log.info("Clearing L1 cache (entries: {})", l1Cache.size());
        l1Cache.clear();
    }

    /**
     * Gets cache statistics.
     */
    public Map<String, Object> getCacheStatistics() {
        long l1Total = l1Hits.get() + l1Misses.get();
        long l2Total = l2Hits.get() + l2Misses.get();

        double l1HitRatio = l1Total > 0 ? (double) l1Hits.get() / l1Total : 0.0;
        double l2HitRatio = l2Total > 0 ? (double) l2Hits.get() / l2Total : 0.0;
        double overallHitRatio = (l1Hits.get() + l2Hits.get()) / (double) Math.max(l1Total + l2Total, 1);

        return Map.of(
                "l1_hit_count", l1Hits.get(),
                "l1_miss_count", l1Misses.get(),
                "l1_hit_ratio", l1HitRatio,
                "l1_cache_size", l1Cache.size(),
                "l2_hit_count", l2Hits.get(),
                "l2_miss_count", l2Misses.get(),
                "l2_hit_ratio", l2HitRatio,
                "overall_hit_ratio", overallHitRatio,
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * Gets detailed cache diagnostics.
     */
    public Map<String, Object> getCacheDiagnostics() {
        Map<String, Object> stats = getCacheStatistics();

        // Calculate sizes
        long l1SizeApprox = l1Cache.size() * 1024; // Approximate
        Map<String, Object> l2Info = new HashMap<>();
        try {
            Long dbSize = redisTemplate.execute((org.springframework.data.redis.core.RedisCallback<Long>) conn -> conn.serverCommands().dbSize());
            l2Info.put("key_count", dbSize != null ? dbSize : 0);
        } catch (Exception e) {
            l2Info.put("error", "Failed to get Redis stats");
        }

        return Map.of(
                "cache_statistics", stats,
                "l1_info", Map.of(
                        "approximate_size_bytes", l1SizeApprox,
                        "max_size", MAX_L1_CACHE_SIZE,
                        "utilization", (double) l1Cache.size() / MAX_L1_CACHE_SIZE
                ),
                "l2_info", l2Info,
                "ttl_configurations", new HashMap<>(ttlConfigByType)
        );
    }

    /**
     * Sets custom TTL for a specific entity type.
     */
    public void setTTLForType(String entityType, long ttlMs) {
        log.info("Setting TTL for entity type {}: {} ms", entityType, ttlMs);
        ttlConfigByType.put(entityType, ttlMs);
    }

    /**
     * Gets TTL for a specific entity type.
     */
    public long getTTLForType(String entityType) {
        return ttlConfigByType.getOrDefault(entityType, DEFAULT_L1_TTL);
    }

    /**
     * Warms up cache with commonly accessed entities.
     */
    @Transactional
    public void warmupCache(String cacheKey, Object value) {
        log.debug("Warming up cache with key: {}", cacheKey);
        put(cacheKey, value, DEFAULT_L2_TTL); // Use longer TTL for warmup
        recordCacheOperation("cache_warmup", cacheKey, true);
    }

    /**
     * Gets memory entities with high access patterns.
     */
    public Map<String, Object> getHighAccessPatterns() {
        Map<String, Long> accessPatterns = new HashMap<>();

        // This would track which keys are accessed most frequently
        // For now, returning a template structure
        return Map.of(
                "top_accessed_keys", accessPatterns,
                "recommendation", "Consider warming these up at startup",
                "timestamp", System.currentTimeMillis()
        );
    }

    // ==================== PRIVATE HELPER METHODS ====================

    private long getTTLForMemoryStatus(Memory.MemoryStatus status) {
        switch (status) {
            case ACTIVE:
                return MEMORY_ENTITY_TTL;
            case CONTESTED:
                return 5 * 60 * 1000; // 5 minutes for contested
            case REPAIR_PENDING:
                return 2 * 60 * 1000; // 2 minutes for repair pending
            case DELETION_PENDING:
                return 1 * 60 * 1000; // 1 minute for deletion pending
            default:
                return DEFAULT_L1_TTL;
        }
    }

    private void recordCacheHit(String cacheLevel, String key) {
        Counter.builder("cache.hits")
                .tag("level", cacheLevel)
                .tag("key_prefix", extractKeyPrefix(key))
                .register(meterRegistry)
                .increment();
    }

    private void recordCacheMiss(String cacheLevel, String key) {
        Counter.builder("cache.misses")
                .tag("level", cacheLevel)
                .tag("key_prefix", extractKeyPrefix(key))
                .register(meterRegistry)
                .increment();
    }

    private void recordCacheOperation(String operationType, String key, boolean success) {
        Counter.builder("cache.operations")
                .tag("operation", operationType)
                .tag("success", String.valueOf(success))
                .tag("key_prefix", extractKeyPrefix(key))
                .register(meterRegistry)
                .increment();
    }

    private String extractKeyPrefix(String key) {
        if (key == null || key.isEmpty()) return "unknown";
        int colonIndex = key.indexOf(':');
        return colonIndex > 0 ? key.substring(0, colonIndex) : key;
    }

    // ==================== INNER CLASSES ====================

    private static class CacheEntry<T> {
        private final T value;
        private final long createdAt;
        private final long ttlMs;

        public CacheEntry(T value, long createdAt, long ttlMs) {
            this.value = value;
            this.createdAt = createdAt;
            this.ttlMs = ttlMs;
        }

        public T getValue() {
            return value;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - createdAt > ttlMs;
        }
    }
}
