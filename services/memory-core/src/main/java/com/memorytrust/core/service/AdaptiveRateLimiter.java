package com.memorytrust.core.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class AdaptiveRateLimiter {

    private final RedisTemplate<String, String> redisTemplate;
    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final String USER_QUOTA_PREFIX = "user_quota:";
    private static final String ENDPOINT_QUOTA_PREFIX = "endpoint_quota:";
    private static final String THREAT_SCORE_PREFIX = "threat_score:";

    // Default limits
    private static final int DEFAULT_REQUESTS_PER_MINUTE = 60;
    private static final int PRIVILEGED_REQUESTS_PER_MINUTE = 300;
    private static final int ENDPOINT_REQUESTS_PER_MINUTE = 1000;

    @Data
    @AllArgsConstructor
    public static class RateLimitStatus {
        private boolean allowed;
        private int remainingTokens;
        private long resetTime;
        private String reason;
        private ResponseType responseType;
    }

    public enum ResponseType {
        ALLOW, WARN, THROTTLE, BLOCK
    }

    @Data
    @AllArgsConstructor
    public static class TokenBucket {
        private long tokens;
        private long capacity;
        private long refillRate;
        private long lastRefillTime;
        private int threatsDetected;
        private float threatScore;
    }

    public AdaptiveRateLimiter(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public RateLimitStatus checkUserRateLimit(String userId, int tokensNeeded) {
        return checkRateLimit(USER_QUOTA_PREFIX + userId, userId, DEFAULT_REQUESTS_PER_MINUTE, tokensNeeded);
    }

    public RateLimitStatus checkEndpointRateLimit(String endpoint, int tokensNeeded) {
        return checkRateLimit(ENDPOINT_QUOTA_PREFIX + endpoint, endpoint, ENDPOINT_REQUESTS_PER_MINUTE, tokensNeeded);
    }

    public RateLimitStatus checkPrivilegedUserRateLimit(String userId, int tokensNeeded) {
        return checkRateLimit(USER_QUOTA_PREFIX + "privileged:" + userId, userId, PRIVILEGED_REQUESTS_PER_MINUTE, tokensNeeded);
    }

    private RateLimitStatus checkRateLimit(String key, String identifier, int requestsPerMinute, int tokensNeeded) {
        try {
            float threatScore = getThreatScore(identifier);
            ResponseType responseType = determineResponseType(threatScore);
            if (responseType == ResponseType.BLOCK) {
                return new RateLimitStatus(false, 0, System.currentTimeMillis() + 60000,
                    "Request blocked due to critical threat score", ResponseType.BLOCK);
            }

            String bucketData = redisTemplate.opsForValue().get(key);
            TokenBucket bucket = bucketData != null ? deserializeBucket(bucketData) : createBucket(requestsPerMinute);

            // Refill tokens based on time passed
            bucket = refillTokens(bucket, requestsPerMinute);

            if (bucket.getTokens() >= tokensNeeded) {
                bucket.setTokens(bucket.getTokens() - tokensNeeded);
                bucket.setThreatsDetected(Math.max(0, bucket.getThreatsDetected() - 1)); // Decay threats

                saveBucket(key, bucket);

                if (responseType == ResponseType.WARN) {
                    log.warn("Rate limit warning for {}: threat score = {}", identifier, threatScore);
                    return new RateLimitStatus(true, (int) bucket.getTokens(), getResetTime(key),
                        "Request allowed but threat detected", ResponseType.WARN);
                }

                return new RateLimitStatus(true, (int) bucket.getTokens(), getResetTime(key),
                    "Request allowed", ResponseType.ALLOW);
            } else {
                bucket.setThreatsDetected(bucket.getThreatsDetected() + 1);
                incrementThreatScore(identifier, 0.1f);

                long resetTime = getResetTime(key);
                String reason = switch (responseType) {
                    case THROTTLE -> "Rate limit exceeded - throttling enabled";
                    case BLOCK -> "Rate limit exceeded - request blocked";
                    default -> "Rate limit exceeded";
                };

                return new RateLimitStatus(false, 0, resetTime, reason, responseType);
            }
        } catch (Exception e) {
            log.error("Error checking rate limit for {}", identifier, e);
            // Fail open - allow request on error
            return new RateLimitStatus(true, 0, System.currentTimeMillis() + 60000,
                "Rate limit check failed - allowing request", ResponseType.ALLOW);
        }
    }

    private TokenBucket refillTokens(TokenBucket bucket, int requestsPerMinute) {
        long now = System.currentTimeMillis();
        long timePassed = now - bucket.lastRefillTime;
        long tokensToAdd = (timePassed * requestsPerMinute) / (60 * 1000);

        bucket.setTokens(Math.min(bucket.capacity, bucket.tokens + tokensToAdd));
        bucket.setLastRefillTime(now);

        return bucket;
    }

    private TokenBucket createBucket(int requestsPerMinute) {
        return new TokenBucket(
            requestsPerMinute,
            requestsPerMinute,
            requestsPerMinute,
            System.currentTimeMillis(),
            0,
            0.0f
        );
    }

    private ResponseType determineResponseType(float threatScore) {
        if (threatScore >= 0.9f) {
            return ResponseType.BLOCK;
        } else if (threatScore >= 0.7f) {
            return ResponseType.THROTTLE;
        } else if (threatScore >= 0.5f) {
            return ResponseType.WARN;
        }
        return ResponseType.ALLOW;
    }

    private float getThreatScore(String identifier) {
        try {
            String scoreStr = redisTemplate.opsForValue().get(THREAT_SCORE_PREFIX + identifier);
            return scoreStr != null ? Float.parseFloat(scoreStr) : 0.0f;
        } catch (Exception e) {
            return 0.0f;
        }
    }

    private void incrementThreatScore(String identifier, float increment) {
        try {
            float currentScore = getThreatScore(identifier);
            float newScore = Math.min(1.0f, currentScore + increment);
            redisTemplate.opsForValue().set(THREAT_SCORE_PREFIX + identifier, String.valueOf(newScore),
                1, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Failed to increment threat score for {}", identifier, e);
        }
    }

    private void saveBucket(String key, TokenBucket bucket) {
        try {
            String bucketData = serializeBucket(bucket);
            redisTemplate.opsForValue().set(key, bucketData, 1, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Failed to save token bucket for {}", key, e);
        }
    }

    private long getResetTime(String key) {
        try {
            Long ttl = redisTemplate.getExpire(key, TimeUnit.MILLISECONDS);
            return ttl != null && ttl > 0 ? System.currentTimeMillis() + ttl : System.currentTimeMillis() + 60000;
        } catch (Exception e) {
            return System.currentTimeMillis() + 60000;
        }
    }

    private String serializeBucket(TokenBucket bucket) {
        return String.format("%d|%d|%d|%d|%d|%.2f",
            bucket.tokens, bucket.capacity, bucket.refillRate, bucket.lastRefillTime,
            bucket.threatsDetected, bucket.threatScore);
    }

    private TokenBucket deserializeBucket(String data) {
        try {
            String[] parts = data.split("\\|");
            return new TokenBucket(
                Long.parseLong(parts[0]),
                Long.parseLong(parts[1]),
                Long.parseLong(parts[2]),
                Long.parseLong(parts[3]),
                Integer.parseInt(parts[4]),
                Float.parseFloat(parts[5])
            );
        } catch (Exception e) {
            log.warn("Failed to deserialize token bucket", e);
            return new TokenBucket(60, 60, 60, System.currentTimeMillis(), 0, 0.0f);
        }
    }

    public void allowlistUser(String userId) {
        redisTemplate.opsForValue().set(USER_QUOTA_PREFIX + "allowlist:" + userId, "true", 24, TimeUnit.HOURS);
    }

    public boolean isUserAllowlisted(String userId) {
        String allowlisted = redisTemplate.opsForValue().get(USER_QUOTA_PREFIX + "allowlist:" + userId);
        return allowlisted != null && allowlisted.equals("true");
    }

    public void resetUserThreatScore(String userId) {
        redisTemplate.delete(THREAT_SCORE_PREFIX + userId);
    }

    public void setCustomRateLimit(String userId, int requestsPerMinute) {
        // Set as metadata for retrieval in rate limit checks
        redisTemplate.opsForValue().set(USER_QUOTA_PREFIX + "custom:" + userId, String.valueOf(requestsPerMinute),
            24, TimeUnit.HOURS);
    }
}
