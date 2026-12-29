package com.memorytrust.core.controller;

import com.memorytrust.core.dto.ProvenanceEventDTO;
import com.memorytrust.core.entity.ProvenanceEvent;
import com.memorytrust.core.service.ProvenanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/v1/provenance")
@RequiredArgsConstructor
public class ProvenanceController {

    private final ProvenanceService provenanceService;

    @GetMapping("/memory/{memoryId}/history")
    public ResponseEntity<List<ProvenanceEventDTO>> getMemoryHistory(
            @PathVariable Long memoryId) {
        log.info("Retrieving provenance history for memory: {}", memoryId);

        List<ProvenanceEventDTO> history = provenanceService.getMemoryHistory(memoryId);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/workspace/{workspaceId}/events")
    public ResponseEntity<Page<ProvenanceEventDTO>> getWorkspaceEvents(
            @PathVariable Long workspaceId,
            @RequestParam String eventType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving provenance events for workspace: {} with type: {}", workspaceId, eventType);

        Pageable pageable = PageRequest.of(page, size);
        Page<ProvenanceEventDTO> events = provenanceService.getWorkspaceEvents(workspaceId, eventType, pageable);

        return ResponseEntity.ok(events);
    }

    @GetMapping("/workspace/{workspaceId}/audit-trail")
    public ResponseEntity<List<ProvenanceEventDTO>> getAuditTrail(
            @PathVariable Long workspaceId,
            @RequestParam String actor,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        log.info("Retrieving audit trail for workspace: {} by actor: {} from {} to {}", workspaceId, actor, startDate, endDate);

        List<ProvenanceEventDTO> auditTrail = provenanceService.getAuditTrail(workspaceId, actor, startDate, endDate);
        return ResponseEntity.ok(auditTrail);
    }

    @GetMapping("/workspace/{workspaceId}/unverified-events")
    public ResponseEntity<List<ProvenanceEventDTO>> getUnverifiedEvents(
            @PathVariable Long workspaceId) {
        log.info("Retrieving unverified provenance events for workspace: {}", workspaceId);

        List<ProvenanceEventDTO> events = provenanceService.getUnverifiedEvents(workspaceId);
        return ResponseEntity.ok(events);
    }

    @PostMapping("/events/{eventId}/verify")
    public ResponseEntity<ProvenanceEventDTO> verifyEvent(
            @PathVariable String eventId,
            @RequestParam String verificationMethod) {
        log.info("Verifying provenance event: {} with method: {}", eventId, verificationMethod);

        ProvenanceEvent event = provenanceService.verifyEvent(eventId, verificationMethod);

        ProvenanceEventDTO response = ProvenanceEventDTO.builder()
            .id(event.getId())
            .eventId(event.getEventId())
            .eventType(event.getEventType().toString())
            .actor(event.getActor())
            .actionDescription(event.getActionDescription())
            .isVerified(event.getIsVerified())
            .verificationMethod(event.getVerificationMethod())
            .createdAt(event.getCreatedAt())
            .build();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/workspace/{workspaceId}/stats")
    public ResponseEntity<Map<String, Long>> getWorkspaceStats(
            @PathVariable Long workspaceId) {
        log.info("Retrieving provenance statistics for workspace: {}", workspaceId);

        Map<String, Long> stats = provenanceService.getWorkspaceProvenanceStats(workspaceId);
        return ResponseEntity.ok(stats);
    }
}
