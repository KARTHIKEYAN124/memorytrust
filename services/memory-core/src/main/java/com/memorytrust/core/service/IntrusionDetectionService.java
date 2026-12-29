package com.memorytrust.core.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Intrusion Detection System for MemoryTrust
 * Detects anomalies, recognizes attack patterns, and triggers automated responses
 */
@Slf4j
@Service
public class IntrusionDetectionService {

    private final Map<String, UserActivity> userActivityMap = new ConcurrentHashMap<>();
    private final Map<String, AnomalyAlert> anomalyAlerts = new ConcurrentHashMap<>();
    private final Map<String, AttackPattern> detectedPatterns = new ConcurrentHashMap<>();
    private final List<AutomatedResponse> responseHistory = Collections.synchronizedList(new LinkedList<>());

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserActivity {
        private String userId;
        private List<ActivityEvent> events;
        private LocalDateTime lastActivityTime;
        private String lastIpAddress;
        private double anomalyScore;
        private boolean flagged;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActivityEvent {
        private String eventId;
        private LocalDateTime timestamp;
        private String eventType;
        private String ipAddress;
        private String userAgent;
        private String resource;
        private String action;
        private String result;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AnomalyAlert {
        private String alertId;
        private String userId;
        private String anomalyType;
        private double anomalyScore;
        private LocalDateTime detectedAt;
        private String description;
        private List<String> indicators;
        private String severity;
        private boolean acknowledged;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AttackPattern {
        private String patternId;
        private String patternName;
        private String description;
        private List<String> signatures;
        private int occurrenceCount;
        private LocalDateTime firstDetected;
        private LocalDateTime lastDetected;
        private String severity;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AutomatedResponse {
        private String responseId;
        private LocalDateTime triggeredAt;
        private String triggerType;
        private String action;
        private String targetUser;
        private String status;
        private String details;
    }

    private static final double ANOMALY_THRESHOLD = 0.7;
    private static final int FAILED_LOGIN_THRESHOLD = 5;
    private static final int RAPID_ACCESS_THRESHOLD = 10;

    /**
     * Record user activity for anomaly detection
     */
    public void recordActivity(String userId, String eventType, String ipAddress, String userAgent,
                               String resource, String action, String result) {
        try {
            UserActivity activity = userActivityMap.computeIfAbsent(userId, k -> new UserActivity(
                userId,
                Collections.synchronizedList(new LinkedList<>()),
                LocalDateTime.now(),
                ipAddress,
                0.0,
                false
            ));

            ActivityEvent event = new ActivityEvent(
                UUID.randomUUID().toString(),
                LocalDateTime.now(),
                eventType,
                ipAddress,
                userAgent,
                resource,
                action,
                result
            );

            activity.getEvents().add(event);
            if (activity.getEvents().size() > 1000) {
                activity.getEvents().remove(0); // Keep last 1000 events
            }

            activity.setLastActivityTime(LocalDateTime.now());
            activity.setLastIpAddress(ipAddress);

            // Analyze for anomalies
            double score = calculateAnomalyScore(activity);
            activity.setAnomalyScore(score);

            if (score > ANOMALY_THRESHOLD) {
                createAnomalyAlert(activity, score);
            }

            log.debug("Activity recorded for user {} from {}", userId, ipAddress);
        } catch (Exception e) {
            log.error("Failed to record activity", e);
        }
    }

    /**
     * Detect brute force attacks
     */
    public AnomalyAlert detectBruteForceAttack(String userId) {
        try {
            UserActivity activity = userActivityMap.get(userId);
            if (activity == null) return null;

            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
            long failedLogins = activity.getEvents().stream()
                .filter(e -> e.getTimestamp().isAfter(oneHourAgo))
                .filter(e -> "LOGIN".equals(e.getEventType()) && "FAILED".equals(e.getResult()))
                .count();

            if (failedLogins >= FAILED_LOGIN_THRESHOLD) {
                String alertId = UUID.randomUUID().toString();
                AnomalyAlert alert = new AnomalyAlert(
                    alertId,
                    userId,
                    "BRUTE_FORCE_ATTACK",
                    failedLogins / 5.0,
                    LocalDateTime.now(),
                    "Brute force attack detected: " + failedLogins + " failed logins in 1 hour",
                    Arrays.asList("Multiple failed login attempts", "Same user ID", "Within 1 hour window"),
                    "CRITICAL",
                    false
                );

                anomalyAlerts.put(alertId, alert);

                // Trigger automated response
                triggerAutomatedResponse("BRUTE_FORCE", userId, "BLOCK_USER_TEMPORARILY");

                log.error("Brute force attack detected for user: {}", userId);
                return alert;
            }
        } catch (Exception e) {
            log.error("Brute force detection failed", e);
        }

        return null;
    }

    /**
     * Detect rapid resource access patterns
     */
    public AnomalyAlert detectRapidAccess(String userId, String resource) {
        try {
            UserActivity activity = userActivityMap.get(userId);
            if (activity == null) return null;

            LocalDateTime fiveMinutesAgo = LocalDateTime.now().minusMinutes(5);
            long rapidAccesses = activity.getEvents().stream()
                .filter(e -> e.getTimestamp().isAfter(fiveMinutesAgo))
                .filter(e -> resource.equals(e.getResource()))
                .count();

            if (rapidAccesses > RAPID_ACCESS_THRESHOLD) {
                String alertId = UUID.randomUUID().toString();
                AnomalyAlert alert = new AnomalyAlert(
                    alertId,
                    userId,
                    "RAPID_ACCESS_PATTERN",
                    0.85,
                    LocalDateTime.now(),
                    "Rapid resource access: " + rapidAccesses + " accesses to " + resource + " in 5 minutes",
                    Arrays.asList("High frequency access", "Same resource", "Short time window"),
                    "HIGH",
                    false
                );

                anomalyAlerts.put(alertId, alert);
                triggerAutomatedResponse("RAPID_ACCESS", userId, "RATE_LIMIT_USER");

                log.warn("Rapid access pattern detected for user: {} on resource: {}", userId, resource);
                return alert;
            }
        } catch (Exception e) {
            log.error("Rapid access detection failed", e);
        }

        return null;
    }

    /**
     * Detect unusual geolocation patterns
     */
    public AnomalyAlert detectUnusualGeolocation(String userId, String newIpAddress, String previousIpAddress) {
        try {
            if (!newIpAddress.equals(previousIpAddress)) {
                // Simulate IP geolocation check
                if (isIpAddressAnomaly(newIpAddress, previousIpAddress)) {
                    String alertId = UUID.randomUUID().toString();
                    AnomalyAlert alert = new AnomalyAlert(
                        alertId,
                        userId,
                        "UNUSUAL_GEOLOCATION",
                        0.75,
                        LocalDateTime.now(),
                        "Unusual geolocation detected: User accessing from " + newIpAddress,
                        Arrays.asList("New IP address", "Different geolocation", "Unusual access pattern"),
                        "MEDIUM",
                        false
                    );

                    anomalyAlerts.put(alertId, alert);
                    log.warn("Unusual geolocation for user: {} - IP: {}", userId, newIpAddress);
                    return alert;
                }
            }
        } catch (Exception e) {
            log.error("Geolocation detection failed", e);
        }

        return null;
    }

    /**
     * Recognize SQL injection attack patterns
     */
    public AttackPattern detectSQLInjectionAttempt(String userId, String input) {
        try {
            if (containsSQLInjectionSignature(input)) {
                String patternId = UUID.randomUUID().toString();
                AttackPattern pattern = new AttackPattern(
                    patternId,
                    "SQL_INJECTION",
                    "SQL Injection attack attempt detected",
                    Arrays.asList("OR 1=1", "UNION SELECT", "DROP TABLE", "EXEC sp_"),
                    1,
                    LocalDateTime.now(),
                    LocalDateTime.now(),
                    "CRITICAL"
                );

                detectedPatterns.put(patternId, pattern);
                triggerAutomatedResponse("SQL_INJECTION", userId, "BLOCK_REQUEST_AND_ALERT");

                log.error("SQL Injection attempt detected from user: {}", userId);
                return pattern;
            }
        } catch (Exception e) {
            log.error("SQL injection detection failed", e);
        }

        return null;
    }

    /**
     * Recognize XSS attack patterns
     */
    public AttackPattern detectXSSAttempt(String userId, String input) {
        try {
            if (containsXSSSignature(input)) {
                String patternId = UUID.randomUUID().toString();
                AttackPattern pattern = new AttackPattern(
                    patternId,
                    "CROSS_SITE_SCRIPTING",
                    "XSS attack attempt detected",
                    Arrays.asList("<script>", "onerror=", "onload=", "javascript:"),
                    1,
                    LocalDateTime.now(),
                    LocalDateTime.now(),
                    "HIGH"
                );

                detectedPatterns.put(patternId, pattern);
                triggerAutomatedResponse("XSS", userId, "SANITIZE_INPUT_AND_LOG");

                log.error("XSS attempt detected from user: {}", userId);
                return pattern;
            }
        } catch (Exception e) {
            log.error("XSS detection failed", e);
        }

        return null;
    }

    /**
     * Get real-time threat intelligence
     */
    public Map<String, Object> getThreatIntelligence() {
        Map<String, Object> intelligence = new HashMap<>();

        intelligence.put("totalAnomalies", anomalyAlerts.size());
        intelligence.put("totalPatterns", detectedPatterns.size());
        intelligence.put("totalResponses", responseHistory.size());

        Map<String, Long> alertsByType = anomalyAlerts.values().stream()
            .collect(Collectors.groupingBy(AnomalyAlert::getAnomalyType, Collectors.counting()));
        intelligence.put("alertsByType", alertsByType);

        Map<String, Long> patternsByName = detectedPatterns.values().stream()
            .collect(Collectors.groupingBy(AttackPattern::getPatternName, Collectors.counting()));
        intelligence.put("patternsByName", patternsByName);

        Map<String, Long> responsesByAction = responseHistory.stream()
            .collect(Collectors.groupingBy(AutomatedResponse::getAction, Collectors.counting()));
        intelligence.put("responsesByAction", responsesByAction);

        List<AnomalyAlert> unacknowledged = anomalyAlerts.values().stream()
            .filter(a -> !a.isAcknowledged())
            .sorted(Comparator.comparing(AnomalyAlert::getDetectedAt).reversed())
            .limit(10)
            .collect(Collectors.toList());
        intelligence.put("recentUnacknowledgedAlerts", unacknowledged);

        return intelligence;
    }

    /**
     * Calculate anomaly score for user activity
     */
    private double calculateAnomalyScore(UserActivity activity) {
        double score = 0.0;

        if (activity.getEvents().isEmpty()) return 0.0;

        // Check for failed attempts
        long recentFailures = activity.getEvents().stream()
            .filter(e -> e.getTimestamp().isAfter(LocalDateTime.now().minusHours(1)))
            .filter(e -> "FAILED".equals(e.getResult()))
            .count();

        score += (recentFailures / 10.0) * 0.3;

        // Check for unusual access patterns
        long recentAccesses = activity.getEvents().stream()
            .filter(e -> e.getTimestamp().isAfter(LocalDateTime.now().minusMinutes(5)))
            .count();

        if (recentAccesses > 20) {
            score += 0.3;
        }

        // Check for different IP addresses
        Set<String> uniqueIps = activity.getEvents().stream()
            .map(ActivityEvent::getIpAddress)
            .collect(Collectors.toSet());

        if (uniqueIps.size() > 5) {
            score += 0.2;
        }

        return Math.min(1.0, score);
    }

    /**
     * Create anomaly alert
     */
    private void createAnomalyAlert(UserActivity activity, double score) {
        String alertId = UUID.randomUUID().toString();
        AnomalyAlert alert = new AnomalyAlert(
            alertId,
            activity.getUserId(),
            "BEHAVIORAL_ANOMALY",
            score,
            LocalDateTime.now(),
            "Behavioral anomaly detected for user " + activity.getUserId(),
            Arrays.asList("High activity rate", "Multiple failed attempts", "Unusual pattern"),
            score > 0.9 ? "CRITICAL" : "HIGH",
            false
        );

        anomalyAlerts.put(alertId, alert);
        activity.setFlagged(true);
    }

    /**
     * Trigger automated response
     */
    private void triggerAutomatedResponse(String triggerType, String userId, String action) {
        try {
            String responseId = UUID.randomUUID().toString();
            AutomatedResponse response = new AutomatedResponse(
                responseId,
                LocalDateTime.now(),
                triggerType,
                action,
                userId,
                "EXECUTED",
                "Automated response triggered for " + triggerType
            );

            responseHistory.add(response);
            log.info("Automated response triggered [{}]: {} for user {}", responseId, action, userId);

            // Execute the action
            executeResponse(action, userId);
        } catch (Exception e) {
            log.error("Failed to trigger automated response", e);
        }
    }

    /**
     * Execute automated response action
     */
    private void executeResponse(String action, String userId) {
        switch (action) {
            case "BLOCK_USER_TEMPORARILY":
                log.warn("Blocking user temporarily: {}", userId);
                // Implementation would actually block the user
                break;
            case "RATE_LIMIT_USER":
                log.warn("Applying rate limit to user: {}", userId);
                break;
            case "BLOCK_REQUEST_AND_ALERT":
                log.error("Blocking request and alerting security team for user: {}", userId);
                break;
            case "SANITIZE_INPUT_AND_LOG":
                log.warn("Sanitizing input for user: {}", userId);
                break;
            default:
                log.info("Executing response action: {}", action);
        }
    }

    /**
     * Check if input contains SQL injection signature
     */
    private boolean containsSQLInjectionSignature(String input) {
        String[] signatures = {"' OR '1'='1", "UNION SELECT", "DROP TABLE", "EXEC sp_", "xp_cmdshell"};
        for (String sig : signatures) {
            if (input.toUpperCase().contains(sig)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check if input contains XSS signature
     */
    private boolean containsXSSSignature(String input) {
        String[] signatures = {"<script>", "onerror=", "onload=", "javascript:", "<iframe"};
        for (String sig : signatures) {
            if (input.toLowerCase().contains(sig)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check if IP address is anomaly
     */
    private boolean isIpAddressAnomaly(String newIp, String previousIp) {
        // Simulate geolocation lookup - in production, would use actual GeoIP service
        return !newIp.substring(0, newIp.lastIndexOf('.')).equals(previousIp.substring(0, previousIp.lastIndexOf('.')));
    }
}
