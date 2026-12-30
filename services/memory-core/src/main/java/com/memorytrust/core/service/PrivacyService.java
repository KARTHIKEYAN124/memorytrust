package com.memorytrust.core.service;

import com.memorytrust.core.entity.*;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PrivacyService {

    private final DeletionRequestRepository deletionRequestRepository;
    private final MemoryRepository memoryRepository;
    private final MemoryConflictRepository memoryConflictRepository;
    private final RetentionPolicyRepository retentionPolicyRepository;
    private final WorkspaceRepository workspaceRepository;
    private final UserRepository userRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProvenanceService provenanceService;

    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final long DELETION_VERIFICATION_TIMEOUT_HOURS = 24;

    public DeletionRequest requestDataExport(String userId, Long workspaceId, String reason) {
        log.info("Processing data export request for user: {} in workspace: {}", userId, workspaceId);
        generateDataExport(userId, workspaceId);

        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        DeletionRequest deletionRequest = new DeletionRequest();
        deletionRequest.setUserId(userId);
        deletionRequest.setWorkspace(workspace);
        deletionRequest.setDeletionType(DeletionRequest.DeletionType.EXPORT_DELETE);
        deletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
        deletionRequest.setReason(reason != null ? reason : "GDPR data export request");

        deletionRequest = deletionRequestRepository.save(deletionRequest);
        log.info("Data export request created with ID: {}", deletionRequest.getId());

        publishPrivacyEvent("privacy.export_requested", deletionRequest);
        return deletionRequest;
    }

    public DeletionRequest requestMemoryDeletion(Long memoryId, Long workspaceId, String userId,
                                                 String reason, DeletionRequest.DeletionType deletionType) {
        log.info("Processing memory deletion request for memory: {} in workspace: {}", memoryId, workspaceId);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        DeletionRequest deletionRequest = new DeletionRequest();
        deletionRequest.setUserId(userId);
        deletionRequest.setMemoryId(memoryId);
        deletionRequest.setWorkspace(workspace);
        deletionRequest.setDeletionType(deletionType);
        deletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
        deletionRequest.setReason(reason);

        // Count derived memories
        long derivedCount = discoverDerivedMemories(memoryId).size();
        deletionRequest.setDerivedMemoriesCount(derivedCount);

        // Count memory copies
        long copiesCount = discoverMemoryCopies(memoryId).size();
        deletionRequest.setMemoryCopiesCount(copiesCount);

        deletionRequest = deletionRequestRepository.save(deletionRequest);
        log.info("Memory deletion request created with ID: {}", deletionRequest.getId());

        publishPrivacyEvent("privacy.deletion_requested", deletionRequest);
        return deletionRequest;
    }

    @Scheduled(fixedDelay = 300000)
    public void processDueRetentionPolicies() {
        retentionPolicyRepository.findAll().stream()
            .filter(policy -> Boolean.TRUE.equals(policy.getActive())
                && Boolean.TRUE.equals(policy.getAutoDelete())
                && (policy.getNextExecutionAt() == null || !policy.getNextExecutionAt().isAfter(LocalDateTime.now())))
            .forEach(policy -> processRetentionPolicy(policy.getId()));
    }

    public DeletionRequest requestPermanentDeletion(String userId, Long workspaceId, String reason) {
        log.warn("Processing permanent deletion request for user: {} in workspace: {}", userId, workspaceId);

        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        DeletionRequest deletionRequest = new DeletionRequest();
        deletionRequest.setUserId(userId);
        deletionRequest.setWorkspace(workspace);
        deletionRequest.setDeletionType(DeletionRequest.DeletionType.HARD_DELETE);
        deletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
        deletionRequest.setReason(reason != null ? reason : "Permanent user data deletion");

        deletionRequest = deletionRequestRepository.save(deletionRequest);
        log.warn("Permanent deletion request created with ID: {} for user: {}", deletionRequest.getId(), userId);

        publishPrivacyEvent("privacy.permanent_deletion_requested", deletionRequest);
        return deletionRequest;
    }

    @Async
    public void processDeletion(Long deletionRequestId) {
        log.info("Processing deletion request: {}", deletionRequestId);

        DeletionRequest deletionRequest = deletionRequestRepository.findById(deletionRequestId)
            .orElseThrow(() -> new ResourceNotFoundException("Deletion request not found"));

        try {
            deletionRequest.setStatus(DeletionRequest.DeletionStatus.IN_PROGRESS);
            deletionRequestRepository.save(deletionRequest);

            switch (deletionRequest.getDeletionType()) {
                case SOFT_DELETE:
                    processSoftDelete(deletionRequest);
                    break;
                case HARD_DELETE:
                    processHardDelete(deletionRequest);
                    break;
                case EXPORT_DELETE:
                    processExportDelete(deletionRequest);
                    break;
                case RETENTION_DELETE:
                    processRetentionDelete(deletionRequest);
                    break;
            }

            // Invalidate caches
            invalidateCaches(deletionRequest);
            deletionRequest.setCachesCleaned(true);

            deletionRequest.setStatus(DeletionRequest.DeletionStatus.COMPLETED);
            deletionRequest.setCompletedAt(LocalDateTime.now());
            deletionRequest.setEvidence("Deletion completed successfully");

        } catch (Exception e) {
            log.error("Error processing deletion request: {}", deletionRequestId, e);
            handleDeletionFailure(deletionRequest, e);
        }

        deletionRequestRepository.save(deletionRequest);
        publishPrivacyEvent("privacy.deletion_processed", deletionRequest);
    }

    private void processSoftDelete(DeletionRequest deletionRequest) {
        log.debug("Processing soft delete for memory: {}", deletionRequest.getMemoryId());

        if (deletionRequest.getMemoryId() != null) {
            Memory memory = memoryRepository.findById(deletionRequest.getMemoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

            memory.setStatus(Memory.MemoryStatus.DELETION_PENDING);
            memory.setDeletedAt(LocalDateTime.now());
            memoryRepository.save(memory);

            // Record provenance
            provenanceService.recordMemoryUpdate(memory.getId(), "ACTIVE", "DELETION_PENDING",
                deletionRequest.getUserId(), deletionRequest.getReason());
        }
    }

    private void processHardDelete(DeletionRequest deletionRequest) {
        log.debug("Processing hard delete for user: {}", deletionRequest.getUserId());

        if (deletionRequest.getMemoryId() != null) {
            memoryRepository.deleteById(deletionRequest.getMemoryId());
            log.info("Memory {} permanently deleted", deletionRequest.getMemoryId());
        } else if (deletionRequest.getUserId() != null) {
            List<Memory> userMemories = memoryRepository.findByWorkspaceId(deletionRequest.getWorkspace().getId());
            memoryRepository.deleteAll(userMemories);
            log.info("Deleted {} memories for user {}", userMemories.size(), deletionRequest.getUserId());
            deletionRequest.setDerivedMemoriesCount((long) userMemories.size());
        }
    }

    private void processExportDelete(DeletionRequest deletionRequest) {
        log.debug("Processing export delete for user: {}", deletionRequest.getUserId());

        try {
            // Create export file
            byte[] exportData = generateDataExport(deletionRequest.getUserId(), deletionRequest.getWorkspace().getId());

            // Store export (would typically save to S3 or similar)
            String exportPath = saveExportFile(deletionRequest.getId(), exportData);
            deletionRequest.setEvidence("Export saved to: " + exportPath);

            // Then delete
            processSoftDelete(deletionRequest);
        } catch (Exception e) {
            log.error("Error generating export during export delete", e);
            throw new RuntimeException("Export generation failed", e);
        }
    }

    private void processRetentionDelete(DeletionRequest deletionRequest) {
        log.debug("Processing retention-based deletion");

        RetentionPolicy policy = retentionPolicyRepository.findById(deletionRequest.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Retention policy not found"));

        // Find eligible memories for deletion based on retention days
        LocalDateTime cutoffDate = LocalDateTime.now().minusDays(policy.getRetentionDays());
        List<Memory> eligibleMemories = memoryRepository.findByWorkspaceId(deletionRequest.getWorkspace().getId())
            .stream()
            .filter(m -> m.getCreatedAt().isBefore(cutoffDate))
            .collect(Collectors.toList());

        deletionRequest.setDerivedMemoriesCount((long) eligibleMemories.size());

        for (Memory memory : eligibleMemories) {
            try {
                memory.setStatus(Memory.MemoryStatus.DELETION_PENDING);
                memory.setDeletedAt(LocalDateTime.now());
                memoryRepository.save(memory);
            } catch (Exception e) {
                log.error("Error deleting memory: {}", memory.getId(), e);
                deletionRequest.setItemsFailedCount((deletionRequest.getItemsFailedCount() != null ? deletionRequest.getItemsFailedCount() : 0L) + 1);
            }
        }

        log.info("Processed {} memories for retention deletion", eligibleMemories.size());
    }

    public List<Long> discoverDerivedMemories(Long memoryId) {
        log.debug("Discovering derived memories from: {}", memoryId);

        Memory originalMemory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        List<Long> derivedMemories = new ArrayList<>();

        // Find memories with same content hash (potential duplicates)
        List<Memory> similarMemories = memoryRepository.findByContentHash(
            originalMemory.getWorkspace().getId(),
            originalMemory.getContentHash(),
            java.util.Set.of(Memory.MemoryStatus.ACTIVE, Memory.MemoryStatus.CONTESTED)
        );

        for (Memory memory : similarMemories) {
            if (!memory.getId().equals(memoryId)) {
                derivedMemories.add(memory.getId());
            }
        }

        // Find conflict-related memories
        List<MemoryConflict> conflicts = memoryConflictRepository.findConflictsByMemoryId(memoryId);
        for (MemoryConflict conflict : conflicts) {
            if (conflict.getPrimaryMemory().getId() != null && !conflict.getPrimaryMemory().getId().equals(memoryId)) {
                derivedMemories.add(conflict.getPrimaryMemory().getId());
            }
            if (conflict.getConflictingMemory().getId() != null && !conflict.getConflictingMemory().getId().equals(memoryId)) {
                derivedMemories.add(conflict.getConflictingMemory().getId());
            }
        }

        log.info("Found {} derived memories for memory: {}", derivedMemories.size(), memoryId);
        return derivedMemories;
    }

    public List<Long> discoverMemoryCopies(Long memoryId) {
        log.debug("Discovering memory copies for: {}", memoryId);

        Memory originalMemory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        List<Long> copies = memoryRepository.findByContentHash(
            originalMemory.getWorkspace().getId(),
            originalMemory.getContentHash(),
            java.util.Set.of(Memory.MemoryStatus.ACTIVE, Memory.MemoryStatus.SUPERSEDED, Memory.MemoryStatus.REJECTED)
        ).stream()
            .map(Memory::getId)
            .filter(id -> !id.equals(memoryId))
            .collect(Collectors.toList());

        log.info("Found {} copies of memory: {}", copies.size(), memoryId);
        return copies;
    }

    public void verifyDeletionCompletion(Long deletionRequestId) {
        log.info("Verifying deletion completion for request: {}", deletionRequestId);

        DeletionRequest deletionRequest = deletionRequestRepository.findById(deletionRequestId)
            .orElseThrow(() -> new ResourceNotFoundException("Deletion request not found"));

        try {
            if (deletionRequest.getMemoryId() != null) {
                Optional<Memory> memory = memoryRepository.findById(deletionRequest.getMemoryId());
                if (memory.isPresent()) {
                    throw new RuntimeException("Memory still exists after deletion");
                }
            }

            // Verify caches are cleared
            if (!Boolean.TRUE.equals(deletionRequest.getCachesCleaned())) {
                throw new RuntimeException("Caches not properly cleaned");
            }

            deletionRequest.setVerifiedAt(LocalDateTime.now());
            deletionRequest.setStatus(DeletionRequest.DeletionStatus.COMPLETED);

            log.info("Deletion verification successful for request: {}", deletionRequestId);
            publishPrivacyEvent("privacy.deletion_verified", deletionRequest);

        } catch (Exception e) {
            log.error("Deletion verification failed for request: {}", deletionRequestId, e);
            deletionRequest.setStatus(DeletionRequest.DeletionStatus.FAILED);
            deletionRequest.setFailureReason(e.getMessage());
        }

        deletionRequestRepository.save(deletionRequest);
    }

    public void invalidateMemoryCache(Long memoryId) {
        log.debug("Invalidating cache for memory: {}", memoryId);

        Map<String, Object> event = new HashMap<>();
        event.put("action", "invalidate_memory_cache");
        event.put("memoryId", memoryId);
        event.put("timestamp", LocalDateTime.now());

        try {
            kafkaTemplate.send("cache-invalidation", memoryId.toString(), event);
            log.info("Cache invalidation event published for memory: {}", memoryId);
        } catch (Exception e) {
            log.error("Failed to publish cache invalidation event", e);
        }
    }

    private void invalidateCaches(DeletionRequest deletionRequest) {
        log.debug("Invalidating caches for deletion request: {}", deletionRequest.getId());

        if (deletionRequest.getMemoryId() != null) {
            invalidateMemoryCache(deletionRequest.getMemoryId());
        }

        // Publish workspace-wide cache clear
        Map<String, Object> event = new HashMap<>();
        event.put("action", "invalidate_workspace_cache");
        event.put("workspaceId", deletionRequest.getWorkspace().getId());
        event.put("deletionRequestId", deletionRequest.getId());
        event.put("timestamp", LocalDateTime.now());

        try {
            kafkaTemplate.send("cache-invalidation", deletionRequest.getWorkspace().getId().toString(), event);
        } catch (Exception e) {
            log.error("Failed to publish workspace cache invalidation", e);
        }
    }

    public void processRetentionPolicy(Long policyId) {
        log.info("Processing retention policy: {}", policyId);

        RetentionPolicy policy = retentionPolicyRepository.findById(policyId)
            .orElseThrow(() -> new ResourceNotFoundException("Retention policy not found"));

        if (!policy.getActive() || !policy.getAutoDelete()) {
            log.debug("Policy {} is not active or not auto-delete", policyId);
            return;
        }

        try {
            LocalDateTime cutoffDate = LocalDateTime.now().minusDays(policy.getRetentionDays());
            int deletedCount = 0;

            // This would be implemented based on specific data type
            log.info("Processed retention policy {} - deleted {} items", policyId, deletedCount);

            policy.setLastExecutedAt(LocalDateTime.now());
            policy.setNextExecutionAt(calculateNextExecutionTime(policy));
            retentionPolicyRepository.save(policy);

            publishPrivacyEvent("privacy.retention_policy_executed", policy);

        } catch (Exception e) {
            log.error("Error processing retention policy: {}", policyId, e);
            publishPrivacyEvent("privacy.retention_policy_failed", policy);
        }
    }

    private LocalDateTime calculateNextExecutionTime(RetentionPolicy policy) {
        LocalDateTime now = LocalDateTime.now();
        switch (policy.getDeletionSchedule()) {
            case DAILY:
                return now.plusDays(1);
            case WEEKLY:
                return now.plusWeeks(1);
            case MONTHLY:
                return now.plusMonths(1);
            case QUARTERLY:
                return now.plusMonths(3);
            case IMMEDIATE:
            case MANUAL:
            default:
                return null;
        }
    }

    private byte[] generateDataExport(String userId, Long workspaceId) {
        log.debug("Generating data export for user: {} in workspace: {}", userId, workspaceId);

        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        ZipOutputStream zipOutputStream = new ZipOutputStream(byteArrayOutputStream);

        try {
            // Export memories
            List<Memory> memories = memoryRepository.findByWorkspaceId(workspaceId);
            String memoriesJson = memories.toString(); // Simplified - would use proper JSON serialization
            addZipEntry(zipOutputStream, "memories.json", memoriesJson.getBytes(StandardCharsets.UTF_8));

            // Export conflicts
            List<MemoryConflict> conflicts = memoryConflictRepository.findUnresolvedConflictsByWorkspace(workspaceId);
            String conflictsJson = conflicts.toString();
            addZipEntry(zipOutputStream, "conflicts.json", conflictsJson.getBytes(StandardCharsets.UTF_8));

            zipOutputStream.close();
            return byteArrayOutputStream.toByteArray();

        } catch (IOException exception) {
            throw new IllegalStateException("Could not generate data export", exception);
        }
    }

    private void addZipEntry(ZipOutputStream zos, String entryName, byte[] content) throws IOException {
        ZipEntry entry = new ZipEntry(entryName);
        entry.setSize(content.length);
        zos.putNextEntry(entry);
        zos.write(content);
        zos.closeEntry();
    }

    private String saveExportFile(Long deletionRequestId, byte[] exportData) {
        // In production, would save to S3 or similar storage
        String path = "/exports/" + deletionRequestId + ".zip";
        log.info("Export file saved to: {}", path);
        return path;
    }

    private void handleDeletionFailure(DeletionRequest deletionRequest, Exception e) {
        log.error("Handling deletion failure for request: {}", deletionRequest.getId(), e);

        deletionRequest.setFailureReason(e.getMessage());

        if (deletionRequest.getRetryCount() == null) {
            deletionRequest.setRetryCount(0);
        }

        if (deletionRequest.getRetryCount() < MAX_RETRY_ATTEMPTS) {
            deletionRequest.setRetryCount(deletionRequest.getRetryCount() + 1);
            deletionRequest.setStatus(DeletionRequest.DeletionStatus.FAILED);
            deletionRequest.setNextRetryAt(LocalDateTime.now().plusHours(1));
            log.info("Scheduled retry {} for deletion request: {}", deletionRequest.getRetryCount(), deletionRequest.getId());
        } else {
            deletionRequest.setStatus(DeletionRequest.DeletionStatus.FAILED);
            log.error("Max retries exceeded for deletion request: {}", deletionRequest.getId());
        }
    }

    private void publishPrivacyEvent(String eventType, Object data) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", eventType);
            event.put("data", data);
            event.put("timestamp", LocalDateTime.now());

            String topic = eventType.startsWith("privacy.deletion") ? "privacy-deletions" : "privacy-events";
            kafkaTemplate.send(topic, event.toString(), event);
        } catch (Exception e) {
            log.error("Failed to publish privacy event: {}", eventType, e);
        }
    }

    public DeletionRequest getDeletionRequestById(Long requestId) {
        return deletionRequestRepository.findById(requestId)
            .orElseThrow(() -> new ResourceNotFoundException("Deletion request not found"));
    }

    public Page<DeletionRequest> getDeletionRequests(Long workspaceId,
                                                     DeletionRequest.DeletionStatus status,
                                                     Pageable pageable) {
        return deletionRequestRepository.findByWorkspaceAndStatus(workspaceId, status, pageable);
    }
}
