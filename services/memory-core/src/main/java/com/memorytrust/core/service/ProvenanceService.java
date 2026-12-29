package com.memorytrust.core.service;

import com.memorytrust.core.dto.ProvenanceEventDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.ProvenanceEvent;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.ProvenanceEventRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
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
public class ProvenanceService {

    private final ProvenanceEventRepository provenanceEventRepository;
    private final MemoryRepository memoryRepository;
    private final WorkspaceRepository workspaceRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ProvenanceEvent recordMemoryCreation(Memory memory, String actor, String actorType, String sourceContext) {
        log.info("Recording memory creation for memory: {}", memory.getId());

        ProvenanceEvent event = ProvenanceEvent.ofMemoryCreation(memory, memory.getWorkspace(), actor, actorType);
        event.setEventId(UUID.randomUUID().toString());
        event.setSourceContext(sourceContext);

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    public ProvenanceEvent recordMemoryUpdate(Long memoryId, String oldValue, String newValue,
                                              String actor, String reason) {
        log.info("Recording memory update for memory: {}", memoryId);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        ProvenanceEvent event = ProvenanceEvent.ofMemoryUpdate(
            memory, memory.getWorkspace(), oldValue, newValue, actor, "SYSTEM"
        );
        event.setEventId(UUID.randomUUID().toString());
        event.setActionDescription("Memory updated: " + reason);

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    public ProvenanceEvent recordMemoryStatusChange(Long memoryId, String oldStatus, String newStatus,
                                                    String actor, String reason) {
        log.info("Recording status change for memory: {} from {} to {}", memoryId, oldStatus, newStatus);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        ProvenanceEvent event = new ProvenanceEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setMemory(memory);
        event.setWorkspace(memory.getWorkspace());
        event.setEventType(ProvenanceEvent.EventType.MEMORY_STATUS_CHANGED);
        event.setActor(actor);
        event.setActorType("USER");
        event.setOldValue(oldStatus);
        event.setNewValue(newStatus);
        event.setActionDescription("Status changed: " + reason);

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    public ProvenanceEvent recordSecurityIncident(Long memoryId, String incidentType, String evidence, String actor) {
        log.info("Recording security incident for memory: {}", memoryId);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        ProvenanceEvent event = new ProvenanceEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setMemory(memory);
        event.setWorkspace(memory.getWorkspace());
        event.setEventType(ProvenanceEvent.EventType.SECURITY_INCIDENT_REPORTED);
        event.setActor(actor);
        event.setActorType("SYSTEM");
        event.setActionDescription("Security incident detected: " + incidentType);
        if (evidence != null) event.getMetadata().put("evidence", evidence);

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    public List<ProvenanceEventDTO> getMemoryHistory(Long memoryId) {
        log.debug("Retrieving provenance history for memory: {}", memoryId);
        return provenanceEventRepository.findByMemoryIdOrderByCreatedDesc(memoryId)
            .stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    public Page<ProvenanceEventDTO> getWorkspaceEvents(Long workspaceId, String eventType, Pageable pageable) {
        log.debug("Retrieving provenance events for workspace: {} with type: {}", workspaceId, eventType);
        return provenanceEventRepository.findByWorkspaceAndEventType(
            workspaceId,
            ProvenanceEvent.EventType.valueOf(eventType),
            pageable
        ).map(this::convertToDTO);
    }

    public List<ProvenanceEventDTO> getAuditTrail(Long workspaceId, String actor, LocalDateTime startDate, LocalDateTime endDate) {
        log.debug("Retrieving audit trail for workspace: {} by actor: {} from {} to {}", workspaceId, actor, startDate, endDate);
        return provenanceEventRepository.findAuditTrail(workspaceId, actor, startDate, endDate)
            .stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    public List<ProvenanceEventDTO> getUnverifiedEvents(Long workspaceId) {
        log.debug("Retrieving unverified provenance events for workspace: {}", workspaceId);
        return provenanceEventRepository.findUnverifiedEvents(workspaceId)
            .stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    public ProvenanceEvent verifyEvent(String eventId, String verificationMethod) {
        log.info("Verifying provenance event: {}", eventId);

        ProvenanceEvent event = provenanceEventRepository.findByEventId(eventId)
            .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        event.markAsVerified(verificationMethod);
        event = provenanceEventRepository.save(event);

        log.info("Event verified: {}", eventId);
        return event;
    }

    @Cacheable(value = "provenance_stats", key = "#workspaceId")
    public Map<String, Long> getWorkspaceProvenanceStats(Long workspaceId) {
        log.debug("Calculating provenance statistics for workspace: {}", workspaceId);

        Map<String, Long> stats = new HashMap<>();
        stats.put("MEMORY_CREATED", provenanceEventRepository.countEventsByType(
            workspaceId, ProvenanceEvent.EventType.MEMORY_CREATED));
        stats.put("MEMORY_UPDATED", provenanceEventRepository.countEventsByType(
            workspaceId, ProvenanceEvent.EventType.MEMORY_UPDATED));
        stats.put("MEMORY_DELETED", provenanceEventRepository.countEventsByType(
            workspaceId, ProvenanceEvent.EventType.MEMORY_DELETED));

        return stats;
    }

    private void publishProvenanceEvent(ProvenanceEvent event) {
        try {
            kafkaTemplate.send("provenance-events", event.getEventId(), buildEventPayload(event));
            log.debug("Published provenance event: {} for memory: {}", event.getEventType(), event.getMemory().getId());
        } catch (Exception e) {
            log.error("Failed to publish provenance event: {}", event.getEventId(), e);
        }
    }

    private Object buildEventPayload(ProvenanceEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", event.getEventId());
        payload.put("eventType", event.getEventType());
        payload.put("actor", event.getActor());
        payload.put("actorType", event.getActorType());

        if (event.getMemory() != null) {
            payload.put("memoryId", event.getMemory().getId());
        }

        payload.put("workspaceId", event.getWorkspace().getId());
        payload.put("oldValue", event.getOldValue());
        payload.put("newValue", event.getNewValue());
        payload.put("isVerified", event.getIsVerified());
        payload.put("timestamp", System.currentTimeMillis());

        return payload;
    }

    public ProvenanceEvent recordRepairInitiation(Memory memory, Object repairJob, String actor) {
        log.info("Recording repair initiation for memory: {}", memory.getId());

        ProvenanceEvent event = new ProvenanceEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setMemory(memory);
        event.setWorkspace(memory.getWorkspace());
        event.setEventType(ProvenanceEvent.EventType.REPAIR_INITIATED);
        event.setActor(actor);
        event.setActorType("SYSTEM");
        event.setActionDescription("Memory repair initiated for memory: " + memory.getExternalId());

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    public ProvenanceEvent recordRepairApproval(Memory memory, Object repairJob, String approverId) {
        log.info("Recording repair approval for memory: {}", memory.getId());

        ProvenanceEvent event = new ProvenanceEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setMemory(memory);
        event.setWorkspace(memory.getWorkspace());
        event.setEventType(ProvenanceEvent.EventType.REPAIR_INITIATED);
        event.setActor(approverId);
        event.setActorType("USER");
        event.setActionDescription("Memory repair approved for memory: " + memory.getExternalId());

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    public ProvenanceEvent recordRepairApplied(Memory memory, Object repairJob, String actor) {
        log.info("Recording repair applied for memory: {}", memory.getId());

        ProvenanceEvent event = new ProvenanceEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setMemory(memory);
        event.setWorkspace(memory.getWorkspace());
        event.setEventType(ProvenanceEvent.EventType.REPAIR_INITIATED);
        event.setActor(actor);
        event.setActorType("SYSTEM");
        event.setActionDescription("Memory repair applied for memory: " + memory.getExternalId());
        event.setNewValue(memory.getContent());

        event = provenanceEventRepository.save(event);
        publishProvenanceEvent(event);

        return event;
    }

    private ProvenanceEventDTO convertToDTO(ProvenanceEvent event) {
        return ProvenanceEventDTO.builder()
            .id(event.getId())
            .eventId(event.getEventId())
            .memoryId(event.getMemory() != null ? event.getMemory().getId() : null)
            .workspaceId(event.getWorkspace().getId())
            .eventType(event.getEventType().toString())
            .actor(event.getActor())
            .actorType(event.getActorType())
            .actionDescription(event.getActionDescription())
            .sourceContext(event.getSourceContext())
            .metadata(event.getMetadata())
            .oldValue(event.getOldValue())
            .newValue(event.getNewValue())
            .isVerified(event.getIsVerified())
            .verificationMethod(event.getVerificationMethod())
            .createdAt(event.getCreatedAt())
            .build();
    }
}
