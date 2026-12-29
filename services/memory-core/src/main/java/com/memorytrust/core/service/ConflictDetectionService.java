package com.memorytrust.core.service;

import com.memorytrust.core.dto.ConflictDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryConflict;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryConflictRepository;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ConflictDetectionService {

    private final MemoryConflictRepository memoryConflictRepository;
    private final MemoryRepository memoryRepository;
    private final WorkspaceRepository workspaceRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public MemoryConflict detectAndCreateConflict(Memory memory1, Memory memory2, Long workspaceId) {
        log.info("Detecting conflict between memories: {} and {}", memory1.getId(), memory2.getId());

        MemoryConflict.ConflictType conflictType = determineConflictType(memory1, memory2);
        Float similarityScore = calculateSimilarity(memory1, memory2);

        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(memory1);
        conflict.setConflictingMemory(memory2);
        conflict.setWorkspaceId(workspaceId);
        conflict.setConflictType(conflictType);
        conflict.setSimilarityScore(similarityScore);
        conflict.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
        conflict.setDescription(generateConflictDescription(memory1, memory2, conflictType));

        conflict = memoryConflictRepository.save(conflict);

        publishConflictDetectedEvent(conflict);

        log.info("Conflict created with id: {} between memories: {} and {}", conflict.getId(), memory1.getId(), memory2.getId());
        return conflict;
    }

    @Transactional(readOnly = true)
    public List<ConflictDTO.ConflictResponse> getConflictsByMemory(Long memoryId) {
        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        List<MemoryConflict> conflicts = memoryConflictRepository.findConflictsByMemoryId(memoryId);
        return conflicts.stream().map(this::toConflictResponse).toList();
    }

    @Transactional(readOnly = true)
    public Page<ConflictDTO.ConflictResponse> getConflictsByWorkspace(
            Long workspaceId, MemoryConflict.ConflictStatus status, Pageable pageable) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        return memoryConflictRepository.findByWorkspaceAndStatus(workspaceId, status, pageable)
            .map(this::toConflictResponse);
    }

    @Transactional(readOnly = true)
    public List<ConflictDTO.ConflictResponse> getUnresolvedConflicts(Long workspaceId) {
        List<MemoryConflict> conflicts = memoryConflictRepository.findUnresolvedConflictsByWorkspace(workspaceId);
        return conflicts.stream().map(this::toConflictResponse).toList();
    }

    @Transactional(readOnly = true)
    public ConflictDTO.ConflictAnalysis analyzeMemoryConflicts(Long memoryId) {
        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        List<MemoryConflict> conflicts = memoryConflictRepository.findConflictsByMemoryId(memoryId);
        List<ConflictDTO.ConflictResponse> conflictResponses = conflicts.stream()
            .map(this::toConflictResponse)
            .toList();

        Float avgSimilarity = conflicts.isEmpty() ? 0f :
            (float) conflicts.stream().mapToDouble(c -> c.getSimilarityScore()).average().orElse(0d);

        return ConflictDTO.ConflictAnalysis.builder()
            .memoryId(memoryId)
            .conflicts(conflictResponses)
            .conflictCount(conflicts.size())
            .averageSimilarity(avgSimilarity)
            .analysisTimestamp(LocalDateTime.now().toString())
            .build();
    }

    public ConflictDTO.ResolutionResponse resolveConflict(
            Long conflictId, ConflictDTO.ResolutionRequest request) {
        MemoryConflict conflict = memoryConflictRepository.findById(conflictId)
            .orElseThrow(() -> new ResourceNotFoundException("Conflict not found"));

        if (conflict.getStatus() == MemoryConflict.ConflictStatus.RESOLVED) {
            throw new IllegalStateException("Conflict is already resolved");
        }

        MemoryConflict.ResolutionStrategy strategy =
            MemoryConflict.ResolutionStrategy.valueOf(request.getStrategy());

        Memory retainedMemory = applyResolutionStrategy(conflict, strategy);
        conflict.markResolved(strategy, request.getRationale());

        memoryConflictRepository.save(conflict);

        publishConflictResolvedEvent(conflict, strategy);

        log.info("Conflict {} resolved using strategy: {}", conflictId, strategy);

        return ConflictDTO.ResolutionResponse.builder()
            .conflictId(conflictId)
            .status(conflict.getStatus().toString())
            .strategy(strategy.toString())
            .retainedMemoryId(retainedMemory.getId())
            .supersededMemoryId(conflict.getPrimaryMemory().getId().equals(retainedMemory.getId())
                ? conflict.getConflictingMemory().getId()
                : conflict.getPrimaryMemory().getId())
            .resolvedAt(conflict.getResolvedAt())
            .description(conflict.getDescription())
            .build();
    }

    public void ignoreConflict(Long conflictId) {
        MemoryConflict conflict = memoryConflictRepository.findById(conflictId)
            .orElseThrow(() -> new ResourceNotFoundException("Conflict not found"));

        conflict.markIgnored();
        memoryConflictRepository.save(conflict);

        log.info("Conflict {} marked as ignored", conflictId);
    }

    @Transactional(readOnly = true)
    public ConflictDTO.ConflictStatistics getConflictStatistics(Long workspaceId) {
        Long totalConflicts = memoryConflictRepository.countByWorkspace(workspaceId);
        Long unresolvedConflicts = memoryConflictRepository.countUnresolvedByWorkspace(workspaceId);
        Long resolvedConflicts = totalConflicts - unresolvedConflicts;
        Float avgSimilarity = memoryConflictRepository.getAverageSimilarityByWorkspace(workspaceId)
            .orElse(0f);

        return ConflictDTO.ConflictStatistics.builder()
            .workspaceId(workspaceId)
            .totalConflicts(Math.toIntExact(totalConflicts))
            .unresolvedConflicts(Math.toIntExact(unresolvedConflicts))
            .resolvedConflicts(Math.toIntExact(resolvedConflicts))
            .averageConflictScore(avgSimilarity)
            .lastAnalysisTime(LocalDateTime.now())
            .build();
    }

    private MemoryConflict.ConflictType determineConflictType(Memory memory1, Memory memory2) {
        if (memory1.getContent().equals(memory2.getContent())) {
            return MemoryConflict.ConflictType.DIRECT_CONTRADICTION;
        }

        Float similarity = calculateSimilarity(memory1, memory2);
        if (similarity > 0.85f) {
            return MemoryConflict.ConflictType.SEMANTIC_SIMILARITY;
        }

        if (memory1.getExpiresAt() != null && memory2.getExpiresAt() != null) {
            return MemoryConflict.ConflictType.TEMPORAL_CONFLICT;
        }

        if (memory1.getStatus() == Memory.MemoryStatus.SUPERSEDED ||
            memory2.getStatus() == Memory.MemoryStatus.SUPERSEDED) {
            return MemoryConflict.ConflictType.CONTENT_SUPERSEDED;
        }

        return MemoryConflict.ConflictType.INCONSISTENT_FACTS;
    }

    private Float calculateSimilarity(Memory memory1, Memory memory2) {
        try {
            String hash1 = DigestUtils.sha256Hex(memory1.getContent());
            String hash2 = DigestUtils.sha256Hex(memory2.getContent());

            if (hash1.equals(hash2)) {
                return 1.0f;
            }

            int commonChars = 0;
            for (int i = 0; i < Math.min(hash1.length(), hash2.length()); i++) {
                if (hash1.charAt(i) == hash2.charAt(i)) {
                    commonChars++;
                }
            }

            return (float) commonChars / Math.max(hash1.length(), hash2.length());
        } catch (Exception e) {
            log.debug("Error calculating similarity", e);
            return 0.0f;
        }
    }

    private String generateConflictDescription(Memory memory1, Memory memory2,
                                              MemoryConflict.ConflictType conflictType) {
        return String.format("Conflict of type %s between memories %d and %d. " +
                "Memory1: %s... Memory2: %s...",
            conflictType.toString(),
            memory1.getId(),
            memory2.getId(),
            memory1.getContent().substring(0, Math.min(50, memory1.getContent().length())),
            memory2.getContent().substring(0, Math.min(50, memory2.getContent().length())));
    }

    private Memory applyResolutionStrategy(MemoryConflict conflict,
                                          MemoryConflict.ResolutionStrategy strategy) {
        Memory primaryMemory = conflict.getPrimaryMemory();
        Memory conflictingMemory = conflict.getConflictingMemory();

        switch (strategy) {
            case RETAIN_PRIMARY:
                conflictingMemory.setStatus(Memory.MemoryStatus.SUPERSEDED);
                memoryRepository.save(conflictingMemory);
                return primaryMemory;

            case RETAIN_CONFLICTING:
                primaryMemory.setStatus(Memory.MemoryStatus.SUPERSEDED);
                memoryRepository.save(primaryMemory);
                return conflictingMemory;

            case MARK_EXPIRED:
                primaryMemory.setExpiresAt(LocalDateTime.now());
                conflictingMemory.setExpiresAt(LocalDateTime.now());
                memoryRepository.saveAll(List.of(primaryMemory, conflictingMemory));
                return primaryMemory;

            case MERGE:
                String mergedContent = primaryMemory.getContent() + "\n---\n" + conflictingMemory.getContent();
                primaryMemory.setContent(mergedContent);
                conflictingMemory.setStatus(Memory.MemoryStatus.SUPERSEDED);
                memoryRepository.saveAll(List.of(primaryMemory, conflictingMemory));
                return primaryMemory;

            default:
                return primaryMemory;
        }
    }

    private ConflictDTO.ConflictResponse toConflictResponse(MemoryConflict conflict) {
        return ConflictDTO.ConflictResponse.builder()
            .id(conflict.getId())
            .primaryMemoryId(conflict.getPrimaryMemory().getId())
            .conflictingMemoryId(conflict.getConflictingMemory().getId())
            .conflictType(conflict.getConflictType().toString())
            .similarityScore(conflict.getSimilarityScore())
            .status(conflict.getStatus().toString())
            .resolutionStrategy(conflict.getResolutionStrategy() != null ?
                conflict.getResolutionStrategy().toString() : null)
            .detectedAt(conflict.getDetectedAt())
            .resolvedAt(conflict.getResolvedAt())
            .description(conflict.getDescription())
            .primaryContent(conflict.getPrimaryMemory().getContent())
            .conflictingContent(conflict.getConflictingMemory().getContent())
            .build();
    }

    private void publishConflictDetectedEvent(MemoryConflict conflict) {
        try {
            String eventKey = String.format("conflict-%d-%s", conflict.getId(), UUID.randomUUID());
            kafkaTemplate.send("memory-conflict-events", eventKey, Map.of(
                "eventType", "CONFLICT_DETECTED",
                "conflictId", conflict.getId(),
                "primaryMemoryId", conflict.getPrimaryMemory().getId(),
                "conflictingMemoryId", conflict.getConflictingMemory().getId(),
                "workspaceId", conflict.getWorkspaceId(),
                "conflictType", conflict.getConflictType().toString(),
                "similarityScore", conflict.getSimilarityScore(),
                "timestamp", System.currentTimeMillis()
            ));
            log.debug("Published conflict detected event for conflict: {}", conflict.getId());
        } catch (Exception e) {
            log.error("Failed to publish conflict detected event", e);
        }
    }

    private void publishConflictResolvedEvent(MemoryConflict conflict,
                                             MemoryConflict.ResolutionStrategy strategy) {
        try {
            String eventKey = String.format("conflict-resolved-%d-%s", conflict.getId(), UUID.randomUUID());
            kafkaTemplate.send("memory-conflict-events", eventKey, Map.of(
                "eventType", "CONFLICT_RESOLVED",
                "conflictId", conflict.getId(),
                "workspaceId", conflict.getWorkspaceId(),
                "strategy", strategy.toString(),
                "resolvedAt", System.currentTimeMillis()
            ));
            log.debug("Published conflict resolved event for conflict: {}", conflict.getId());
        } catch (Exception e) {
            log.error("Failed to publish conflict resolved event", e);
        }
    }
}
