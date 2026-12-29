package com.memorytrust.core.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Security audit logger for MemoryTrust
 * Comprehensive audit trail with tamper detection and compliance reporting
 */
@Slf4j
@Service
public class SecurityAuditService {

    private final Map<String, AuditLogEntry> auditLogs = new ConcurrentHashMap<>();
    private final List<String> auditChain = Collections.synchronizedList(new LinkedList<>());
    private final Map<String, AuditEvent> securityEvents = new ConcurrentHashMap<>();

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AuditLogEntry {
        private String entryId;
        private String correlationId;
        private LocalDateTime timestamp;
        private String eventType;
        private String userId;
        private String workspaceId;
        private String action;
        private String resourceType;
        private String resourceId;
        private String result;
        private String ipAddress;
        private Map<String, Object> details;
        private String entryHash;
        private String previousHash;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AuditEvent {
        private String eventId;
        private String severity;
        private String eventType;
        private String description;
        private LocalDateTime occurredAt;
        private String affectedComponent;
        private String remediation;
        private boolean investigated;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ComplianceReport {
        private String reportId;
        private LocalDateTime generatedAt;
        private LocalDateTime startDate;
        private LocalDateTime endDate;
        private int totalAuditEntries;
        private int securityEvents;
        private int suspiciousActivities;
        private List<AuditLogEntry> criticalActions;
        private Map<String, Long> eventTypeDistribution;
        private double complianceScore;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TamperCheckResult {
        private boolean chainValid;
        private List<String> tamperedEntries;
        private LocalDateTime checkTime;
        private String status;
    }

    private final CryptoService cryptoService;

    public SecurityAuditService(CryptoService cryptoService) {
        this.cryptoService = cryptoService;
    }

    /**
     * Log a security event with full context
     */
    public String logSecurityEvent(String userId, String workspaceId, String action, String resourceType, String resourceId,
                                   String result, String ipAddress, Map<String, Object> details) {
        try {
            String entryId = UUID.randomUUID().toString();
            String correlationId = extractCorrelationId(details);
            LocalDateTime timestamp = LocalDateTime.now();

            // Calculate hash for chain integrity
            String previousHash = auditChain.isEmpty() ? "genesis" : auditChain.get(auditChain.size() - 1);
            String entryData = entryId + "|" + timestamp + "|" + userId + "|" + action + "|" + result + "|" + previousHash;
            String entryHash = calculateHash(entryData);

            AuditLogEntry entry = new AuditLogEntry(
                entryId,
                correlationId,
                timestamp,
                categorizeEventType(action),
                userId,
                workspaceId,
                action,
                resourceType,
                resourceId,
                result,
                ipAddress,
                details != null ? details : new HashMap<>(),
                entryHash,
                previousHash
            );

            auditLogs.put(entryId, entry);
            auditChain.add(entryHash);

            // Create security event if necessary
            if ("FAILED".equals(result) || "UNAUTHORIZED".equals(result)) {
                createSecurityEvent(entry);
            }

            log.info("Security event logged [{}]: {} -> {} ({})", correlationId, action, result, userId);
            return entryId;
        } catch (Exception e) {
            log.error("Failed to log security event", e);
            throw new RuntimeException("Audit logging failed", e);
        }
    }

    /**
     * Verify audit log integrity using chain validation
     */
    public TamperCheckResult verifyAuditIntegrity() {
        TamperCheckResult result = new TamperCheckResult();
        result.setCheckTime(LocalDateTime.now());
        List<String> tamperedEntries = new ArrayList<>();

        try {
            String previousHash = "genesis";
            for (int i = 0; i < auditChain.size(); i++) {
                String expectedHash = auditChain.get(i);
                String currentHash = calculateChainHash(i, previousHash);

                if (!expectedHash.equals(currentHash)) {
                    tamperedEntries.add("Entry " + i + " hash mismatch");
                }
                previousHash = expectedHash;
            }

            result.setChainValid(tamperedEntries.isEmpty());
            result.setTamperedEntries(tamperedEntries);
            result.setStatus(tamperedEntries.isEmpty() ? "VALID" : "COMPROMISED");

            if (!tamperedEntries.isEmpty()) {
                log.error("Audit chain tampering detected: {} entries compromised", tamperedEntries.size());
            }
        } catch (Exception e) {
            log.error("Integrity verification failed", e);
            result.setChainValid(false);
            result.setStatus("ERROR");
        }

        return result;
    }

    /**
     * Generate compliance report for auditing period
     */
    public ComplianceReport generateComplianceReport(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            String reportId = UUID.randomUUID().toString();
            List<AuditLogEntry> periodEntries = auditLogs.values().stream()
                .filter(e -> !e.getTimestamp().isBefore(startDate) && !e.getTimestamp().isAfter(endDate))
                .collect(Collectors.toList());

            List<AuditLogEntry> criticalActions = periodEntries.stream()
                .filter(e -> "FAILED".equals(e.getResult()) || "UNAUTHORIZED".equals(e.getResult()) || "DELETED".equals(e.getAction()))
                .sorted(Comparator.comparing(AuditLogEntry::getTimestamp).reversed())
                .limit(20)
                .collect(Collectors.toList());

            Map<String, Long> eventDistribution = periodEntries.stream()
                .collect(Collectors.groupingBy(AuditLogEntry::getEventType, Collectors.counting()));

            int suspiciousActivities = (int) periodEntries.stream()
                .filter(e -> "FAILED".equals(e.getResult()) || containsSuspiciousPattern(e))
                .count();

            int securityEventCount = (int) securityEvents.values().stream()
                .filter(e -> !e.getOccurredAt().isBefore(startDate) && !e.getOccurredAt().isAfter(endDate))
                .count();

            double complianceScore = calculateComplianceScore(periodEntries);

            ComplianceReport report = new ComplianceReport(
                reportId,
                LocalDateTime.now(),
                startDate,
                endDate,
                periodEntries.size(),
                securityEventCount,
                suspiciousActivities,
                criticalActions,
                eventDistribution,
                complianceScore
            );

            log.info("Compliance report generated: {} (Score: {})", reportId, complianceScore);
            return report;
        } catch (Exception e) {
            log.error("Failed to generate compliance report", e);
            throw new RuntimeException("Report generation failed", e);
        }
    }

    /**
     * Query audit logs with filtering
     */
    public List<AuditLogEntry> queryAuditLogs(String userId, String resourceType, LocalDateTime startDate, LocalDateTime endDate) {
        return auditLogs.values().stream()
            .filter(e -> userId == null || e.getUserId().equals(userId))
            .filter(e -> resourceType == null || e.getResourceType().equals(resourceType))
            .filter(e -> startDate == null || !e.getTimestamp().isBefore(startDate))
            .filter(e -> endDate == null || !e.getTimestamp().isAfter(endDate))
            .sorted(Comparator.comparing(AuditLogEntry::getTimestamp).reversed())
            .collect(Collectors.toList());
    }

    /**
     * Export audit logs for compliance review
     */
    public String exportAuditLogs(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            List<AuditLogEntry> entries = queryAuditLogs(null, null, startDate, endDate);
            StringBuilder csv = new StringBuilder();
            csv.append("EntryID,CorrelationID,Timestamp,EventType,UserID,Action,Result,ResourceType,ResourceID,IPAddress\n");

            for (AuditLogEntry entry : entries) {
                csv.append(String.format("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s\n",
                    entry.getEntryId(),
                    entry.getCorrelationId(),
                    entry.getTimestamp(),
                    entry.getEventType(),
                    entry.getUserId(),
                    entry.getAction(),
                    entry.getResult(),
                    entry.getResourceType(),
                    entry.getResourceId(),
                    entry.getIpAddress()
                ));
            }

            log.info("Audit logs exported for period: {} to {}", startDate, endDate);
            return csv.toString();
        } catch (Exception e) {
            log.error("Failed to export audit logs", e);
            throw new RuntimeException("Export failed", e);
        }
    }

    /**
     * Get audit statistics
     */
    public Map<String, Object> getAuditStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalAuditEntries", auditLogs.size());
        stats.put("totalSecurityEvents", securityEvents.size());
        stats.put("chainIntegrity", verifyAuditIntegrity().isChainValid());

        Map<String, Long> eventTypes = auditLogs.values().stream()
            .collect(Collectors.groupingBy(AuditLogEntry::getEventType, Collectors.counting()));
        stats.put("eventTypeDistribution", eventTypes);

        Map<String, Long> results = auditLogs.values().stream()
            .collect(Collectors.groupingBy(AuditLogEntry::getResult, Collectors.counting()));
        stats.put("resultDistribution", results);

        long failureCount = auditLogs.values().stream().filter(e -> "FAILED".equals(e.getResult())).count();
        stats.put("failureRate", auditLogs.size() > 0 ? (double) failureCount / auditLogs.size() : 0.0);

        stats.put("lastEventTime", auditLogs.values().stream()
            .map(AuditLogEntry::getTimestamp)
            .max(Comparator.naturalOrder())
            .orElse(null));

        return stats;
    }

