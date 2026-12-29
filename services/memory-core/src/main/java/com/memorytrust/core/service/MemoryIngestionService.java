package com.memorytrust.core.service;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryTrustAssessment;
import com.memorytrust.core.entity.MemoryVersion;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.MemoryTrustAssessmentRepository;
import com.memorytrust.core.repository.MemoryVersionRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MemoryIngestionService {

    private final MemoryRepository memoryRepository;
    private final MemoryVersionRepository memoryVersionRepository;
    private final MemoryTrustAssessmentRepository memoryTrustAssessmentRepository;
    private final WorkspaceRepository workspaceRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public Memory ingestMemory(MemoryDTO.MemoryCreateRequest request) {
        log.info("Ingesting memory with externalId: {}", request.externalId);

        Workspace workspace = workspaceRepository.findById(request.workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        if (!workspace.isActive()) {
            throw new IllegalStateException("Workspace is not active");
        }

        String contentHash = DigestUtils.sha256Hex(request.content);

        Optional<Memory> existingMemory = memoryRepository.findByExternalIdAndWorkspaceId(
            request.externalId, request.workspaceId
        );

        if (existingMemory.isPresent()) {
            log.warn("Memory already exists for externalId: {}", request.externalId);
            return updateMemory(existingMemory.get(), request);
        }

        Memory memory = Memory.builder()
            .externalId(request.externalId)
            .workspace(workspace)
            .agentId(request.agentId)
            .content(request.content)
            .contentHash(contentHash)
            .summary(request.summary)
            .category(Memory.MemoryCategory.valueOf(request.category != null ? request.category : "GENERAL"))
            .status(Memory.MemoryStatus.CANDIDATE)
            .trustLevel(Memory.MemoryTrustLevel.UNVERIFIED)
            .trustScore(0.0f)
            .sourceContext(request.sourceContext)
            .sourceAgent(request.agentId)
            .sourceTimestamp(LocalDateTime.now().toString())
            .tags(request.tags)
            .metadata(request.metadata)
            .expiresAt(request.expiresAt)
            .build();

        memory = memoryRepository.save(memory);

        MemoryVersion version = MemoryVersion.createForNewMemory(memory, request.content, contentHash);
        memoryVersionRepository.save(version);

        workspace.setTotalMemories(workspace.getTotalMemories() + 1);
        workspaceRepository.save(workspace);

        publishIngestionEvent(memory, "MEMORY_CREATED");

        log.info("Memory ingested successfully with id: {}", memory.getId());
        return memory;
    }

    public Memory updateMemory(Memory memory, MemoryDTO.MemoryCreateRequest request) {
        String newContentHash = DigestUtils.sha256Hex(request.content);

        if (newContentHash.equals(memory.getContentHash())) {
            log.debug("Memory content unchanged for externalId: {}", request.externalId);
            return memory;
        }

        int nextVersion = memoryVersionRepository.getMaxVersionNumber(memory.getId()).orElse(1) + 1;

        MemoryVersion newVersion = MemoryVersion.createForUpdate(
            memory, request.content, newContentHash,
            memory.getContent(), memory.getContentHash(),
            "Updated by ingestion", request.agentId, nextVersion
        );

        memory.setContent(request.content);
        memory.setContentHash(newContentHash);
        memory.setSummary(request.summary);
        memory.setStatus(Memory.MemoryStatus.VALIDATING);

        memory = memoryRepository.save(memory);
        memoryVersionRepository.save(newVersion);

        publishIngestionEvent(memory, "MEMORY_UPDATED");

        log.info("Memory updated for externalId: {} to version {}", request.externalId, nextVersion);
        return memory;
    }

    public void markAsCandidateForValidation(Long memoryId) {
        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        memory.setStatus(Memory.MemoryStatus.VALIDATING);
        memoryRepository.save(memory);

        publishIngestionEvent(memory, "VALIDATION_STARTED");
    }

    public void validateMemory(Long memoryId, boolean approved) {
        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        if (approved) {
            memory.setStatus(Memory.MemoryStatus.ACTIVE);
            publishIngestionEvent(memory, "MEMORY_VALIDATED");
        } else {
            memory.setStatus(Memory.MemoryStatus.REJECTED);
            publishIngestionEvent(memory, "MEMORY_REJECTED");
        }

        memoryRepository.save(memory);
    }

    @Transactional(readOnly = true)
    public Memory getMemory(Long memoryId) {
        return memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found with id: " + memoryId));
    }

    private void publishIngestionEvent(Memory memory, String eventType) {
        try {
            String eventKey = String.format("memory-%d-%s", memory.getId(), UUID.randomUUID());
            kafkaTemplate.send("memory-ingestion-events", eventKey, buildEventPayload(memory, eventType));
            log.debug("Published ingestion event: {} for memory: {}", eventType, memory.getId());
        } catch (Exception e) {
            log.error("Failed to publish ingestion event for memory: {}", memory.getId(), e);
        }
    }

    private Object buildEventPayload(Memory memory, String eventType) {
        return java.util.Map.of(
            "eventType", eventType,
            "memoryId", memory.getId(),
            "externalId", memory.getExternalId(),
            "workspaceId", memory.getWorkspace().getId(),
            "agentId", memory.getAgentId(),
            "status", memory.getStatus(),
            "timestamp", System.currentTimeMillis()
        );
    }
}
