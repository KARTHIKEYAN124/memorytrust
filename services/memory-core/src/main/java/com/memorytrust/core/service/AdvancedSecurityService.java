package com.memorytrust.core.service;

import com.memorytrust.core.entity.MemoryAuditLog;
import com.memorytrust.core.repository.MemoryAuditLogRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class AdvancedSecurityService {

    private final MemoryAuditLogRepository auditLogRepository;
    private final ThreatAnalyzer threatAnalyzer;
    private final AdaptiveRateLimiter rateLimiter;

    @Data
    @AllArgsConstructor
    public static class SecurityAlert {
        private String alertId;
        private String severity;
        private String threatType;
        private String description;
        private List<String> affectedResources;
        private LocalDateTime detectedAt;
        private String recommendedAction;
    }

    @Data
    @AllArgsConstructor
    public static class ThreatProfile {
        private String userId;
        private float overallThreatScore;
        private List<String> detectedThreats;
        private String recommendedResponse;
        private LocalDateTime lastUpdated;
    }

    public AdvancedSecurityService(MemoryAuditLogRepository auditLogRepository,
                                  ThreatAnalyzer threatAnalyzer,
                                  AdaptiveRateLimiter rateLimiter) {
        this.auditLogRepository = auditLogRepository;
        this.threatAnalyzer = threatAnalyzer;
        this.rateLimiter = rateLimiter;
    }

    public SecurityAlert detectSophisticatedAttacks(String userId, String workspaceId) {
        log.debug("Analyzing sophisticated attacks for user: {}", userId);

        // Gather recent access patterns
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        LocalDateTime oneDayAgo = LocalDateTime.now().minusDays(1);

        List<MemoryAuditLog> recentLogs = auditLogRepository.findByUserAndDateRange(userId, oneHourAgo, LocalDateTime.now());
        List<MemoryAuditLog> historicalLogs = auditLogRepository.findByUserAndDateRange(userId, oneDayAgo, oneHourAgo);

        // Convert to access patterns
        List<ThreatAnalyzer.AccessPattern> recentPatterns = convertToAccessPatterns(recentLogs);
        List<ThreatAnalyzer.AccessPattern> historicalPatterns = convertToAccessPatterns(historicalLogs);

        // Run threat analysis
        ThreatAnalyzer.ThreatScore threatScore = threatAnalyzer.analyzeThreatLikelihood(
            recentPatterns, historicalPatterns, userId
        );

        // Create security alert if necessary
        if (threatScore.getScore() >= 0.5f) {
            List<String> affectedResources = recentLogs.stream()
                .map(MemoryAuditLog::getMemoryId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

            SecurityAlert alert = new SecurityAlert(
                UUID.randomUUID().toString(),
                threatScore.getThreatLevel(),
                "SOPHISTICATED_ATTACK_PATTERN",
                String.join("; ", threatScore.getIndicators()),
                affectedResources,
                LocalDateTime.now(),
                getRecommendedAction(threatScore.getThreatLevel())
            );

            log.warn("Security alert generated: {} for user {}", alert.getAlertId(), userId);
            return alert;
        }

        return null;
    }

    public void detectBehavioralAnomalies(String userId, String workspaceId) {
        log.debug("Analyzing behavioral anomalies for user: {}", userId);

        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now();

        List<MemoryAuditLog> auditLogs = auditLogRepository.findByUserAndDateRange(userId, startDate, endDate);

        if (auditLogs.size() < 10) {
            log.debug("Insufficient audit logs for anomaly detection: {}", auditLogs.size());
            return;
        }

        // Analyze access patterns
        Map<String, Long> actionFrequency = auditLogs.stream()
            .collect(Collectors.groupingBy(MemoryAuditLog::getAction, Collectors.counting()));

        log.debug("Action frequency for user {}: {}", userId, actionFrequency);

        // Check for deviation from baseline
        // If DELETE actions spike, flag anomaly
        long deleteCount = actionFrequency.getOrDefault("DELETE", 0L);
        long totalActions = auditLogs.size();

        if (deleteCount > totalActions * 0.3) {
            log.warn("Behavioral anomaly detected for user {}: {} delete operations ({}% of total)",
                userId, deleteCount, (deleteCount * 100) / totalActions);
        }
    }

    public void detectPrivilegeEscalationAttempts(String userId, String workspaceId) {
        log.debug("Checking for privilege escalation attempts by user: {}", userId);

        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        List<MemoryAuditLog> recentLogs = auditLogRepository.findByUserAndDateRange(userId, oneHourAgo, LocalDateTime.now());

        // Check for rapid permission access attempts
        List<MemoryAuditLog> accessControlLogs = recentLogs.stream()
            .filter(log -> log.getResourceType().equals("ACCESS_CONTROL"))
            .collect(Collectors.toList());

        if (accessControlLogs.size() > 10) {
            log.warn("Potential privilege escalation attempt detected for user {}: {} access control operations in 1 hour",
                userId, accessControlLogs.size());

            // Alert and throttle
            rateLimiter.checkUserRateLimit(userId, 1);
        }

        // Check for cross-workspace access patterns
        Set<String> workspacesAccessed = recentLogs.stream()
            .map(MemoryAuditLog::getWorkspaceId)
            .collect(Collectors.toSet());

        if (workspacesAccessed.size() > 3) {
            log.warn("Unusual multi-workspace access pattern detected for user {}: {} workspaces in 1 hour",
                userId, workspacesAccessed.size());
        }
    }

    public void detectCrossTenantBoundaryViolations(String userId, String intendedWorkspaceId) {
        log.debug("Checking cross-tenant boundary for user: {} accessing workspace: {}", userId, intendedWorkspaceId);

        LocalDateTime fifteenMinutesAgo = LocalDateTime.now().minusMinutes(15);
        List<MemoryAuditLog> recentLogs = auditLogRepository.findByUserAndDateRange(userId, fifteenMinutesAgo, LocalDateTime.now());

        Set<String> accessedWorkspaces = recentLogs.stream()
            .map(MemoryAuditLog::getWorkspaceId)
            .collect(Collectors.toSet());

        if (accessedWorkspaces.size() > 1 && !accessedWorkspaces.contains(intendedWorkspaceId)) {
            log.warn("Cross-tenant boundary violation detected for user {}: attempted access to unassigned workspace {}",
                userId, intendedWorkspaceId);

            // Block further access
            rateLimiter.checkUserRateLimit(userId, Integer.MAX_VALUE);
        }
    }

    public AdaptiveRateLimiter.RateLimitStatus applyAdaptiveRateLimiting(String userId, String endpoint) {
        log.debug("Applying adaptive rate limiting for user: {} on endpoint: {}", userId, endpoint);

        // Check threat score to determine rate limit
        AdaptiveRateLimiter.RateLimitStatus status = rateLimiter.checkUserRateLimit(userId, 1);

        if (status.getResponseType() == AdaptiveRateLimiter.ResponseType.BLOCK) {
            log.warn("User {} blocked due to rate limit: {}", userId, status.getReason());
        } else if (status.getResponseType() == AdaptiveRateLimiter.ResponseType.THROTTLE) {
            log.warn("User {} throttled due to threat detection: {}", userId, status.getReason());
        }

        return status;
    }

    public GraduatedResponseAction determineGraduatedResponse(String userId, String threatType) {
        log.info("Determining graduated response for user: {} threat: {}", userId, threatType);

        AdaptiveRateLimiter.RateLimitStatus status = rateLimiter.checkUserRateLimit(userId, 1);
        float threatScore = getThreatScore(userId);

        GraduatedResponseAction action;

        if (status.getResponseType() == AdaptiveRateLimiter.ResponseType.BLOCK) {
            action = new GraduatedResponseAction("BLOCK", "User access blocked by the rate limiter", userId);
            log.error("User {} blocked by the rate limiter", userId);
        } else if (threatScore < 0.3f) {
            action = new GraduatedResponseAction("WARN", "User warned of suspicious activity", userId);
            log.warn("Warning issued to user: {}", userId);
        } else if (threatScore < 0.7f) {
            action = new GraduatedResponseAction("THROTTLE", "Rate limiting applied", userId);
            log.warn("Throttle applied to user: {}", userId);
        } else {
            action = new GraduatedResponseAction("BLOCK", "User access blocked", userId);
            log.error("User {} blocked due to severe threat score: {}", userId, threatScore);
        }

        return action;
    }

    public ThreatProfile generateThreatProfile(String userId, String workspaceId) {
        log.debug("Generating threat profile for user: {}", userId);

        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> auditLogs = auditLogRepository.findByUserAndDateRange(userId, sevenDaysAgo, now);

        // Analyze threat indicators
        List<String> detectedThreats = new ArrayList<>();

        // Check for repeated failures
        long failureCount = auditLogs.stream()
            .filter(log -> "FAILURE".equals(log.getStatus()))
            .count();
        if (failureCount > auditLogs.size() * 0.3) {
            detectedThreats.add("REPEATED_FAILURES");
        }

        // Check for unusual access timing
        long offHourCount = auditLogs.stream()
            .filter(log -> {
                int hour = log.getCreatedAt().getHour();
                return hour >= 22 || hour < 6;
            })
            .count();
        if (offHourCount >= auditLogs.size() * 0.5) {
            detectedThreats.add("OFF_HOURS_ACCESS");
        }

        // Check for destructive-operation spikes and high modification rate
        long deleteCount = auditLogs.stream()
            .filter(log -> "DELETE".equals(log.getAction()))
            .count();
        if (deleteCount > auditLogs.size() * 0.3) {
            detectedThreats.add("DELETE_OPERATION_SPIKE");
        }

        long modifyCount = auditLogs.stream()
            .filter(log -> "UPDATE".equals(log.getAction()) || "DELETE".equals(log.getAction()))
            .count();
        if (modifyCount >= auditLogs.size() * 0.7f) {
            detectedThreats.add("HIGH_MODIFICATION_RATE");
        }

        float threatScore = calculateOverallThreatScore(detectedThreats.size(), failureCount, auditLogs.size());
        String recommendedResponse = recommendResponse(threatScore);

        return new ThreatProfile(
            userId,
            threatScore,
            detectedThreats,
            recommendedResponse,
            LocalDateTime.now()
        );
    }

    private float calculateOverallThreatScore(int threatCount, long failureCount, int totalActions) {
        // Each independent behavioral indicator adds material risk. Multiple
        // corroborating indicators should cross the alert threshold even when
        // no failures accompany them.
        float baseScore = Math.min(1.0f, threatCount * 0.25f);
        float failureScore = Math.min(1.0f, (float) failureCount / (totalActions + 1));
        return Math.min(1.0f, baseScore + failureScore);
    }

    private float getThreatScore(String userId) {
        // In production, would retrieve from threat model
        return 0.3f;
    }

    private String getRecommendedAction(String threatLevel) {
        return switch (threatLevel) {
            case "CRITICAL" -> "BLOCK_AND_INVESTIGATE";
            case "HIGH" -> "THROTTLE_AND_MONITOR";
            case "MEDIUM" -> "MONITOR_CLOSELY";
            case "LOW" -> "STANDARD_MONITORING";
            default -> "ALLOW_WITH_LOGGING";
        };
    }

    private String recommendResponse(float threatScore) {
        if (threatScore >= 0.9f) {
            return "IMMEDIATE_BLOCK";
        } else if (threatScore >= 0.7f) {
            return "AGGRESSIVE_THROTTLE";
        } else if (threatScore >= 0.5f) {
            return "MODERATE_THROTTLE";
        } else if (threatScore >= 0.3f) {
            return "ENHANCED_MONITORING";
        }
        return "STANDARD_MONITORING";
    }

    private List<ThreatAnalyzer.AccessPattern> convertToAccessPatterns(List<MemoryAuditLog> logs) {
        return logs.stream()
            .map(log -> new ThreatAnalyzer.AccessPattern(
                log.getUserId(),
                log.getCreatedAt(),
                log.getMemoryId(),
                log.getAction(),
                "SUCCESS".equals(log.getStatus())
            ))
            .collect(Collectors.toList());
    }

    @Data
    @AllArgsConstructor
    public static class GraduatedResponseAction {
        private String responseType;
        private String description;
        private String targetUser;
    }
}
