package com.memorytrust.core.service;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.ProvenanceEvent;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.ProvenanceEventRepository;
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
@Transactional(readOnly = true)
public class MemoryRetrievalService {

    private final MemoryRepository memoryRepository;
    private final ProvenanceEventRepository provenanceEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public Page<MemoryDTO> getWorkspaceMemories(Long workspaceId, Pageable pageable) {
        log.debug("Retrieving memories for workspace: {}", workspaceId);
        return memoryRepository.findByWorkspaceAndStatus(
            workspaceId,
            Memory.MemoryStatus.ACTIVE,
            pageable
        ).map(this::convertToDTO);
    }

    public MemoryDTO getMemoryById(Long memoryId, Long workspaceId) {
        log.debug("Retrieving memory by id: {}", memoryId);
        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        if (!memory.getWorkspace().getId().equals(workspaceId)) {
            log.warn("Unauthorized access attempt to memory: {}", memoryId);
            throw new IllegalAccessError("Unauthorized access to this memory");
        }

        recordRetrieval(memory);
        return convertToDTO(memory);
    }

    public MemoryDTO getMemoryByExternalId(String externalId, Long workspaceId) {
        log.debug("Retrieving memory by externalId: {} in workspace: {}", externalId, workspaceId);
        Memory memory = memoryRepository.findByExternalIdAndWorkspaceId(externalId, workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found with externalId: " + externalId));

        recordRetrieval(memory);
        return convertToDTO(memory);
    }

    public Page<MemoryDTO> getMemoriesByTag(Long workspaceId, String tag, Pageable pageable) {
        log.debug("Retrieving memories by tag: {} for workspace: {}", tag, workspaceId);
        return memoryRepository.findByWorkspaceAndTag(workspaceId, tag, pageable)
            .map(this::convertToDTO);
    }

    public Page<MemoryDTO> getMemoriesByTrustLevel(Long workspaceId, Memory.MemoryTrustLevel trustLevel, Pageable pageable) {
        log.debug("Retrieving memories by trust level: {} for workspace: {}", trustLevel, workspaceId);
        return memoryRepository.findByWorkspaceAndTrustLevel(workspaceId, trustLevel, pageable)
            .map(this::convertToDTO);
    }

    public Page<MemoryDTO> getHighTrustMemories(Long workspaceId, Float minScore, Pageable pageable) {
        log.debug("Retrieving high trust memories (minScore: {}) for workspace: {}", minScore, workspaceId);
        return memoryRepository.findHighTrustMemories(workspaceId, minScore, pageable)
            .map(this::convertToDTO);
    }

    public List<MemoryDTO> getMemoriesByAgent(Long workspaceId, String agentId) {
        log.debug("Retrieving memories for agent: {} in workspace: {}", agentId, workspaceId);
        Set<Memory.MemoryStatus> activeStatuses = Set.of(
            Memory.MemoryStatus.ACTIVE,
            Memory.MemoryStatus.CONTESTED
        );
        return memoryRepository.findByWorkspaceAndAgentWithStatuses(workspaceId, agentId, activeStatuses)
            .stream()
            .filter(Memory::canBeRetrieved)
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    public List<MemoryDTO> getActiveMemories(Long workspaceId) {
        log.debug("Retrieving active memories for workspace: {}", workspaceId);
        Set<Memory.MemoryStatus> activeStatuses = Set.of(
            Memory.MemoryStatus.ACTIVE,
            Memory.MemoryStatus.CONTESTED
        );
        return memoryRepository.findActiveMemoriesByWorkspace(workspaceId, activeStatuses, LocalDateTime.now())
            .stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    public List<MemoryDTO> getExpiredMemories(Long workspaceId) {
        log.debug("Retrieving expired memories for workspace: {}", workspaceId);
        Set<Memory.MemoryStatus> excludedStatuses = Set.of(
            Memory.MemoryStatus.DELETED,
            Memory.MemoryStatus.DELETION_PENDING
        );
        return memoryRepository.findExpiredMemories(workspaceId, LocalDateTime.now(), excludedStatuses)
            .stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    public Long countWorkspaceMemories(Long workspaceId, Memory.MemoryStatus status) {
        log.debug("Counting memories with status: {} for workspace: {}", status, workspaceId);
        return memoryRepository.countByWorkspaceAndStatus(workspaceId, status);
    }

    @Cacheable(value = "memory_audit_trail", key = "#memoryId")
    public List<ProvenanceEvent> getMemoryAuditTrail(Long memoryId) {
        log.debug("Retrieving audit trail for memory: {}", memoryId);
        return provenanceEventRepository.findByMemoryIdOrderByCreatedDesc(memoryId);
    }

    private void recordRetrieval(Memory memory) {
        try {
            String eventKey = String.format("memory-retrieval-%d-%d", memory.getId(), System.currentTimeMillis());
            kafkaTemplate.send("memory-retrieval-events", eventKey, buildRetrievalEvent(memory));
            log.debug("Recorded retrieval for memory: {}", memory.getId());
        } catch (Exception e) {
            log.error("Failed to record memory retrieval: {}", memory.getId(), e);
        }
    }

    private Object buildRetrievalEvent(Memory memory) {
        return Map.of(
            "memoryId", memory.getId(),
            "externalId", memory.getExternalId(),
            "workspaceId", memory.getWorkspace().getId(),
            "agentId", memory.getAgentId(),
            "trustLevel", memory.getTrustLevel(),
            "trustScore", memory.getTrustScore(),
            "timestamp", System.currentTimeMillis()
        );
    }

    private MemoryDTO convertToDTO(Memory memory) {
        return MemoryDTO.builder()
            .id(memory.getId())
            .externalId(memory.getExternalId())
            .workspaceId(memory.getWorkspace().getId())
            .agentId(memory.getAgentId())
            .content(memory.getContent())
            .summary(memory.getSummary())
            .status(memory.getStatus().toString())
            .category(memory.getCategory().toString())
            .trustLevel(memory.getTrustLevel().toString())
            .trustScore(memory.getTrustScore())
            .tags(memory.getTags())
            .metadata(memory.getMetadata())
            .createdAt(memory.getCreatedAt())
            .updatedAt(memory.getUpdatedAt())
            .expiresAt(memory.getExpiresAt())
            .build();
    }
}
