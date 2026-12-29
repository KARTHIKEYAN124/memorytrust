package com.memorytrust.core.controller;

import com.memorytrust.core.entity.ReviewRequest;
import com.memorytrust.core.service.HumanReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Slf4j
@RestController
@RequestMapping("/v1/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final HumanReviewService humanReviewService;

    @GetMapping
    @PreAuthorize("hasRole('REVIEWER') or hasRole('ADMIN')")
    public ResponseEntity<Page<ReviewRequest>> getPendingReviews(
            @RequestParam(required = false) Long workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("Fetching pending reviews for workspace: {}", workspaceId);

        if (workspaceId == null) {
            return ResponseEntity.badRequest().build();
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<ReviewRequest> reviews = humanReviewService.getPendingReviewsByWorkspace(workspaceId, pageable);

        return ResponseEntity.ok(reviews);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('REVIEWER') or hasRole('ADMIN')")
    public ResponseEntity<ReviewRequest> getReviewDetail(
            @PathVariable Long id) {

        log.info("Fetching review detail for ID: {}", id);

        ReviewRequest review = humanReviewService.getReviewById(id);
        return ResponseEntity.ok(review);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('REVIEWER') or hasRole('ADMIN')")
    public ResponseEntity<ReviewRequest> approveReview(
            @PathVariable Long id,
            @RequestParam Long reviewerId,
            @RequestBody(required = false) Map<String, String> body) {

        log.info("Approving review ID: {} by reviewer: {}", id, reviewerId);

        String notes = body != null ? body.get("notes") : "";
        ReviewRequest review = humanReviewService.approveItem(id, reviewerId, notes);

        return ResponseEntity.ok(review);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('REVIEWER') or hasRole('ADMIN')")
    public ResponseEntity<ReviewRequest> rejectReview(
            @PathVariable Long id,
            @RequestParam Long reviewerId,
            @RequestBody Map<String, String> body) {

        log.info("Rejecting review ID: {} by reviewer: {}", id, reviewerId);

        String reason = body.get("reason");
        if (reason == null || reason.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        ReviewRequest review = humanReviewService.rejectItem(id, reviewerId, reason);
        return ResponseEntity.ok(review);
    }

    @GetMapping("/assigned-to-me")
    @PreAuthorize("hasRole('REVIEWER') or hasRole('ADMIN')")
    public ResponseEntity<Page<ReviewRequest>> getMyAssignedReviews(
            @RequestParam Long workspaceId,
            @RequestParam Long reviewerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("Fetching reviews assigned to reviewer: {} in workspace: {}", reviewerId, workspaceId);

        Pageable pageable = PageRequest.of(page, size);
        Page<ReviewRequest> reviews = humanReviewService.getReviewsAssignedToReviewer(workspaceId, reviewerId, pageable);

        return ResponseEntity.ok(reviews);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ReviewRequest> assignReview(
            @PathVariable Long id,
            @RequestParam Long reviewerId) {

        log.info("Assigning review ID: {} to reviewer: {}", id, reviewerId);

        ReviewRequest review = humanReviewService.assignReviewer(id, reviewerId);
        return ResponseEntity.ok(review);
    }

    @PostMapping("/{id}/escalate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> escalateReview(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {

        log.info("Escalating review ID: {}", id);

        String reason = body.get("reason");
        humanReviewService.escalateReview(id, reason);

        return ResponseEntity.accepted().build();
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getReviewMetrics(
            @RequestParam Long workspaceId) {

        log.info("Fetching review metrics for workspace: {}", workspaceId);

        Map<String, Object> metrics = humanReviewService.getReviewMetrics(workspaceId);
        return ResponseEntity.ok(metrics);
    }

    @GetMapping("/unassigned")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ReviewRequest>> getUnassignedReviews(
            @RequestParam Long workspaceId,
            @RequestParam(defaultValue = "10") int limit) {

        log.info("Fetching unassigned reviews for workspace: {}", workspaceId);

        List<ReviewRequest> reviews = humanReviewService.getUnassignedReviews(workspaceId, limit);
        return ResponseEntity.ok(reviews);
    }

    @GetMapping("/escalated")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ReviewRequest>> getEscalatedReviews(
            @RequestParam Long workspaceId) {

        log.info("Fetching escalated reviews for workspace: {}", workspaceId);

        List<ReviewRequest> reviews = humanReviewService.getEscalatedReviews(workspaceId);
        return ResponseEntity.ok(reviews);
    }

    @GetMapping("/queue/size")
    @PreAuthorize("hasRole('REVIEWER') or hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getQueueSize(
            @RequestParam Long workspaceId) {

        log.info("Fetching review queue size for workspace: {}", workspaceId);

        Long queueSize = humanReviewService.getReviewQueueSize(workspaceId);
        Double avgTime = humanReviewService.getAverageReviewTimeHours(workspaceId);

        Map<String, Object> response = new HashMap<>();
        response.put("pendingCount", queueSize);
        response.put("averageReviewTimeHours", avgTime != null ? avgTime : 0.0);

        return ResponseEntity.ok(response);
    }
}
