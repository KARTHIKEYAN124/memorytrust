package com.memorytrust.core.service;

import com.memorytrust.core.dto.RepairDTO;
import com.memorytrust.core.entity.*;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Memory Repair Service orchestrates the detection and correction of corrupted memories.
 * Implements multiple repair strategies and manages approval workflows.
 * Provides complete audit trail and cascading dependency validation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MemoryRepairService {

    private final MemoryRepository memoryRepository;
    private final RepairJobRepository repairJobRepository;
    private final MemoryVersionRepository memoryVersionRepository;
    private final SecurityIncidentRepository securityIncidentRepository;
    private final MemoryTrustAssessmentRepository memoryTrustAssessmentRepository;
    private final KnowledgeGraphService knowledgeGraphService;
    private final ProvenanceService provenanceService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Main orchestration method for repairing a corrupted memory.
     * Initiates repair workflow including strategy selection and dependency validation.
     */
    public RepairJob repairCorruptedMemory(Long memoryId, String reason, String initiatedBy) {
        log.info("Initiating repair for memory: {} - Reason: {}", memoryId, reason);

        Memory memory = memoryRepository.findById(memoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found: " + memoryId));

        // Identify best repair candidates
        List<RepairCandidate> candidates = identifyRepairCandidates(memory);
        log.debug("Found {} repair candidates for memory: {}", candidates.size(), memoryId);

        if (candidates.isEmpty()) {
            log.warn("No repair candidates found for memory: {}", memoryId);
            throw new IllegalStateException("Unable to find repair strategy for memory: " + memoryId);
        }

        // Validate candidates against evidence
        List<RepairCandidate> validCandidates = candidates.stream()
            .filter(candidate -> validateRepairCandidate(memory, candidate))
            .collect(Collectors.toList());

        if (validCandidates.isEmpty()) {
            log.error("No valid repair candidates after validation for memory: {}", memoryId);
            throw new IllegalStateException("No valid repair candidates for memory: " + memoryId);
        }

        // Select best strategy
        RepairCandidate selectedCandidate = selectRepairStrategy(memory, validCandidates);
        log.info("Selected repair strategy: {} for memory: {}", selectedCandidate.strategy, memoryId);

        // Create repair job
        RepairJob repairJob = createRepairJob(memory, selectedCandidate, reason, initiatedBy);

        // Check if approval is required
        if (requiresApproval(repairJob)) {
            repairJob.setApprovalRequired(true);
            repairJob.markAsAwaitingApproval(null);
            log.info("Repair job {} requires approval", repairJob.getJobId());
        } else {
            repairJob.setStatus(RepairJob.RepairStatus.APPROVED);
            log.info("Repair job {} approved without manual review", repairJob.getJobId());
        }

        repairJob = repairJobRepository.save(repairJob);

        // Record provenance event
        provenanceService.recordRepairInitiation(memory, repairJob, initiatedBy);

        // Publish event for monitoring
        publishRepairEvent("repair.initiated", repairJob);

        return repairJob;
    }

    /**
     * Identifies potential repair candidates by analyzing memory history and related data.
     */
    @Transactional(readOnly = true)
    public List<RepairCandidate> identifyRepairCandidates(Memory memory) {
        log.debug("Identifying repair candidates for memory: {}", memory.getId());

        List<RepairCandidate> candidates = new ArrayList<>();

        try {
            // Strategy 1: Restore from previous version
            List<MemoryVersion> versions = memoryVersionRepository.findByMemory(memory);
            if (!versions.isEmpty()) {
                MemoryVersion previousVersion = versions.stream()
                    .filter(v -> !v.getIsCurrentVersion())
                    .max(Comparator.comparing(MemoryVersion::getVersionNumber))
                    .orElse(null);

                if (previousVersion != null) {
                    RepairCandidate candidate = new RepairCandidate();
                    candidate.strategy = RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION;
                    candidate.correctedContent = previousVersion.getContent();
                    candidate.confidence = 0.9f;
                    candidate.reasoning = "Restore from verified previous version " + previousVersion.getVersionNumber();
                    candidates.add(candidate);
                    log.debug("Added RESTORE_PREVIOUS_VERSION candidate");
                }
            }

            // Strategy 2: Quarantine if unable to verify
            RepairCandidate quarantineCandidate = new RepairCandidate();
            quarantineCandidate.strategy = RepairJob.RepairStrategy.QUARANTINE_AFFECTED;
            quarantineCandidate.correctedContent = memory.getContent();
            quarantineCandidate.confidence = 0.5f;
            quarantineCandidate.reasoning = "Quarantine for manual review";
            candidates.add(quarantineCandidate);
            log.debug("Added QUARANTINE_AFFECTED candidate");

            // Strategy 3: Recalculate trust score if assessment available
            List<MemoryTrustAssessment> assessments = memoryTrustAssessmentRepository.findByMemoryIdOrderByCreatedDesc(memory.getId());
            if (!assessments.isEmpty()) {
                RepairCandidate recalculateCandidate = new RepairCandidate();
                recalculateCandidate.strategy = RepairJob.RepairStrategy.RECALCULATE_TRUST;
                recalculateCandidate.correctedContent = memory.getContent();
                recalculateCandidate.confidence = 0.7f;
                recalculateCandidate.reasoning = "Recalculate trust score based on latest assessments";
                candidates.add(recalculateCandidate);
                log.debug("Added RECALCULATE_TRUST candidate");
            }

            log.info("Identified {} repair candidates for memory: {}", candidates.size(), memory.getId());
        } catch (Exception e) {
            log.error("Error identifying repair candidates for memory: {}", memory.getId(), e);
        }

        return candidates;
    }

    /**
     * Validates repair candidate against available evidence and consistency checks.
     */
    @Transactional(readOnly = true)
    private boolean validateRepairCandidate(Memory memory, RepairCandidate candidate) {
        log.debug("Validating repair candidate {} for memory: {}", candidate.strategy, memory.getId());

        try {
            // Basic validation
            if (candidate.correctedContent == null || candidate.correctedContent.isEmpty()) {
                log.warn("Repair candidate has empty content");
                return false;
            }

            // Check if corrected content matches original
            String correctedHash = DigestUtils.sha256Hex(candidate.correctedContent);
            if (correctedHash.equals(memory.getContentHash())) {
                log.warn("Repair candidate produces same hash as corrupted memory");
                return false;
            }

            // Strategy-specific validation
            if (candidate.strategy == RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION) {
                List<MemoryVersion> versions = memoryVersionRepository.findByMemory(memory);
                boolean validVersion = versions.stream()
                    .anyMatch(v -> v.getContent().equals(candidate.correctedContent));
                if (!validVersion) {
                    log.warn("Repair candidate does not match any verified version");
                    return false;
                }
            }

            log.debug("Repair candidate {} validated successfully for memory: {}", candidate.strategy, memory.getId());
            return true;
        } catch (Exception e) {
            log.error("Error validating repair candidate for memory: {}", memory.getId(), e);
            return false;
        }
    }

    /**
     * Selects the best repair strategy based on confidence and evidence quality.
     */
    private RepairCandidate selectRepairStrategy(Memory memory, List<RepairCandidate> validCandidates) {
        log.debug("Selecting repair strategy for memory: {} from {} candidates", memory.getId(), validCandidates.size());

        // Sort by confidence (descending) and select highest confidence
        RepairCandidate selected = validCandidates.stream()
            .max(Comparator.comparingDouble(c -> c.confidence))
            .orElseThrow(() -> new IllegalStateException("No valid candidates available"));

        log.info("Selected repair strategy: {} with confidence: {} for memory: {}",
            selected.strategy, selected.confidence, memory.getId());

        return selected;
    }

    /**
     * Applies the repair correction to memory and creates version record.
     */
    @Transactional
    public void applyRepairCorrection(RepairJob repairJob, String executedBy) {
        log.info("Applying repair correction for job: {}", repairJob.getJobId());

        try {
            Memory memory = repairJob.getMemory();

            // Create version backup
            MemoryVersion backupVersion = MemoryVersion.createForUpdate(
                memory,
                repairJob.getProposedCorrection(),
                repairJob.getProposedHash(),
                memory.getContent(),
                memory.getContentHash(),
                "Repair via job: " + repairJob.getJobId(),
                executedBy,
                Math.toIntExact(memoryVersionRepository.findMaxVersionNumberForMemory(memory.getId()) + 1)
            );
            backupVersion.setChangeType(MemoryVersion.ChangeType.REPAIR);
            memoryVersionRepository.save(backupVersion);

            // Apply correction
            memory.setContent(repairJob.getProposedCorrection());
            memory.setContentHash(repairJob.getProposedHash());
            memory.setStatus(Memory.MemoryStatus.ACTIVE);
            memoryRepository.save(memory);

            // Link repair job to version
            repairJob.setRelatedVersion(backupVersion);
            repairJob.setExecutedBy(executedBy);
            repairJob.markAsCompleted();
            repairJobRepository.save(repairJob);

            // Record provenance
            provenanceService.recordRepairApplied(memory, repairJob, executedBy);

            log.info("Repair correction applied successfully for memory: {} via job: {}", memory.getId(), repairJob.getJobId());
        } catch (Exception e) {
            log.error("Error applying repair correction for job: {}", repairJob.getJobId(), e);
            repairJob.markAsFailed("Error during correction application: " + e.getMessage());
            repairJobRepository.save(repairJob);
            throw new RuntimeException("Repair application failed", e);
        }
    }

    /**
     * Revalidates all dependencies of a repaired memory and cascades updates as needed.
     */
    @Transactional
    public int revalidateDependencies(Long memoryId) {
        log.info("Revalidating dependencies for memory: {}", memoryId);

        int revalidatedCount = 0;

        try {
            Memory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Memory not found: " + memoryId));

            // Get all dependent memories
            Set<Long> dependentIds = knowledgeGraphService.trackDependencies(memory);
            log.debug("Found {} dependent memories for memory: {}", dependentIds.size(), memoryId);

            for (Long dependentId : dependentIds) {
                Optional<Memory> dependent = memoryRepository.findById(dependentId);
                if (dependent.isEmpty()) {
                    continue;
                }

                Memory depMemory = dependent.get();

                // Revalidate if currently CONTESTED
                if (depMemory.getStatus() == Memory.MemoryStatus.CONTESTED) {
                    depMemory.setStatus(Memory.MemoryStatus.ACTIVE);
                    memoryRepository.save(depMemory);
                    revalidatedCount++;
                    log.debug("Revalidated dependent memory: {}", dependentId);
                }
            }

            log.info("Revalidated {} dependent memories for memory: {}", revalidatedCount, memoryId);
        } catch (Exception e) {
            log.error("Error revalidating dependencies for memory: {}", memoryId, e);
        }

        return revalidatedCount;
    }

    /**
     * Records complete repair history and audit trail.
     */
    @Transactional
    public void recordRepairHistory(RepairJob repairJob) {
        log.debug("Recording repair history for job: {}", repairJob.getJobId());

        try {
            Memory memory = repairJob.getMemory();

            // Store repair details in memory metadata
            if (memory.getMetadata() == null) {
                memory.setMetadata(new HashMap<>());
            }

            String historyKey = "repair_history_" + repairJob.getId();
            String historyValue = String.format(
                "strategy=%s,status=%s,initiatedAt=%s,completedAt=%s,initiatedBy=%s",
                repairJob.getStrategy(),
                repairJob.getStatus(),
                repairJob.getCreatedAt(),
                repairJob.getCompletedAt(),
                repairJob.getInitiatedBy()
            );
            memory.setMetadata(historyKey, historyValue);
            memoryRepository.save(memory);

            log.info("Repair history recorded for job: {}", repairJob.getJobId());
        } catch (Exception e) {
            log.error("Error recording repair history for job: {}", repairJob.getJobId(), e);
        }
    }

    /**
     * Approves a pending repair job.
     */
    @Transactional
    public RepairJob approveRepair(Long jobId, String approverId, String notes) {
        log.info("Approving repair job: {} by user: {}", jobId, approverId);

        RepairJob repairJob = repairJobRepository.findById(jobId)
            .orElseThrow(() -> new ResourceNotFoundException("Repair job not found: " + jobId));

        if (!repairJob.isAwaitingApproval()) {
            throw new IllegalStateException("Repair job is not awaiting approval: " + jobId);
        }

        repairJob.approve(approverId, notes);
        repairJob.setStatus(RepairJob.RepairStatus.APPROVED);
        repairJob = repairJobRepository.save(repairJob);

        provenanceService.recordRepairApproval(repairJob.getMemory(), repairJob, approverId);
        publishRepairEvent("repair.approved", repairJob);

        log.info("Repair job {} approved successfully", jobId);
        return repairJob;
    }

    /**
     * Rejects a pending repair job.
     */
    @Transactional
    public RepairJob rejectRepair(Long jobId, String rejecterId, String reason) {
        log.info("Rejecting repair job: {} by user: {}", jobId, rejecterId);

        RepairJob repairJob = repairJobRepository.findById(jobId)
            .orElseThrow(() -> new ResourceNotFoundException("Repair job not found: " + jobId));

        if (!repairJob.isAwaitingApproval()) {
            throw new IllegalStateException("Repair job is not awaiting approval: " + jobId);
        }

        repairJob.reject(rejecterId, reason);
        repairJob = repairJobRepository.save(repairJob);

        publishRepairEvent("repair.rejected", repairJob);

        log.info("Repair job {} rejected", jobId);
        return repairJob;
    }

    /**
     * Executes approved repair jobs.
     */
    @Transactional
    public RepairJob executeApprovedRepair(Long jobId, String executedBy) {
        log.info("Executing approved repair job: {} by user: {}", jobId, executedBy);

        RepairJob repairJob = repairJobRepository.findById(jobId)
            .orElseThrow(() -> new ResourceNotFoundException("Repair job not found: " + jobId));

        if (!repairJob.isApproved()) {
            throw new IllegalStateException("Repair job is not approved: " + jobId);
        }

        repairJob.markAsInProgress(executedBy);
        repairJobRepository.save(repairJob);

        try {
            applyRepairCorrection(repairJob, executedBy);
            int dependenciesRevalidated = revalidateDependencies(repairJob.getMemory().getId());
            repairJob.setDependenciesRevalidatedCount((long) dependenciesRevalidated);
            recordRepairHistory(repairJob);

            publishRepairEvent("repair.completed", repairJob);
            log.info("Repair job {} executed successfully", jobId);
        } catch (Exception e) {
            log.error("Error executing repair job: {}", jobId, e);
            repairJob.markAsFailed(e.getMessage());
            repairJobRepository.save(repairJob);
            publishRepairEvent("repair.failed", repairJob);
            throw new RuntimeException("Repair execution failed", e);
        }

        return repairJob;
    }

    /**
     * Determines if a repair job requires approval based on severity and scope.
     */
    private boolean requiresApproval(RepairJob repairJob) {
        Memory memory = repairJob.getMemory();

        // Require approval for critical memories
        if (memory.getCategory() == Memory.MemoryCategory.CRITICAL ||
            memory.getTrustLevel() == Memory.MemoryTrustLevel.CRITICAL) {
            return true;
        }

        // Require approval for certain strategies
        if (repairJob.getStrategy() == RepairJob.RepairStrategy.MERGE_DUPLICATES ||
            repairJob.getStrategy() == RepairJob.RepairStrategy.SPLIT_MERGED_MEMORIES) {
            return true;
        }

        return false;
    }

    /**
     * Helper to create a RepairJob entity.
     */
    private RepairJob createRepairJob(Memory memory, RepairCandidate candidate, String reason, String initiatedBy) {
        RepairJob job = new RepairJob();
        job.setJobId(UUID.randomUUID().toString());
        job.setMemory(memory);
        job.setWorkspace(memory.getWorkspace());
        job.setStatus(RepairJob.RepairStatus.PENDING);
        job.setStrategy(candidate.strategy);
        job.setOriginalContent(memory.getContent());
        job.setOriginalContentHash(memory.getContentHash());
        job.setProposedCorrection(candidate.correctedContent);
        job.setProposedHash(DigestUtils.sha256Hex(candidate.correctedContent));
        job.setReasoning(candidate.reasoning);
        job.setRepairDetails(reason);
        job.setInitiatedBy(initiatedBy);

        return job;
    }

    /**
     * Publishes repair events to Kafka for monitoring and alerting.
     */
    private void publishRepairEvent(String eventType, RepairJob repairJob) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", eventType);
            event.put("jobId", repairJob.getJobId());
            event.put("memoryId", repairJob.getMemory().getId());
            event.put("strategy", repairJob.getStrategy());
            event.put("timestamp", LocalDateTime.now());
            event.put("initiatedBy", repairJob.getInitiatedBy());

            kafkaTemplate.send("repair-events", repairJob.getJobId(), event);
            log.debug("Published repair event: {} for job: {}", eventType, repairJob.getJobId());
        } catch (Exception e) {
            log.error("Error publishing repair event: {}", eventType, e);
        }
    }

    /**
     * Inner class for repair candidate representation.
     */
    public static class RepairCandidate {
        public RepairJob.RepairStrategy strategy;
        public String correctedContent;
        public Float confidence;
        public String reasoning;
    }
}
