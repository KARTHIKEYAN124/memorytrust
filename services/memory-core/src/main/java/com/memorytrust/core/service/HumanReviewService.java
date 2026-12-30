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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class HumanReviewService {

    private final ReviewRequestRepository reviewRequestRepository;
    private final MemoryRepository memoryRepository;
    private final MemoryConflictRepository memoryConflictRepository;
    private final UserRepository userRepository;
    private final WorkspaceRepository workspaceRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProvenanceService provenanceService;

    private static final int MAX_REVIEWS_PER_REVIEWER = 20;
    private static final int ESCALATION_THRESHOLD = 2;

    public ReviewRequest createReviewRequest(Long itemId, ReviewRequest.ItemType itemType,
                                            Long workspaceId, String reason,
                                            ReviewRequest.Priority priority) {
        log.info("Creating review request for {} with ID: {} in workspace: {}", itemType, itemId, workspaceId);

        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        ReviewRequest reviewRequest = new ReviewRequest();
        reviewRequest.setItemId(itemId);
        reviewRequest.setItemType(itemType);
        reviewRequest.setWorkspace(workspace);
        reviewRequest.setReason(reason);
        reviewRequest.setPriority(priority);
        reviewRequest.setStatus(ReviewRequest.ReviewStatus.PENDING);
        reviewRequest.setEscalationCount(0);

        // Generate evidence summary based on item type
        String evidenceSummary = generateEvidenceSummary(itemId, itemType, workspace);
        reviewRequest.setEvidenceSummary(evidenceSummary);

        reviewRequest = reviewRequestRepository.save(reviewRequest);
        log.info("Review request created with ID: {}", reviewRequest.getId());

        publishReviewEvent("review.created", reviewRequest);
        return reviewRequest;
    }

    public ReviewRequest.Priority calculateReviewPriority(ReviewRequest request) {
        log.debug("Calculating review priority for request: {}", request.getId());

        int priorityScore = 0;

        // Factor 1: Time in queue (older = higher priority)
        LocalDateTime createdTime = request.getCreatedAt();
        long hoursInQueue = java.time.temporal.ChronoUnit.HOURS.between(createdTime, LocalDateTime.now());
        if (hoursInQueue > 48) priorityScore += 30;
        else if (hoursInQueue > 24) priorityScore += 20;
        else if (hoursInQueue > 12) priorityScore += 10;

        // Factor 2: Item type criticality
        switch (request.getItemType()) {
            case DELETION -> priorityScore += 40;
            case MEMORY -> priorityScore += 20;
            case CONFLICT -> priorityScore += 25;
            case REPAIR -> priorityScore += 15;
            case EXPORT -> priorityScore += 10;
        }

        // Factor 3: Current escalation count
        priorityScore += (request.getEscalationCount() != null ? request.getEscalationCount() : 0) * 15;

        // Factor 4: Existing manual priority
        switch (request.getPriority()) {
            case URGENT -> priorityScore += 50;
            case HIGH -> priorityScore += 30;
            case MEDIUM -> priorityScore += 10;
            case LOW -> priorityScore -= 10;
        }

        // Determine final priority
        if (priorityScore >= 100) return ReviewRequest.Priority.URGENT;
        if (priorityScore >= 60) return ReviewRequest.Priority.HIGH;
        if (priorityScore >= 30) return ReviewRequest.Priority.MEDIUM;
        return ReviewRequest.Priority.LOW;
    }

    public ReviewRequest assignReviewer(Long reviewRequestId, Long reviewerId) {
        log.info("Assigning reviewer {} to review request: {}", reviewerId, reviewRequestId);

        ReviewRequest reviewRequest = reviewRequestRepository.findById(reviewRequestId)
            .orElseThrow(() -> new ResourceNotFoundException("Review request not found"));

        User reviewer = userRepository.findById(reviewerId)
            .orElseThrow(() -> new ResourceNotFoundException("Reviewer not found"));

        // Load balance: check reviewer's current workload
        Long currentAssignments = reviewRequestRepository.countAssignedToReviewer(
            reviewRequest.getWorkspace().getId(),
            reviewerId,
            ReviewRequest.ReviewStatus.IN_PROGRESS
        );

        if (currentAssignments >= MAX_REVIEWS_PER_REVIEWER) {
            log.warn("Reviewer {} has reached maximum assignment limit ({})", reviewerId, MAX_REVIEWS_PER_REVIEWER);
            throw new IllegalArgumentException("Reviewer has reached the maximum assignment limit");
        }

        reviewRequest.setReviewer(reviewer);
        reviewRequest.setStatus(ReviewRequest.ReviewStatus.IN_PROGRESS);
        reviewRequest.setAssignedAt(LocalDateTime.now());

        reviewRequest = reviewRequestRepository.save(reviewRequest);
        log.info("Review request {} assigned to reviewer {}", reviewRequestId, reviewerId);

        publishReviewEvent("review.assigned", reviewRequest);
        return reviewRequest;
    }

    public String generateEvidenceSummary(Long itemId, ReviewRequest.ItemType itemType, Workspace workspace) {
        log.debug("Generating evidence summary for {} ID: {}", itemType, itemId);

        StringBuilder summary = new StringBuilder();
        summary.append("Evidence Summary - ").append(itemType).append("\n");
        summary.append("Generated at: ").append(LocalDateTime.now()).append("\n\n");

        switch (itemType) {
            case MEMORY:
                return generateMemoryEvidenceSummary(itemId, summary, workspace);
            case CONFLICT:
                return generateConflictEvidenceSummary(itemId, summary, workspace);
            case DELETION:
                return generateDeletionEvidenceSummary(itemId, summary, workspace);
            case REPAIR:
                return generateRepairEvidenceSummary(itemId, summary, workspace);
            case EXPORT:
                return generateExportEvidenceSummary(itemId, summary, workspace);
            default:
                return summary.toString();
        }
    }

    private String generateMemoryEvidenceSummary(Long itemId, StringBuilder summary, Workspace workspace) {
        Memory memory = memoryRepository.findById(itemId)
            .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));

        summary.append("Memory ID: ").append(memory.getId()).append("\n");
        summary.append("External ID: ").append(memory.getExternalId()).append("\n");
        summary.append("Status: ").append(memory.getStatus()).append("\n");
        summary.append("Created: ").append(memory.getCreatedAt()).append("\n");
        summary.append("Trust Score: ").append(memory.getTrustScore()).append("\n");
        summary.append("Content Hash: ").append(memory.getContentHash()).append("\n");
        summary.append("Content Preview: ").append(truncateContent(memory.getContent(), 300)).append("\n");

        // Find related conflicts
        int conflictCount = (int) memoryConflictRepository.findConflictsByMemoryId(itemId).size();
        summary.append("Related Conflicts: ").append(conflictCount).append("\n");

        return summary.toString();
    }

    private String generateConflictEvidenceSummary(Long itemId, StringBuilder summary, Workspace workspace) {
        MemoryConflict conflict = memoryConflictRepository.findById(itemId)
            .orElseThrow(() -> new ResourceNotFoundException("Conflict not found"));

        summary.append("Conflict ID: ").append(conflict.getId()).append("\n");
        summary.append("Primary Memory ID: ").append(conflict.getPrimaryMemory().getId()).append("\n");
        summary.append("Conflicting Memory ID: ").append(conflict.getConflictingMemory().getId()).append("\n");
        summary.append("Conflict Type: ").append(conflict.getConflictType()).append("\n");
        summary.append("Status: ").append(conflict.getStatus()).append("\n");
        summary.append("Description: ").append(truncateContent(conflict.getDescription(), 300)).append("\n");
        summary.append("Detected At: ").append(conflict.getDetectedAt()).append("\n");

        return summary.toString();
    }

    private String generateDeletionEvidenceSummary(Long itemId, StringBuilder summary, Workspace workspace) {
        summary.append("Deletion Request ID: ").append(itemId).append("\n");
        summary.append("Review initiated for deletion workflow verification\n");
        summary.append("Please verify: data integrity, backup status, and cascading effects\n");
        return summary.toString();
    }

    private String generateRepairEvidenceSummary(Long itemId, StringBuilder summary, Workspace workspace) {
        summary.append("Repair Request ID: ").append(itemId).append("\n");
        summary.append("Review needed for memory repair or correction\n");
        summary.append("Verify: accuracy of changes, source validation, and impact assessment\n");
        return summary.toString();
    }

    private String generateExportEvidenceSummary(Long itemId, StringBuilder summary, Workspace workspace) {
        summary.append("Export Request ID: ").append(itemId).append("\n");
        summary.append("GDPR/Privacy export request\n");
        summary.append("Verify: data completeness, PII handling, and compliance\n");
        return summary.toString();
    }

    private String truncateContent(String content, int maxLength) {
        if (content == null) return "N/A";
        return content.length() > maxLength ? content.substring(0, maxLength) + "..." : content;
    }

    public ReviewRequest approveItem(Long reviewRequestId, Long reviewerId, String notes) {
        log.info("Approving review request: {} by reviewer: {}", reviewRequestId, reviewerId);

        ReviewRequest reviewRequest = reviewRequestRepository.findById(reviewRequestId)
            .orElseThrow(() -> new ResourceNotFoundException("Review request not found"));

        if (!reviewRequest.getReviewer().getId().equals(reviewerId)) {
            log.warn("Reviewer {} attempted to approve review assigned to {}", reviewerId, reviewRequest.getReviewer().getId());
            throw new IllegalArgumentException("Reviewer not assigned to this review");
        }

        reviewRequest.setStatus(ReviewRequest.ReviewStatus.APPROVED);
        reviewRequest.setDecision(ReviewRequest.ReviewDecision.APPROVED);
        reviewRequest.setDecisionReason(notes);
        reviewRequest.setReviewedAt(LocalDateTime.now());

        recordReviewerDecision(reviewRequest, ReviewRequest.ReviewDecision.APPROVED);
        reviewRequest = reviewRequestRepository.save(reviewRequest);

        log.info("Review request {} approved", reviewRequestId);
        publishReviewEvent("review.approved", reviewRequest);

        return reviewRequest;
    }

    public ReviewRequest rejectItem(Long reviewRequestId, Long reviewerId, String reason) {
        log.info("Rejecting review request: {} by reviewer: {} with reason: {}", reviewRequestId, reviewerId, reason);

        ReviewRequest reviewRequest = reviewRequestRepository.findById(reviewRequestId)
            .orElseThrow(() -> new ResourceNotFoundException("Review request not found"));

        if (!reviewRequest.getReviewer().getId().equals(reviewerId)) {
            log.warn("Reviewer {} attempted to reject review assigned to {}", reviewerId, reviewRequest.getReviewer().getId());
            throw new IllegalArgumentException("Reviewer not assigned to this review");
        }

        reviewRequest.setStatus(ReviewRequest.ReviewStatus.REJECTED);
        reviewRequest.setDecision(ReviewRequest.ReviewDecision.REJECTED);
        reviewRequest.setDecisionReason(reason);
        reviewRequest.setReviewedAt(LocalDateTime.now());

        recordReviewerDecision(reviewRequest, ReviewRequest.ReviewDecision.REJECTED);
        reviewRequest = reviewRequestRepository.save(reviewRequest);

        log.info("Review request {} rejected", reviewRequestId);
        publishReviewEvent("review.rejected", reviewRequest);

        return reviewRequest;
    }

    public void recordReviewerDecision(ReviewRequest request, ReviewRequest.ReviewDecision decision) {
        log.debug("Recording reviewer decision for review: {}", request.getId());

        String auditEntry = String.format(
            "[%s] Decision: %s by %s (ID: %s) - %s\n",
            LocalDateTime.now(),
            decision,
            request.getReviewer().getUsername(),
            request.getReviewer().getId(),
            request.getDecisionReason()
        );

        String currentLog = request.getAuditLog() != null ? request.getAuditLog() : "";
        request.setAuditLog(currentLog + auditEntry);

        publishReviewEvent("review.decision_recorded", request);
    }

    public Page<ReviewRequest> getPendingReviewsByWorkspace(Long workspaceId, Pageable pageable) {
        log.debug("Fetching pending reviews for workspace: {}", workspaceId);
        return reviewRequestRepository.findPendingReviewsByWorkspace(
            workspaceId,
            ReviewRequest.ReviewStatus.PENDING,
            pageable
        );
    }

    public Page<ReviewRequest> getReviewsAssignedToReviewer(Long workspaceId, Long reviewerId, Pageable pageable) {
        log.debug("Fetching reviews assigned to reviewer: {} in workspace: {}", reviewerId, workspaceId);

        Set<ReviewRequest.ReviewStatus> statuses = Set.of(
            ReviewRequest.ReviewStatus.IN_PROGRESS,
            ReviewRequest.ReviewStatus.PENDING
        );

        return reviewRequestRepository.findAssignedToReviewer(workspaceId, reviewerId, statuses, pageable);
    }

    public List<ReviewRequest> getUnassignedReviews(Long workspaceId, int limit) {
        log.debug("Fetching up to {} unassigned reviews for workspace: {}", limit, workspaceId);

        Set<ReviewRequest.ReviewStatus> statuses = Set.of(
            ReviewRequest.ReviewStatus.PENDING,
            ReviewRequest.ReviewStatus.ESCALATED
        );

        return reviewRequestRepository.findUnassignedReviews(workspaceId, statuses);
    }

    public void escalateReview(Long reviewRequestId, String reason) {
        log.info("Escalating review request: {} - Reason: {}", reviewRequestId, reason);

        ReviewRequest reviewRequest = reviewRequestRepository.findById(reviewRequestId)
            .orElseThrow(() -> new ResourceNotFoundException("Review request not found"));

        reviewRequest.setEscalationCount(
            (reviewRequest.getEscalationCount() != null ? reviewRequest.getEscalationCount() : 0) + 1
        );

        if (reviewRequest.getEscalationCount() >= ESCALATION_THRESHOLD) {
            reviewRequest.setStatus(ReviewRequest.ReviewStatus.ESCALATED);
            reviewRequest.setDecision(ReviewRequest.ReviewDecision.ESCALATED_TO_ADMIN);
            log.warn("Review {} escalated to admin level", reviewRequestId);
        }

        reviewRequest = reviewRequestRepository.save(reviewRequest);
        publishReviewEvent("review.escalated", reviewRequest);
    }

    public Long getReviewQueueSize(Long workspaceId) {
        return reviewRequestRepository.countByWorkspaceAndStatus(
            workspaceId,
            ReviewRequest.ReviewStatus.PENDING
        );
    }

    public Double getAverageReviewTimeHours(Long workspaceId) {
        return reviewRequestRepository.calculateAverageReviewTimeHours(workspaceId);
    }

    public Map<String, Object> getReviewMetrics(Long workspaceId) {
        Map<String, Object> metrics = new HashMap<>();

        metrics.put("pending", reviewRequestRepository.countByWorkspaceAndStatus(
            workspaceId, ReviewRequest.ReviewStatus.PENDING));
        metrics.put("inProgress", reviewRequestRepository.countByWorkspaceAndStatus(
            workspaceId, ReviewRequest.ReviewStatus.IN_PROGRESS));
        metrics.put("approved", reviewRequestRepository.countByWorkspaceAndStatus(
            workspaceId, ReviewRequest.ReviewStatus.APPROVED));
        metrics.put("rejected", reviewRequestRepository.countByWorkspaceAndStatus(
            workspaceId, ReviewRequest.ReviewStatus.REJECTED));

        Double avgTime = getAverageReviewTimeHours(workspaceId);
        metrics.put("averageReviewTimeHours", avgTime != null ? avgTime : 0.0);

        return metrics;
    }

    private void publishReviewEvent(String eventType, ReviewRequest reviewRequest) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", eventType);
            event.put("reviewRequestId", reviewRequest.getId());
            event.put("workspaceId", reviewRequest.getWorkspace().getId());
            event.put("itemType", reviewRequest.getItemType());
            event.put("status", reviewRequest.getStatus());
            event.put("priority", reviewRequest.getPriority());
            event.put("timestamp", LocalDateTime.now());

            kafkaTemplate.send("review-events", reviewRequest.getWorkspace().getId().toString(), event);
        } catch (Exception e) {
            log.error("Failed to publish review event: {}", eventType, e);
        }
    }

    public ReviewRequest getReviewById(Long reviewId) {
        return reviewRequestRepository.findById(reviewId)
            .orElseThrow(() -> new ResourceNotFoundException("Review request not found"));
    }

    public List<ReviewRequest> getEscalatedReviews(Long workspaceId) {
        return reviewRequestRepository.findEscalatedReviews(workspaceId);
    }
}
