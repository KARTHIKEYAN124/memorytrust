package com.memorytrust.core.controller;

import com.memorytrust.core.dto.SecurityIncidentDTO;
import com.memorytrust.core.entity.SecurityIncident;
import com.memorytrust.core.service.MemorySecurityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/v1/security")
@RequiredArgsConstructor
public class SecurityController {

    private final MemorySecurityService memorySecurityService;

    @PostMapping("/incidents")
    public ResponseEntity<SecurityIncidentDTO> reportIncident(
            @Valid @RequestBody SecurityIncidentDTO.SecurityIncidentRequest request) {
        log.info("Reporting security incident of type: {} with severity: {}", request.getType(), request.getSeverity());

        SecurityIncident incident = memorySecurityService.reportIncident(request);

        SecurityIncidentDTO response = SecurityIncidentDTO.builder()
            .id(incident.getId())
            .incidentId(incident.getIncidentId())
            .type(incident.getType().toString())
            .severity(incident.getSeverity().toString())
            .status(incident.getStatus().toString())
            .description(incident.getDescription())
            .evidence(incident.getEvidence())
            .detectionMethod(incident.getDetectionMethod())
            .detectedBy(incident.getDetectedBy())
            .affectedMemoryIds(incident.getAffectedMemoryIds())
            .quarantineApplied(incident.getQuarantineApplied())
            .createdAt(incident.getCreatedAt())
            .build();

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/workspace/{workspaceId}/incidents")
    public ResponseEntity<Page<SecurityIncidentDTO>> getIncidents(
            @PathVariable Long workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving incidents for workspace: {}", workspaceId);

        Pageable pageable = PageRequest.of(page, size);
        Page<SecurityIncident> incidents = memorySecurityService.getWorkspaceIncidents(workspaceId, pageable);

        return ResponseEntity.ok(incidents.map(incident -> SecurityIncidentDTO.builder()
            .id(incident.getId())
            .incidentId(incident.getIncidentId())
            .type(incident.getType().toString())
            .severity(incident.getSeverity().toString())
            .status(incident.getStatus().toString())
            .description(incident.getDescription())
            .createdAt(incident.getCreatedAt())
            .build()));
    }

    @GetMapping("/workspace/{workspaceId}/incidents/severity/{severity}")
    public ResponseEntity<Page<SecurityIncidentDTO>> getIncidentsBySeverity(
            @PathVariable Long workspaceId,
            @PathVariable String severity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving incidents with severity: {} for workspace: {}", severity, workspaceId);

        Pageable pageable = PageRequest.of(page, size);
        Page<SecurityIncident> incidents = memorySecurityService.getIncidentsBySeverity(workspaceId, severity, pageable);

        return ResponseEntity.ok(incidents.map(incident -> SecurityIncidentDTO.builder()
            .id(incident.getId())
            .incidentId(incident.getIncidentId())
            .type(incident.getType().toString())
            .severity(incident.getSeverity().toString())
            .status(incident.getStatus().toString())
            .createdAt(incident.getCreatedAt())
            .build()));
    }

    @GetMapping("/workspace/{workspaceId}/critical-incidents")
    public ResponseEntity<List<SecurityIncidentDTO>> getCriticalIncidents(
            @PathVariable Long workspaceId) {
        log.info("Retrieving critical open incidents for workspace: {}", workspaceId);

        List<SecurityIncident> incidents = memorySecurityService.getCriticalOpenIncidents(workspaceId);

        List<SecurityIncidentDTO> response = incidents.stream().map(incident -> SecurityIncidentDTO.builder()
            .id(incident.getId())
            .incidentId(incident.getIncidentId())
            .type(incident.getType().toString())
            .severity(incident.getSeverity().toString())
            .status(incident.getStatus().toString())
            .description(incident.getDescription())
            .affectedMemoryIds(incident.getAffectedMemoryIds())
            .createdAt(incident.getCreatedAt())
            .build()).toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/incidents/{incidentId}")
    public ResponseEntity<SecurityIncidentDTO> getIncident(
            @PathVariable String incidentId) {
        log.info("Retrieving incident: {}", incidentId);

        SecurityIncident incident = memorySecurityService.getIncident(incidentId);

        SecurityIncidentDTO response = SecurityIncidentDTO.builder()
            .id(incident.getId())
            .incidentId(incident.getIncidentId())
            .type(incident.getType().toString())
            .severity(incident.getSeverity().toString())
            .status(incident.getStatus().toString())
            .description(incident.getDescription())
            .evidence(incident.getEvidence())
            .detectionMethod(incident.getDetectionMethod())
            .affectedMemoryIds(incident.getAffectedMemoryIds())
            .investigationNotes(incident.getInvestigationNotes())
            .createdAt(incident.getCreatedAt())
            .updatedAt(incident.getUpdatedAt())
            .resolvedAt(incident.getResolvedAt())
            .build();

        return ResponseEntity.ok(response);
    }

    @PostMapping("/incidents/{incidentId}/resolve")
    public ResponseEntity<SecurityIncidentDTO> resolveIncident(
            @PathVariable String incidentId,
            @Valid @RequestBody SecurityIncidentDTO.SecurityIncidentResolutionRequest request) {
        log.info("Resolving incident: {}", incidentId);

        SecurityIncident incident = memorySecurityService.resolveIncident(incidentId, request);

        SecurityIncidentDTO response = SecurityIncidentDTO.builder()
            .id(incident.getId())
            .incidentId(incident.getIncidentId())
            .type(incident.getType().toString())
            .severity(incident.getSeverity().toString())
            .status(incident.getStatus().toString())
            .description(incident.getDescription())
            .remediationSteps(incident.getRemediationSteps())
            .resolvedAt(incident.getResolvedAt())
            .build();

        return ResponseEntity.ok(response);
    }

    @PostMapping("/incidents/{incidentId}/dismiss")
    public ResponseEntity<Void> dismissIncident(
            @PathVariable String incidentId,
            @RequestParam String reason) {
        log.info("Dismissing incident: {} with reason: {}", incidentId, reason);

        memorySecurityService.dismissIncident(incidentId, reason);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/quarantine/memory/{memoryId}")
    public ResponseEntity<Void> quarantineMemory(
            @PathVariable Long memoryId,
            @RequestParam String reason) {
        log.info("Quarantining memory: {} with reason: {}", memoryId, reason);

        memorySecurityService.quarantineMemory(memoryId, reason);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/quarantine/release/{memoryId}")
    public ResponseEntity<Void> releaseQuarantine(
            @PathVariable Long memoryId,
            @RequestParam String reason) {
        log.info("Releasing quarantine for memory: {} with reason: {}", memoryId, reason);

        memorySecurityService.releaseQuarantine(memoryId, reason);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/workspace/{workspaceId}/incident-count")
    public ResponseEntity<Long> getOpenIncidentCount(
            @PathVariable Long workspaceId) {
        log.info("Getting open incident count for workspace: {}", workspaceId);

        Long count = memorySecurityService.countOpenIncidents(workspaceId);
        return ResponseEntity.ok(count);
    }
}