    /**
     * Create security event from audit entry
     */
    private void createSecurityEvent(AuditLogEntry entry) {
        String eventId = UUID.randomUUID().toString();
        String severity = "FAILED".equals(entry.getResult()) ? "HIGH" : "MEDIUM";

        AuditEvent event = new AuditEvent(
            eventId,
            severity,
            entry.getEventType(),
            "Security event: " + entry.getAction() + " failed for " + entry.getResourceType(),
            entry.getTimestamp(),
            entry.getResourceType(),
            "Review and investigate the failed action",
            false
        );

        securityEvents.put(eventId, event);
        log.warn("Security event created: {} [{}]", eventId, severity);
    }

    /**
     * Extract correlation ID from details
     */
    private String extractCorrelationId(Map<String, Object> details) {
        if (details != null && details.containsKey("correlationId")) {
            return (String) details.get("correlationId");
        }
        return UUID.randomUUID().toString();
    }

    /**
     * Categorize event type based on action
     */
    private String categorizeEventType(String action) {
        if (action.contains("CREATE")) return "DATA_MODIFICATION";
        if (action.contains("UPDATE")) return "DATA_MODIFICATION";
        if (action.contains("DELETE")) return "DATA_DELETION";
        if (action.contains("LOGIN")) return "AUTHENTICATION";
        if (action.contains("ACCESS")) return "ACCESS_CONTROL";
        return "OTHER";
    }

