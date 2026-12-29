package com.memorytrust.core.service;

import com.memorytrust.core.dto.SecurityIncidentDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.SecurityIncident;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.SecurityIncidentRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MemorySecurityService {

    private final SecurityIncidentRepository securityIncidentRepository;
    private final MemoryRepository memoryRepository;
    private final WorkspaceRepository workspaceRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public SecurityIncident reportIncident(SecurityIncidentDTO.SecurityIncidentRequest request) {
        log.info("Reporting security incident of type: {} with severity: {}", request.getType(), request.getSeverity());

        Workspace workspace = workspaceRepository.findById(request.getWorkspaceId())
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        SecurityIncident incident = SecurityIncident.builder()
            .incidentId(UUID.randomUUID().toString())
            .memory(request.getMemoryId() != null ? memoryRepository.findById(request.getMemoryId())
                .orElse(null) : null)
            .workspace(workspace)
            .type(SecurityIncident.IncidentType.valueOf(request.getType()))
            .severity(SecurityIncident.Severity.valueOf(request.getSeverity()))
            .status(SecurityIncident.IncidentStatus.OPEN)
            .description(request.getDescription())
            .evidence(request.getEvidence())
            .detectionMethod(request.getDetectionMethod())
            .detectedBy(request.getDetectedBy())
            .affectedMemoryIds(request.getAffectedMemoryIds())
            .build();

        incident = securityIncidentRepository.save(incident);

        if (incident.isCritical()) {
            quarantineRelatedMemories(incident);
        }

        publishIncidentEvent(incident, "INCIDENT_REPORTED");
        log.info("Security incident reported with id: {}", incident.getIncidentId());

        return incident;
    }

    public void quarantineMemory(Long memoryId, String reason) {
        log.info("Quarantining memory: {} with reason: {}", memoryId, reason);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        memory.markAsQuarantined();
        memoryRepository.save(memory);

        publishIncidentEvent(memory, "MEMORY_QUARANTINED");
    }

    public void releaseQuarantine(Long memoryId, String reason) {
        log.info("Releasing quarantine for memory: {} with reason: {}", memoryId, reason);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        memory.setStatus(Memory.MemoryStatus.ACTIVE);
        memoryRepository.save(memory);

        publishIncidentEvent(memory, "QUARANTINE_RELEASED");
    }

    public Page<SecurityIncident> getWorkspaceIncidents(Long workspaceId, Pageable pageable) {
        log.debug("Retrieving incidents for workspace: {}", workspaceId);
        Set<SecurityIncident.IncidentStatus> openStatuses = Set.of(
            SecurityIncident.IncidentStatus.OPEN,
            SecurityIncident.IncidentStatus.INVESTIGATING,
            SecurityIncident.IncidentStatus.QUARANTINED
        );
        return securityIncidentRepository.findByWorkspaceAndStatuses(workspaceId, openStatuses, pageable);
    }

    public Page<SecurityIncident> getIncidentsBySeverity(Long workspaceId, String severity, Pageable pageable) {
        log.debug("Retrieving incidents with severity: {} for workspace: {}", severity, workspaceId);
        return securityIncidentRepository.findByWorkspaceAndSeverity(
            workspaceId,
            SecurityIncident.Severity.valueOf(severity),
            pageable
        );
    }

    public List<SecurityIncident> getCriticalOpenIncidents(Long workspaceId) {
        log.debug("Retrieving critical open incidents for workspace: {}", workspaceId);
        return securityIncidentRepository.findCriticalOpenIncidents(
            workspaceId,
            SecurityIncident.Severity.CRITICAL,
            SecurityIncident.IncidentStatus.OPEN
        );
    }

    public SecurityIncident getIncident(String incidentId) {
        log.debug("Retrieving incident: {}", incidentId);
        return securityIncidentRepository.findByIncidentId(incidentId)
            .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));
    }

    public SecurityIncident resolveIncident(String incidentId, SecurityIncidentDTO.SecurityIncidentResolutionRequest request) {
        log.info("Resolving incident: {}", incidentId);

        SecurityIncident incident = securityIncidentRepository.findByIncidentId(incidentId)
            .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));

        incident.markAsResolved(request.getRemediationSteps(), request.getRemediatedBy());
        incident = securityIncidentRepository.save(incident);

        publishIncidentEvent(incident, "INCIDENT_RESOLVED");
        log.info("Incident resolved: {}", incidentId);

        return incident;
    }

    public void dismissIncident(String incidentId, String reason) {
        log.info("Dismissing incident: {} with reason: {}", incidentId, reason);

        SecurityIncident incident = securityIncidentRepository.findByIncidentId(incidentId)
            .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));

        incident.setStatus(SecurityIncident.IncidentStatus.DISMISSED);
        incident.setInvestigationNotes(reason);
        securityIncidentRepository.save(incident);

        publishIncidentEvent(incident, "INCIDENT_DISMISSED");
    }

    public Long countOpenIncidents(Long workspaceId) {
        log.debug("Counting open incidents for workspace: {}", workspaceId);
        return securityIncidentRepository.countOpenIncidents(
            workspaceId,
            SecurityIncident.IncidentStatus.OPEN
        );
    }

    private void quarantineRelatedMemories(SecurityIncident incident) {
        if (incident.getAffectedMemoryIds() != null && !incident.getAffectedMemoryIds().isEmpty()) {
            incident.getAffectedMemoryIds().forEach(memoryId -> {
                try {
                    quarantineMemory(memoryId, "Related to critical security incident: " + incident.getIncidentId());
                } catch (Exception e) {
                    log.error("Failed to quarantine memory: {} related to incident: {}", memoryId, incident.getIncidentId(), e);
                }
            });
        }

        incident.markAsQuarantined();
        securityIncidentRepository.save(incident);
    }

    private void publishIncidentEvent(SecurityIncident incident, String eventType) {
        try {
            String eventKey = String.format("incident-%s-%d", incident.getIncidentId(), System.currentTimeMillis());
            kafkaTemplate.send("security-incident-events", eventKey, buildIncidentEvent(incident, eventType));
            log.debug("Published incident event: {} for incident: {}", eventType, incident.getIncidentId());
        } catch (Exception e) {
            log.error("Failed to publish incident event: {}", incident.getIncidentId(), e);
        }
    }

    private void publishIncidentEvent(Memory memory, String eventType) {
        try {
            kafkaTemplate.send("security-incident-events", "memory-" + memory.getId(),
                Map.of(
                    "eventType", eventType,
                    "memoryId", memory.getId(),
                    "timestamp", System.currentTimeMillis()
                ));
        } catch (Exception e) {
            log.error("Failed to publish memory security event: {}", memory.getId(), e);
        }
    }

    private Object buildIncidentEvent(SecurityIncident incident, String eventType) {
        return Map.of(
            "eventType", eventType,
            "incidentId", incident.getIncidentId(),
            "type", incident.getType(),
            "severity", incident.getSeverity(),
            "workspaceId", incident.getWorkspace().getId(),
            "timestamp", System.currentTimeMillis()
        );
    }
}
