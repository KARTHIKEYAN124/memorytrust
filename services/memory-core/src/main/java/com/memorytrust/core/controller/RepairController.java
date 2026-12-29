package com.memorytrust.core.controller;

import com.memorytrust.core.dto.RepairDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.RepairJob;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.RepairJobRepository;
import com.memorytrust.core.service.MemoryRepairService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * REST Controller for memory repair operations.
 * Provides endpoints for initiating repairs, managing approvals, and tracking repair history.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/repairs")
@RequiredArgsConstructor
public class RepairController {

    private final MemoryRepairService memoryRepairService;
    private final RepairJobRepository repairJobRepository;
    private final MemoryRepository memoryRepository;

    /**
     * Initiates a repair job for a corrupted memory.
     * POST /api/v1/repairs
     */
    @PostMapping
    public ResponseEntity<RepairDTO.RepairResponse> initiateRepair(
            @Valid @RequestBody RepairDTO.RepairRequest request,
            @RequestParam String userId) {
        log.info("Initiating repair for memory: {} by user: {}", request.memoryId, userId);

        try {
            RepairJob repairJob = memoryRepairService.repairCorruptedMemory(
                request.memoryId,
                request.reason,
                userId
            );

            RepairDTO.RepairResponse response = mapRepairJobToResponse(repairJob);
            return new ResponseEntity<>(response, HttpStatus.CREATED);
        } catch (ResourceNotFoundException e) {
            log.error("Memory not found: {}", request.memoryId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error initiating repair for memory: {}", request.memoryId, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Retrieves repair job status and details.
     * GET /api/v1/repairs/{jobId}
     */
    @GetMapping("/{jobId}")
    public ResponseEntity<RepairDTO.RepairStatusResponse> getRepairStatus(
            @PathVariable String jobId) {
        log.debug("Fetching repair status for job: {}", jobId);

        try {
            RepairJob repairJob = repairJobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair job not found: " + jobId));

            RepairDTO.RepairStatusResponse response = RepairDTO.RepairStatusResponse.builder()
                .jobId(repairJob.getJobId())
                .memoryId(repairJob.getMemory().getId())
                .status(repairJob.getStatus().toString())
                .strategy(repairJob.getStrategy().toString())
                .approvalRequired(repairJob.requiresApproval())
                .approverId(repairJob.getApproverId())
                .approvalRequestedAt(repairJob.getApprovalRequestedAt())
                .approvalRespondedAt(repairJob.getApprovalRespondedAt())
                .approvalNotes(repairJob.getApprovalNotes())
                .completedAt(repairJob.getCompletedAt())
                .executionLog(repairJob.getExecutionLog())
                .build();

            return ResponseEntity.ok(response);
        } catch (ResourceNotFoundException e) {
            log.warn("Repair job not found: {}", jobId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Approves a pending repair job.
     * POST /api/v1/repairs/{jobId}/approve
     */
    @PostMapping("/{jobId}/approve")
    public ResponseEntity<RepairDTO.RepairResponse> approveRepair(
            @PathVariable Long jobId,
            @Valid @RequestBody RepairDTO.RepairApprovalRequest request) {
        log.info("Approving repair job: {} by user: {}", jobId, request.approverId);

        try {
            if (request.approved == null || !request.approved) {
                return rejectRepair(jobId, request);
            }

            RepairJob repairJob = memoryRepairService.approveRepair(jobId, request.approverId, request.notes);
            RepairDTO.RepairResponse response = mapRepairJobToResponse(repairJob);

            return ResponseEntity.ok(response);
        } catch (ResourceNotFoundException e) {
            log.error("Repair job not found: {}", jobId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (IllegalStateException e) {
            log.error("Invalid state for approval: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        } catch (Exception e) {
            log.error("Error approving repair job: {}", jobId, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Rejects a pending repair job.
     * POST /api/v1/repairs/{jobId}/reject
     */
    @PostMapping("/{jobId}/reject")
    public ResponseEntity<RepairDTO.RepairResponse> rejectRepair(
            @PathVariable Long jobId,
            @Valid @RequestBody RepairDTO.RepairApprovalRequest request) {
        log.info("Rejecting repair job: {} by user: {}", jobId, request.approverId);

        try {
            RepairJob repairJob = memoryRepairService.rejectRepair(jobId, request.approverId, request.reason);
            RepairDTO.RepairResponse response = mapRepairJobToResponse(repairJob);

            return ResponseEntity.ok(response);
        } catch (ResourceNotFoundException e) {
            log.error("Repair job not found: {}", jobId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (IllegalStateException e) {
            log.error("Invalid state for rejection: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        } catch (Exception e) {
            log.error("Error rejecting repair job: {}", jobId, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Executes an approved repair job.
     * POST /api/v1/repairs/{jobId}/execute
     */
    @PostMapping("/{jobId}/execute")
    public ResponseEntity<RepairDTO.RepairResponse> executeRepair(
            @PathVariable Long jobId,
            @RequestParam String userId) {
        log.info("Executing repair job: {} by user: {}", jobId, userId);

        try {
            RepairJob repairJob = memoryRepairService.executeApprovedRepair(jobId, userId);
            RepairDTO.RepairResponse response = mapRepairJobToResponse(repairJob);

            return ResponseEntity.ok(response);
        } catch (ResourceNotFoundException e) {
            log.error("Repair job not found: {}", jobId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (IllegalStateException e) {
            log.error("Repair job not approved: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        } catch (Exception e) {
            log.error("Error executing repair job: {}", jobId, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Lists pending repair jobs requiring approval.
     * GET /api/v1/repairs/pending
     */
    @GetMapping("/pending")
    public ResponseEntity<List<RepairDTO.RepairResponse>> listPendingRepairs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.debug("Fetching pending repairs (page: {}, size: {})", page, size);

        try {
            List<RepairJob> pendingJobs = repairJobRepository.findPendingRepairs(RepairJob.RepairStatus.AWAITING_APPROVAL);
            List<RepairDTO.RepairResponse> responses = pendingJobs.stream()
                .map(this::mapRepairJobToResponse)
                .collect(Collectors.toList());

            return ResponseEntity.ok(responses);
        } catch (Exception e) {
            log.error("Error fetching pending repairs", e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Retrieves repair history for a specific memory.
     * GET /api/v1/memories/{memoryId}/repair-history
     */
    @GetMapping("/memory/{memoryId}/history")
    public ResponseEntity<RepairDTO.MemoryRepairHistory> getMemoryRepairHistory(
            @PathVariable Long memoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.debug("Fetching repair history for memory: {}", memoryId);

        try {
            Memory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Memory not found: " + memoryId));

            Pageable pageable = PageRequest.of(page, size);
            Page<RepairJob> repairJobs = repairJobRepository.findByMemoryId(memoryId, pageable);

            List<RepairDTO.RepairHistoryEntry> entries = repairJobs.getContent().stream()
                .map(this::mapRepairJobToHistoryEntry)
                .collect(Collectors.toList());

            long completedCount = repairJobs.stream().filter(RepairJob::isCompleted).count();
            long failedCount = repairJobs.stream().filter(RepairJob::isFailed).count();
            long pendingCount = repairJobs.stream().filter(RepairJob::isPending).count();

            LocalDateTime lastRepairAt = repairJobs.stream()
                .map(RepairJob::getCompletedAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);

            RepairDTO.MemoryRepairHistory history = RepairDTO.MemoryRepairHistory.builder()
                .memoryId(memoryId)
                .externalId(memory.getExternalId())
                .totalRepairs((int) repairJobs.getTotalElements())
                .completedRepairs((int) completedCount)
                .failedRepairs((int) failedCount)
                .pendingRepairs((int) pendingCount)
                .lastRepairAt(lastRepairAt)
                .repairs(entries)
                .build();

            return ResponseEntity.ok(history);
        } catch (ResourceNotFoundException e) {
            log.warn("Memory not found: {}", memoryId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error fetching repair history for memory: {}", memoryId, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Lists all repairs by strategy in a workspace.
     * GET /api/v1/repairs/by-strategy/{strategy}
     */
    @GetMapping("/by-strategy/{strategy}")
    public ResponseEntity<Page<RepairDTO.RepairResponse>> listRepairsByStrategy(
            @PathVariable String strategy,
            @RequestParam Long workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.debug("Fetching repairs by strategy: {} for workspace: {}", strategy, workspaceId);

        try {
            RepairJob.RepairStrategy repairStrategy = RepairJob.RepairStrategy.valueOf(strategy.toUpperCase());
            Pageable pageable = PageRequest.of(page, size);

            Page<RepairDTO.RepairResponse> responses = repairJobRepository.findByWorkspaceAndStrategy(workspaceId, repairStrategy, pageable)
                .map(this::mapRepairJobToResponse);

            return ResponseEntity.ok(responses);
        } catch (IllegalArgumentException e) {
            log.error("Invalid repair strategy: {}", strategy);
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error fetching repairs by strategy: {}", strategy, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Retrieves repair statistics for a workspace.
     * GET /api/v1/repairs/stats/{workspaceId}
     */
    @GetMapping("/stats/{workspaceId}")
    public ResponseEntity<Map<String, Object>> getRepairStatistics(
            @PathVariable Long workspaceId) {
        log.debug("Fetching repair statistics for workspace: {}", workspaceId);

        try {
            Map<String, Object> stats = new HashMap<>();

            Long pendingCount = repairJobRepository.countByWorkspaceAndStatus(
                workspaceId, RepairJob.RepairStatus.PENDING
            );
            Long awaitingApprovalCount = repairJobRepository.countByWorkspaceAndStatus(
                workspaceId, RepairJob.RepairStatus.AWAITING_APPROVAL
            );
            Long completedCount = repairJobRepository.countByWorkspaceAndStatus(
                workspaceId, RepairJob.RepairStatus.COMPLETED
            );
            Long failedCount = repairJobRepository.countByWorkspaceAndStatus(
                workspaceId, RepairJob.RepairStatus.FAILED
            );

            stats.put("pending", pendingCount);
            stats.put("awaitingApproval", awaitingApprovalCount);
            stats.put("completed", completedCount);
            stats.put("failed", failedCount);
            stats.put("total", pendingCount + awaitingApprovalCount + completedCount + failedCount);

            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            log.error("Error fetching repair statistics for workspace: {}", workspaceId, e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Helper method to map RepairJob entity to response DTO.
     */
    private RepairDTO.RepairResponse mapRepairJobToResponse(RepairJob repairJob) {
        return RepairDTO.RepairResponse.builder()
            .id(repairJob.getId())
            .jobId(repairJob.getJobId())
            .memoryId(repairJob.getMemory().getId())
            .workspaceId(repairJob.getWorkspace().getId())
            .status(repairJob.getStatus().toString())
            .strategy(repairJob.getStrategy().toString())
            .originalContent(truncateContent(repairJob.getOriginalContent()))
            .proposedCorrection(truncateContent(repairJob.getProposedCorrection()))
            .reasoning(repairJob.getReasoning())
            .approvalRequired(repairJob.requiresApproval())
            .approverId(repairJob.getApproverId())
            .initiatedBy(repairJob.getInitiatedBy())
            .executedBy(repairJob.getExecutedBy())
            .createdAt(repairJob.getCreatedAt())
            .completedAt(repairJob.getCompletedAt())
            .dependenciesRevalidatedCount(repairJob.getDependenciesRevalidatedCount())
            .build();
    }

    /**
     * Helper method to map RepairJob to history entry DTO.
     */
    private RepairDTO.RepairHistoryEntry mapRepairJobToHistoryEntry(RepairJob repairJob) {
        return RepairDTO.RepairHistoryEntry.builder()
            .id(repairJob.getId())
            .jobId(repairJob.getJobId())
            .strategy(repairJob.getStrategy().toString())
            .status(repairJob.getStatus().toString())
            .createdAt(repairJob.getCreatedAt())
            .completedAt(repairJob.getCompletedAt())
            .initiatedBy(repairJob.getInitiatedBy())
            .executedBy(repairJob.getExecutedBy())
            .dependenciesRevalidatedCount(repairJob.getDependenciesRevalidatedCount())
            .build();
    }

    /**
     * Helper method to truncate long content for API responses.
     */
    private String truncateContent(String content) {
        if (content == null) return null;
        if (content.length() <= 100) return content;
        return content.substring(0, 100) + "...";
    }
}