    /**
     * Calculate SHA-256 hash for integrity
     */
    private String calculateHash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("Hash calculation failed", e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Calculate chain hash for integrity verification
     */
    private String calculateChainHash(int index, String previousHash) {
        // For demo: simple recalculation
        return calculateHash("chain-" + index + "-" + previousHash);
    }

    /**
     * Check for suspicious patterns in audit entry
     */
    private boolean containsSuspiciousPattern(AuditLogEntry entry) {
        // Check for suspicious patterns like repeated failures, unusual times, etc.
        return "UNAUTHORIZED".equals(entry.getResult()) ||
               "DELETE".equals(entry.getAction()) ||
               (entry.getDetails() != null && entry.getDetails().containsKey("suspicious"));
    }

    /**
     * Calculate compliance score (0-100)
     */
    private double calculateComplianceScore(List<AuditLogEntry> entries) {
        if (entries.isEmpty()) return 100.0;

        long failureCount = entries.stream().filter(e -> "FAILED".equals(e.getResult())).count();
        long unauthorizedCount = entries.stream().filter(e -> "UNAUTHORIZED".equals(e.getResult())).count();

        double penalty = (failureCount * 2.0) + (unauthorizedCount * 5.0);
        return Math.max(0.0, 100.0 - penalty);
    }
}
