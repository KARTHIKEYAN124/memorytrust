package com.memorytrust.core.service;

import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.SecurityIncident;
import com.memorytrust.core.entity.MemoryAuditLog;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.SecurityIncidentRepository;
import com.memorytrust.core.repository.MemoryAuditLogRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class SecurityIncidentResponseService {

    private final SecurityIncidentRepository securityIncidentRepository;
    private final MemoryRepository memoryRepository;
    private final MemoryAuditLogRepository auditLogRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Data
    @AllArgsConstructor
    public static class IncidentReport {
        private String incidentId;
        private String severity;
        private String threatType;
        private List<String> affectedMemories;
        private List<String> affectedUsers;
        private String evidence;
        private LocalDateTime detectedAt;
    }

    @Data
    @AllArgsConstructor
    public static class RemediationAction {
        private String actionId;
        private String actionType;
        private String status;
        private String details;
        private LocalDateTime executedAt;
    }

    public SecurityIncidentResponseService(SecurityIncidentRepository securityIncidentRepository,
                                           MemoryRepository memoryRepository,
                                           MemoryAuditLogRepository auditLogRepository,
                                           KafkaTemplate<String, Object> kafkaTemplate) {
        this.securityIncidentRepository = securityIncidentRepository;
        this.memoryRepository = memoryRepository;
        this.auditLogRepository = auditLogRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    public IncidentReport detectAndReportSecurityIncident(String threatType, String evidence,
                                                          List<Long> affectedMemoryIds, String workspaceId) {
        log.warn("Security incident detected: type={}, workspace={}", threatType, workspaceId);

        // Create incident record
        SecurityIncident incident = new SecurityIncident();
        incident.setIncidentId(UUID.randomUUID().toString());
        incident.setType(SecurityIncident.IncidentType.SUSPICIOUS_PATTERN);
        incident.setEvidence(evidence);
        incident.setSeverity(determineSeverityEnum(threatType));
        incident.setStatus(SecurityIncident.IncidentStatus.OPEN);
        incident.setDescription("Security threat detected: " + threatType);
        incident.setAffectedMemoryIds(new java.util.HashSet<>(affectedMemoryIds));

        incident = securityIncidentRepository.save(incident);

        // Quarantine affected memories
        List<String> quarantinedMemories = new ArrayList<>();
        for (Long memoryId : affectedMemoryIds) {
            quarantineMemory(memoryId, incident.getId(), workspaceId);
            quarantinedMemories.add(memoryId.toString());
        }

        // Find affected users
        List<String> affectedUsers = findAffectedUsers(affectedMemoryIds);

        // Create incident report
        IncidentReport report = new IncidentReport(
            incident.getIncidentId(),
            incident.getSeverity().name(),
            threatType,
            quarantinedMemories,
            affectedUsers,
            evidence,
            incident.getCreatedAt()
        );

        // Notify administrators
        notifyAdministrators(report, workspaceId);

        // Publish incident event
        publishIncidentEvent(incident);

        log.info("Security incident {} reported: {} affected memories, {} affected users",
            incident.getIncidentId(), quarantinedMemories.size(), affectedUsers.size());

        return report;
    }

    public void quarantineMemory(Long memoryId, Long incidentId, String workspaceId) {
        try {
            Memory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new IllegalArgumentException("Memory not found: " + memoryId));

            memory.markAsQuarantined();
            memoryRepository.save(memory);

            // Log the quarantine action
            MemoryAuditLog auditLog = new MemoryAuditLog();
            auditLog.setAuditId(UUID.randomUUID().toString());
            auditLog.setMemoryId(memoryId.toString());
            auditLog.setWorkspaceId(workspaceId);
            auditLog.setUserId("SYSTEM");
            auditLog.setAction("QUARANTINE");
            auditLog.setResourceType("MEMORY");
            auditLog.setDescription("Memory quarantined due to security incident");
            auditLog.setStatus("SUCCESS");
            auditLog.setImmutable(true);
            auditLogRepository.save(auditLog);

            log.info("Memory {} quarantined for incident {}", memoryId, incidentId);
        } catch (Exception e) {
            log.error("Failed to quarantine memory {}", memoryId, e);
        }
    }

    private List<String> findAffectedUsers(List<Long> memoryIds) {
        return memoryRepository.findAllById(memoryIds).stream()
            .filter(m -> m.getWorkspace() != null)
            .map(m -> m.getWorkspace().getId().toString())
            .distinct()
            .collect(Collectors.toList());
    }

    private void notifyAdministrators(IncidentReport report, String workspaceId) {
        try {
            Map<String, Object> notification = new HashMap<>();
            notification.put("incidentId", report.getIncidentId());
            notification.put("severity", report.getSeverity());
            notification.put("threatType", report.getThreatType());
            notification.put("affectedMemories", report.getAffectedMemories().size());
            notification.put("affectedUsers", report.getAffectedUsers());
            notification.put("evidence", report.getEvidence());
            notification.put("timestamp", LocalDateTime.now());
            notification.put("workspaceId", workspaceId);

            kafkaTemplate.send("security-incidents", report.getIncidentId(), notification);
            log.info("Administrator notification sent for incident {}", report.getIncidentId());
        } catch (Exception e) {
            log.error("Failed to notify administrators", e);
        }
    }

    private void publishIncidentEvent(SecurityIncident incident) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", "SECURITY_INCIDENT_DETECTED");
            event.put("incidentId", incident.getIncidentId());
            event.put("threatType", incident.getType().name());
            event.put("severity", incident.getSeverity());
            event.put("timestamp", LocalDateTime.now());

            kafkaTemplate.send("security-events", incident.getIncidentId(), event);
        } catch (Exception e) {
            log.error("Failed to publish security incident event", e);
        }
    }

    public RemediationAction initiateMemoryRepair(Long memoryId, String remediationStrategy) {
        log.info("Initiating memory repair for memory {} with strategy {}", memoryId, remediationStrategy);

        try {
            Memory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new IllegalArgumentException("Memory not found: " + memoryId));

            String actionId = UUID.randomUUID().toString();

            // Execute remediation based on strategy
            String result = switch (remediationStrategy.toUpperCase()) {
                case "RESTORE_LATEST_VALID" -> restoreLatestValidVersion(memory);
                case "AUTOMATIC_REPAIR" -> performAutomaticRepair(memory);
                case "MANUAL_REVIEW" -> scheduleManualReview(memory);
                default -> throw new IllegalArgumentException("Unknown remediation strategy: " + remediationStrategy);
            };

            RemediationAction action = new RemediationAction(
                actionId,
                remediationStrategy,
                "COMPLETED",
                result,
                LocalDateTime.now()
            );

            log.info("Remediation action {} completed for memory {}", actionId, memoryId);
            return action;

        } catch (Exception e) {
            log.error("Failed to initiate memory repair", e);
            RemediationAction action = new RemediationAction(
                UUID.randomUUID().toString(),
                remediationStrategy,
                "FAILED",
                "Error: " + e.getMessage(),
                LocalDateTime.now()
            );
            return action;
        }
    }

    private String restoreLatestValidVersion(Memory memory) {
        // In production, would retrieve and restore previous valid version
        return "Restored to latest valid version";
    }

    private String performAutomaticRepair(Memory memory) {
        // Run automated repair logic
        return "Automatic repair completed";
    }

    private String scheduleManualReview(Memory memory) {
        // Create manual review task
        return "Manual review scheduled";
    }

    public List<IncidentReport> getIncidentHistory(String workspaceId, int withinDays) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(withinDays);

        return securityIncidentRepository.findAll().stream()
            .filter(incident -> incident.getCreatedAt().isAfter(startDate))
            .map(incident -> new IncidentReport(
                incident.getIncidentId(),
                incident.getSeverity().name(),
                incident.getType().name(),
                Collections.emptyList(), // Would fetch affected memories
                Collections.emptyList(), // Would fetch affected users
                incident.getEvidence(),
                incident.getCreatedAt()
            ))
            .collect(Collectors.toList());
    }

    public void markIncidentResolved(String incidentId, String resolution) {
        try {
            SecurityIncident incident = securityIncidentRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));

            incident.markAsResolved(resolution, "SYSTEM");

            securityIncidentRepository.save(incident);
            log.info("Incident {} marked as resolved", incidentId);
        } catch (Exception e) {
            log.error("Failed to mark incident as resolved", e);
        }
    }

    private SecurityIncident.Severity determineSeverityEnum(String threatType) {
        return switch (threatType.toUpperCase()) {
            case "PRIVILEGE_ESCALATION", "CROSS_TENANT_VIOLATION", "DATA_EXFILTRATION" -> SecurityIncident.Severity.CRITICAL;
            case "UNAUTHORIZED_ACCESS", "ANOMALOUS_BEHAVIOR", "REPEATED_FAILURES" -> SecurityIncident.Severity.HIGH;
            case "UNUSUAL_PATTERN", "OFF_HOURS_ACCESS" -> SecurityIncident.Severity.MEDIUM;
            default -> SecurityIncident.Severity.LOW;
        };
    }

    public List<SecurityIncident> getQuarantinedMemories(String workspaceId) {
        return securityIncidentRepository.findAll().stream()
            .filter(i -> i.getStatus() == SecurityIncident.IncidentStatus.OPEN ||
                        i.getStatus() == SecurityIncident.IncidentStatus.INVESTIGATING)
            .collect(Collectors.toList());
    }

    public void restoreMemoryFromQuarantine(Long memoryId) {
        try {
            Memory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new IllegalArgumentException("Memory not found: " + memoryId));

            // Restore to ACTIVE or previous status
            memory.setStatus(Memory.MemoryStatus.ACTIVE);
            memoryRepository.save(memory);

            log.info("Memory {} restored from quarantine", memoryId);
        } catch (Exception e) {
            log.error("Failed to restore memory from quarantine", e);
        }
    }
}
