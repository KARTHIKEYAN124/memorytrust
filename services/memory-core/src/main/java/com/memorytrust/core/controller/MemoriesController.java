package com.memorytrust.core.controller;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.dto.ProvenanceEventDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.service.MemoryIngestionService;
import com.memorytrust.core.service.MemoryRetrievalService;
import com.memorytrust.core.service.ProvenanceService;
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
@RequestMapping("/v1/memories")
@RequiredArgsConstructor
public class MemoriesController {

    private final MemoryIngestionService memoryIngestionService;
    private final MemoryRetrievalService memoryRetrievalService;
    private final ProvenanceService provenanceService;

    @PostMapping
    public ResponseEntity<MemoryDTO.MemoryResponseDTO> createMemory(
            @Valid @RequestBody MemoryDTO.MemoryCreateRequest request) {
        log.info("Creating new memory for workspace: {} with externalId: {}", request.workspaceId, request.externalId);

        Memory memory = memoryIngestionService.ingestMemory(request);
        provenanceService.recordMemoryCreation(memory, "SYSTEM", "API", request.sourceContext);

        MemoryDTO.MemoryResponseDTO response = new MemoryDTO.MemoryResponseDTO();
        response.id = memory.getId();
        response.externalId = memory.getExternalId();
        response.workspaceId = memory.getWorkspace().getId();
        response.agentId = memory.getAgentId();
        response.content = memory.getContent();
        response.status = memory.getStatus().toString();
        response.trustScore = memory.getTrustScore();
        response.createdAt = memory.getCreatedAt();
        response.updatedAt = memory.getUpdatedAt();

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/{memoryId}")
    public ResponseEntity<MemoryDTO> getMemory(
            @PathVariable Long memoryId,
            @RequestParam Long workspaceId) {
        log.info("Retrieving memory: {} from workspace: {}", memoryId, workspaceId);

        MemoryDTO memory = memoryRetrievalService.getMemoryById(memoryId, workspaceId);
        return ResponseEntity.ok(memory);
    }

    @GetMapping("/external/{externalId}")
    public ResponseEntity<MemoryDTO> getMemoryByExternalId(
            @PathVariable String externalId,
            @RequestParam Long workspaceId) {
        log.info("Retrieving memory by externalId: {} from workspace: {}", externalId, workspaceId);

        MemoryDTO memory = memoryRetrievalService.getMemoryByExternalId(externalId, workspaceId);
        return ResponseEntity.ok(memory);
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<Page<MemoryDTO>> getWorkspaceMemories(
            @PathVariable Long workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving memories for workspace: {} (page: {}, size: {})", workspaceId, page, size);

        Pageable pageable = PageRequest.of(page, size);
        Page<MemoryDTO> memories = memoryRetrievalService.getWorkspaceMemories(workspaceId, pageable);

        return ResponseEntity.ok(memories);
    }

    @GetMapping("/workspace/{workspaceId}/agent/{agentId}")
    public ResponseEntity<List<MemoryDTO>> getAgentMemories(
            @PathVariable Long workspaceId,
            @PathVariable String agentId) {
        log.info("Retrieving memories for agent: {} in workspace: {}", agentId, workspaceId);

        List<MemoryDTO> memories = memoryRetrievalService.getMemoriesByAgent(workspaceId, agentId);
        return ResponseEntity.ok(memories);
    }

    @GetMapping("/workspace/{workspaceId}/tags/{tag}")
    public ResponseEntity<Page<MemoryDTO>> getMemoriesByTag(
            @PathVariable Long workspaceId,
            @PathVariable String tag,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving memories by tag: {} in workspace: {}", tag, workspaceId);

        Pageable pageable = PageRequest.of(page, size);
        Page<MemoryDTO> memories = memoryRetrievalService.getMemoriesByTag(workspaceId, tag, pageable);

        return ResponseEntity.ok(memories);
    }

    @GetMapping("/workspace/{workspaceId}/trust-level/{trustLevel}")
    public ResponseEntity<Page<MemoryDTO>> getMemoriesByTrustLevel(
            @PathVariable Long workspaceId,
            @PathVariable String trustLevel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving memories by trust level: {} in workspace: {}", trustLevel, workspaceId);

        Pageable pageable = PageRequest.of(page, size);
        Memory.MemoryTrustLevel level = Memory.MemoryTrustLevel.valueOf(trustLevel);
        Page<MemoryDTO> memories = memoryRetrievalService.getMemoriesByTrustLevel(workspaceId, level, pageable);

        return ResponseEntity.ok(memories);
    }

    @GetMapping("/workspace/{workspaceId}/high-trust")
    public ResponseEntity<Page<MemoryDTO>> getHighTrustMemories(
            @PathVariable Long workspaceId,
            @RequestParam(defaultValue = "0.7") Float minScore,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving high trust memories (minScore: {}) in workspace: {}", minScore, workspaceId);

        Pageable pageable = PageRequest.of(page, size);
        Page<MemoryDTO> memories = memoryRetrievalService.getHighTrustMemories(workspaceId, minScore, pageable);

        return ResponseEntity.ok(memories);
    }

    @GetMapping("/workspace/{workspaceId}/active")
    public ResponseEntity<List<MemoryDTO>> getActiveMemories(
            @PathVariable Long workspaceId) {
        log.info("Retrieving active memories in workspace: {}", workspaceId);

        List<MemoryDTO> memories = memoryRetrievalService.getActiveMemories(workspaceId);
        return ResponseEntity.ok(memories);
    }

    @GetMapping("/workspace/{workspaceId}/expired")
    public ResponseEntity<List<MemoryDTO>> getExpiredMemories(
            @PathVariable Long workspaceId) {
        log.info("Retrieving expired memories in workspace: {}", workspaceId);

        List<MemoryDTO> memories = memoryRetrievalService.getExpiredMemories(workspaceId);
        return ResponseEntity.ok(memories);
    }

    @PutMapping("/{memoryId}")
    public ResponseEntity<MemoryDTO.MemoryResponseDTO> updateMemory(
            @PathVariable Long memoryId,
            @Valid @RequestBody MemoryDTO.MemoryUpdateRequest request,
            @RequestParam Long workspaceId) {
        log.info("Updating memory: {} in workspace: {}", memoryId, workspaceId);

        Memory memory = memoryIngestionService.getMemory(memoryId);

        if (!memory.getWorkspace().getId().equals(workspaceId)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        MemoryDTO.MemoryCreateRequest createRequest = new MemoryDTO.MemoryCreateRequest();
        createRequest.externalId = memory.getExternalId();
        createRequest.workspaceId = workspaceId;
        createRequest.agentId = memory.getAgentId();
        createRequest.content = request.content;
        createRequest.summary = request.summary;
        createRequest.category = request.category;
        createRequest.tags = request.tags;
        createRequest.metadata = request.metadata;
        createRequest.sourceContext = memory.getSourceContext();

        memory = memoryIngestionService.updateMemory(memory, createRequest);
        provenanceService.recordMemoryUpdate(memory.getId(), memory.getContent(), request.content, "SYSTEM", request.changeReason);

        MemoryDTO.MemoryResponseDTO response = new MemoryDTO.MemoryResponseDTO();
        response.id = memory.getId();
        response.externalId = memory.getExternalId();
        response.workspaceId = memory.getWorkspace().getId();
        response.agentId = memory.getAgentId();
        response.content = memory.getContent();
        response.status = memory.getStatus().toString();
        response.trustScore = memory.getTrustScore();
        response.createdAt = memory.getCreatedAt();
        response.updatedAt = memory.getUpdatedAt();

        return ResponseEntity.ok(response);
    }

    @PostMapping("/{memoryId}/validate")
    public ResponseEntity<Void> validateMemory(
            @PathVariable Long memoryId,
            @RequestParam boolean approved,
            @RequestParam Long workspaceId) {
        log.info("Validating memory: {} in workspace: {} (approved: {})", memoryId, workspaceId, approved);

        Memory memory = memoryIngestionService.getMemory(memoryId);
        if (!memory.getWorkspace().getId().equals(workspaceId)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        memoryIngestionService.validateMemory(memoryId, approved);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{memoryId}/audit-trail")
    public ResponseEntity<List<ProvenanceEventDTO>> getMemoryAuditTrail(
            @PathVariable Long memoryId) {
        log.info("Retrieving audit trail for memory: {}", memoryId);

        List<ProvenanceEventDTO> auditTrail = memoryRetrievalService.getMemoryAuditTrail(memoryId)
            .stream()
            .map(event -> ProvenanceEventDTO.builder()
                .id(event.getId())
                .eventId(event.getEventId())
                .memoryId(event.getMemory() != null ? event.getMemory().getId() : null)
                .workspaceId(event.getWorkspace().getId())
                .eventType(event.getEventType().toString())
                .actor(event.getActor())
                .actionDescription(event.getActionDescription())
                .createdAt(event.getCreatedAt())
                .build())
            .toList();

        return ResponseEntity.ok(auditTrail);
    }

    @DeleteMapping("/{memoryId}")
    public ResponseEntity<Void> deleteMemory(
            @PathVariable Long memoryId,
            @RequestParam Long workspaceId) {
        log.info("Deleting memory: {} from workspace: {}", memoryId, workspaceId);

        Memory memory = memoryIngestionService.getMemory(memoryId);
        if (!memory.getWorkspace().getId().equals(workspaceId)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        memory.markForDeletion();
        provenanceService.recordMemoryStatusChange(memoryId, memory.getStatus().toString(),
            Memory.MemoryStatus.DELETION_PENDING.toString(), "SYSTEM", "Scheduled for deletion");

        return ResponseEntity.ok().build();
    }
}
