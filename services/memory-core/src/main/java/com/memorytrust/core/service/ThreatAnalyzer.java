package com.memorytrust.core.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ThreatAnalyzer {

    @Data
    @AllArgsConstructor
    public static class AccessPattern {
        private String userId;
        private LocalDateTime timestamp;
        private String resourceId;
        private String action;
        private boolean successful;
    }

    @Data
    @AllArgsConstructor
    public static class ThreatScore {
        private float score;
        private String threatLevel;
        private List<String> indicators;
        private String reasoning;
    }

    @Data
    @AllArgsConstructor
    public static class AnomalyDetection {
        private boolean isAnomaly;
        private float anomalyScore;
        private String anomalyType;
        private String description;
    }

    private static final float THRESHOLD_BASELINE_DEVIATION = 0.6f;
    private static final float THRESHOLD_REPEATED_FAILURES = 0.7f;
    private static final float THRESHOLD_OFF_HOURS = 0.5f;
    private static final float THRESHOLD_RESOURCE_DEVIATION = 0.65f;

    public ThreatScore analyzeThreatLikelihood(List<AccessPattern> recentPatterns,
                                                 List<AccessPattern> historicalPatterns,
                                                 String userId) {
        List<String> indicators = new ArrayList<>();
        float totalScore = 0.0f;
        int scoreCount = 0;

        // Check for unusual access frequency
        AnomalyDetection frequencyAnomaly = detectFrequencyAnomaly(recentPatterns, historicalPatterns);
        if (frequencyAnomaly.isAnomaly()) {
            indicators.add("Unusual access frequency: " + frequencyAnomaly.getDescription());
            totalScore += frequencyAnomaly.getAnomalyScore();
            scoreCount++;
        }

        // Check for unusual query patterns
        AnomalyDetection queryAnomaly = detectQueryAnomaly(recentPatterns, historicalPatterns);
        if (queryAnomaly.isAnomaly()) {
            indicators.add("Unusual query pattern: " + queryAnomaly.getDescription());
            totalScore += queryAnomaly.getAnomalyScore();
            scoreCount++;
        }

        // Check for unusual modification patterns
        AnomalyDetection modificationAnomaly = detectModificationAnomaly(recentPatterns);
        if (modificationAnomaly.isAnomaly()) {
            indicators.add("Unusual modification pattern: " + modificationAnomaly.getDescription());
            totalScore += modificationAnomaly.getAnomalyScore();
            scoreCount++;
        }

        // Check for suspicious access timing
        AnomalyDetection timingAnomaly = detectTimingAnomaly(recentPatterns, historicalPatterns);
        if (timingAnomaly.isAnomaly()) {
            indicators.add("Off-hours access detected: " + timingAnomaly.getDescription());
            totalScore += timingAnomaly.getAnomalyScore();
            scoreCount++;
        }

        // Check for resource deviation
        AnomalyDetection resourceAnomaly = detectResourceAnomaly(recentPatterns, historicalPatterns);
        if (resourceAnomaly.isAnomaly()) {
            indicators.add("Unusual resource access: " + resourceAnomaly.getDescription());
            totalScore += resourceAnomaly.getAnomalyScore();
            scoreCount++;
        }

        // Check for repeated failures (potential brute force)
        AnomalyDetection failureAnomaly = detectRepeatedFailures(recentPatterns);
        if (failureAnomaly.isAnomaly()) {
            indicators.add("Repeated failures detected: " + failureAnomaly.getDescription());
            totalScore += failureAnomaly.getAnomalyScore();
            scoreCount++;
        }

        float finalScore = scoreCount > 0 ? totalScore / scoreCount : 0.0f;
        String threatLevel = determineThreatLevel(finalScore);

        String reasoning = buildReasoningStatement(indicators, finalScore, userId);

        log.info("Threat analysis for user {}: score={}, level={}, indicators={}", userId, finalScore, threatLevel, indicators);

        return new ThreatScore(finalScore, threatLevel, indicators, reasoning);
    }

    private AnomalyDetection detectFrequencyAnomaly(List<AccessPattern> recent, List<AccessPattern> historical) {
        double recentFrequency = recent.size() / 60.0; // per minute
        double historicalFrequency = historical.isEmpty() ? 0 : historical.size() / (24.0 * 60); // per minute

        if (historicalFrequency == 0) {
            return new AnomalyDetection(false, 0.0f, "BASELINE_NOT_SET", "No historical data");
        }

        double deviationFactor = Math.abs(recentFrequency - historicalFrequency) / (historicalFrequency + 1);
        boolean isAnomaly = deviationFactor > THRESHOLD_BASELINE_DEVIATION;
        float anomalyScore = Math.min(1.0f, (float) deviationFactor);

        return new AnomalyDetection(isAnomaly, anomalyScore, "FREQUENCY_DEVIATION",
            String.format("Recent: %.2f/min, Historical: %.2f/min", recentFrequency, historicalFrequency));
    }

    private AnomalyDetection detectQueryAnomaly(List<AccessPattern> recent, List<AccessPattern> historical) {
        Set<String> recentResources = recent.stream()
            .map(AccessPattern::getResourceId)
            .collect(Collectors.toSet());

        Set<String> historicalResources = historical.stream()
            .map(AccessPattern::getResourceId)
            .collect(Collectors.toSet());

        // Count novel resources
        long novelResourceCount = recentResources.stream()
            .filter(r -> !historicalResources.contains(r))
            .count();

        float novelFraction = recentResources.isEmpty() ? 0 : (float) novelResourceCount / recentResources.size();
        boolean isAnomaly = novelFraction > 0.5f;

        return new AnomalyDetection(isAnomaly, novelFraction, "QUERY_PATTERN_DEVIATION",
            String.format("Novel resources: %d/%d (%.1f%%)", novelResourceCount, recentResources.size(),
                novelFraction * 100));
    }

    private AnomalyDetection detectModificationAnomaly(List<AccessPattern> recent) {
        long modifyCount = recent.stream()
            .filter(p -> p.getAction().contains("UPDATE") || p.getAction().contains("DELETE"))
            .count();

        // If >70% modifications, flag as anomaly
        float modificationRatio = recent.isEmpty() ? 0 : (float) modifyCount / recent.size();
        boolean isAnomaly = modificationRatio > 0.7f;

        return new AnomalyDetection(isAnomaly, modificationRatio, "HIGH_MODIFICATION_RATIO",
            String.format("Modifications: %d/%d (%.1f%%)", modifyCount, recent.size(), modificationRatio * 100));
    }

    private AnomalyDetection detectTimingAnomaly(List<AccessPattern> recent, List<AccessPattern> historical) {
        // Get hours of day for recent accesses
        Set<Integer> recentHours = recent.stream()
            .map(p -> p.getTimestamp().getHour())
            .collect(Collectors.toSet());

        Set<Integer> historicalHours = historical.stream()
            .map(p -> p.getTimestamp().getHour())
            .collect(Collectors.toSet());

        // Check if accessing during off-hours (22:00 - 06:00)
        long offHourCount = recent.stream()
            .filter(p -> {
                int hour = p.getTimestamp().getHour();
                return hour >= 22 || hour < 6;
            })
            .count();

        float offHourRatio = recent.isEmpty() ? 0 : (float) offHourCount / recent.size();
        boolean isAnomaly = offHourRatio > 0.5f && historical.stream()
            .filter(p -> {
                int hour = p.getTimestamp().getHour();
                return hour >= 22 || hour < 6;
            })
            .count() == 0;

        return new AnomalyDetection(isAnomaly, offHourRatio, "OFF_HOURS_ACCESS",
            String.format("Off-hours accesses: %d (%.1f%%)", offHourCount, offHourRatio * 100));
    }

    private AnomalyDetection detectResourceAnomaly(List<AccessPattern> recent, List<AccessPattern> historical) {
        Set<String> recentResources = recent.stream()
            .map(AccessPattern::getResourceId)
            .collect(Collectors.toSet());

        Set<String> historicalResources = historical.stream()
            .map(AccessPattern::getResourceId)
            .collect(Collectors.toSet());

        // Calculate Jaccard similarity
        Set<String> intersection = new HashSet<>(recentResources);
        intersection.retainAll(historicalResources);

        Set<String> union = new HashSet<>(recentResources);
        union.addAll(historicalResources);

        float similarity = union.isEmpty() ? 0 : (float) intersection.size() / union.size();
        boolean isAnomaly = similarity < THRESHOLD_RESOURCE_DEVIATION;

        return new AnomalyDetection(isAnomaly, 1.0f - similarity, "RESOURCE_DEVIATION",
            String.format("Resource similarity: %.1f%%", similarity * 100));
    }

    private AnomalyDetection detectRepeatedFailures(List<AccessPattern> recent) {
        long failureCount = recent.stream()
            .filter(p -> !p.isSuccessful())
            .count();

        float failureRatio = recent.isEmpty() ? 0 : (float) failureCount / recent.size();
        boolean isAnomaly = failureRatio > THRESHOLD_REPEATED_FAILURES;

        return new AnomalyDetection(isAnomaly, failureRatio, "REPEATED_FAILURES",
            String.format("Failed attempts: %d/%d (%.1f%%)", failureCount, recent.size(), failureRatio * 100));
    }

    private String determineThreatLevel(float score) {
        if (score >= 0.9f) {
            return "CRITICAL";
        } else if (score >= 0.7f) {
            return "HIGH";
        } else if (score >= 0.5f) {
            return "MEDIUM";
        } else if (score >= 0.3f) {
            return "LOW";
        }
        return "MINIMAL";
    }

    private String buildReasoningStatement(List<String> indicators, float score, String userId) {
        StringBuilder sb = new StringBuilder();
        sb.append("User ").append(userId).append(" threat analysis: ");

        if (indicators.isEmpty()) {
            sb.append("No significant anomalies detected.");
        } else {
            sb.append("Detected ").append(indicators.size()).append(" anomalies: ");
            sb.append(String.join("; ", indicators));
        }

        sb.append(" (Score: ").append(String.format("%.2f", score)).append(")");

        return sb.toString();
    }
}
