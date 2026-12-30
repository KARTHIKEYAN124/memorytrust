package com.memorytrust.core.controller;

import com.memorytrust.core.entity.DeletionRequest;
import com.memorytrust.core.entity.RetentionPolicy;
import com.memorytrust.core.service.PrivacyService;
import com.memorytrust.core.repository.RetentionPolicyRepository;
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
@RequestMapping("/v1/privacy")
@RequiredArgsConstructor
public class PrivacyController {

    private final PrivacyService privacyService;
    private final RetentionPolicyRepository retentionPolicyRepository;

    @PostMapping("/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> requestDataExport(
            @RequestParam String userId,
            @RequestParam Long workspaceId,
            @RequestBody(required = false) Map<String, String> body) {

        log.info("Processing data export request for user: {} in workspace: {}", userId, workspaceId);

        String reason = body != null ? body.get("reason") : null;
        DeletionRequest deletionRequest = privacyService.requestDataExport(userId, workspaceId, reason);

        Map<String, Object> response = new HashMap<>();
        response.put("requestId", deletionRequest.getId());
        response.put("status", deletionRequest.getStatus());
        response.put("createdAt", deletionRequest.getCreatedAt());
        response.put("userId", deletionRequest.getUserId());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/export/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getExportStatus(
            @PathVariable Long id,
            @RequestParam Long workspaceId) {

        log.info("Fetching export status for request: {}", id);

        DeletionRequest deletionRequest = privacyService.getDeletionRequestById(id);

        if (!deletionRequest.getWorkspace().getId().equals(workspaceId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Map<String, Object> response = new HashMap<>();
        response.put("requestId", deletionRequest.getId());
        response.put("status", deletionRequest.getStatus());
        response.put("createdAt", deletionRequest.getCreatedAt());
        response.put("completedAt", deletionRequest.getCompletedAt());
        response.put("evidence", deletionRequest.getEvidence());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/deletion-requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> requestMemoryDeletion(
            @RequestParam Long memoryId,
            @RequestParam Long workspaceId,
            @RequestParam String userId,
            @RequestBody Map<String, String> body) {

        log.info("Processing memory deletion request for memory: {} in workspace: {}", memoryId, workspaceId);

        String reason = body.get("reason");
        String deletionTypeStr = body.getOrDefault("deletionType", "SOFT_DELETE");
        DeletionRequest.DeletionType deletionType = DeletionRequest.DeletionType.valueOf(deletionTypeStr);

        DeletionRequest deletionRequest = privacyService.requestMemoryDeletion(
            memoryId, workspaceId, userId, reason, deletionType);

        Map<String, Object> response = new HashMap<>();
        response.put("requestId", deletionRequest.getId());
        response.put("status", deletionRequest.getStatus());
        response.put("memoryId", deletionRequest.getMemoryId());
        response.put("deletionType", deletionRequest.getDeletionType());
        response.put("derivedMemoriesCount", deletionRequest.getDerivedMemoriesCount());
        response.put("memoryCopiesCount", deletionRequest.getMemoryCopiesCount());
        response.put("createdAt", deletionRequest.getCreatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/deletion-requests/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getDeletionRequestStatus(
            @PathVariable Long id,
            @RequestParam Long workspaceId) {

        log.info("Fetching deletion request status for ID: {}", id);

        DeletionRequest deletionRequest = privacyService.getDeletionRequestById(id);

        if (!deletionRequest.getWorkspace().getId().equals(workspaceId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Map<String, Object> response = new HashMap<>();
        response.put("requestId", deletionRequest.getId());
        response.put("status", deletionRequest.getStatus());
        response.put("deletionType", deletionRequest.getDeletionType());
        response.put("createdAt", deletionRequest.getCreatedAt());
        response.put("completedAt", deletionRequest.getCompletedAt());
        response.put("verifiedAt", deletionRequest.getVerifiedAt());
        response.put("derivedMemoriesCount", deletionRequest.getDerivedMemoriesCount());
        response.put("memoryCopiesCount", deletionRequest.getMemoryCopiesCount());
        response.put("evidence", deletionRequest.getEvidence());
        response.put("remainingLimitations", deletionRequest.getRemainingLimitations());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/deletion-requests/{id}/verify")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> verifyDeletion(
            @PathVariable Long id,
            @RequestParam Long workspaceId) {

        log.info("Verifying deletion request: {}", id);

        DeletionRequest deletionRequest = privacyService.getDeletionRequestById(id);

        if (!deletionRequest.getWorkspace().getId().equals(workspaceId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        privacyService.verifyDeletionCompletion(id);
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/policies")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<RetentionPolicy>> getRetentionPolicies(
            @RequestParam Long organizationId) {

        log.info("Fetching retention policies for organization: {}", organizationId);

        List<RetentionPolicy> policies = retentionPolicyRepository.findAllByOrganization(organizationId);
        return ResponseEntity.ok(policies);
    }

    @GetMapping("/policies/active")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<RetentionPolicy>> getActivePolicies(
            @RequestParam Long organizationId) {

        log.info("Fetching active retention policies for organization: {}", organizationId);

        List<RetentionPolicy> policies = retentionPolicyRepository.findActiveByOrganization(organizationId);
        return ResponseEntity.ok(policies);
    }

    @PostMapping("/policies")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RetentionPolicy> createRetentionPolicy(
            @RequestBody @Valid RetentionPolicy policy) {

        log.info("Creating retention policy for organization: {}", policy.getOrganizationId());

        RetentionPolicy savedPolicy = retentionPolicyRepository.save(policy);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedPolicy);
    }

    @PutMapping("/policies/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RetentionPolicy> updateRetentionPolicy(
            @PathVariable Long id,
            @RequestBody @Valid RetentionPolicy policy) {

        log.info("Updating retention policy: {}", id);

        RetentionPolicy existingPolicy = retentionPolicyRepository.findById(id)
            .orElse(null);

        if (existingPolicy == null) {
            return ResponseEntity.notFound().build();
        }

        policy.setId(id);
        RetentionPolicy updatedPolicy = retentionPolicyRepository.save(policy);
        return ResponseEntity.ok(updatedPolicy);
    }

    @PostMapping("/policies/{id}/execute")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> executeRetentionPolicy(
            @PathVariable Long id) {

        log.info("Executing retention policy: {}", id);

        privacyService.processRetentionPolicy(id);
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/deletion-requests")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<DeletionRequest>> getDeletionRequests(
            @RequestParam Long workspaceId,
            @RequestParam(required = false) DeletionRequest.DeletionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("Fetching deletion requests for workspace: {} with status: {}", workspaceId, status);

        Pageable pageable = PageRequest.of(page, size);
        Page<DeletionRequest> deletionRequests = privacyService.getDeletionRequests(workspaceId, status, pageable);

        return ResponseEntity.ok(deletionRequests);
    }

    @PostMapping("/permanent-deletion")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> requestPermanentDeletion(
            @RequestParam String userId,
            @RequestParam Long workspaceId,
            @RequestBody(required = false) Map<String, String> body) {

        log.warn("Processing permanent deletion request for user: {} in workspace: {}", userId, workspaceId);

        String reason = body != null ? body.get("reason") : null;
        DeletionRequest deletionRequest = privacyService.requestPermanentDeletion(userId, workspaceId, reason);

        Map<String, Object> response = new HashMap<>();
        response.put("requestId", deletionRequest.getId());
        response.put("status", deletionRequest.getStatus());
        response.put("userId", deletionRequest.getUserId());
        response.put("deletionType", deletionRequest.getDeletionType());
        response.put("createdAt", deletionRequest.getCreatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/deletion-requests/{id}/derived-memories")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getDerivedMemories(
            @PathVariable Long id) {

        log.info("Fetching derived memories for deletion request: {}", id);

        DeletionRequest deletionRequest = privacyService.getDeletionRequestById(id);

        Map<String, Object> response = new HashMap<>();
        if (deletionRequest.getMemoryId() != null) {
            List<Long> derivedMemories = privacyService.discoverDerivedMemories(deletionRequest.getMemoryId());
            List<Long> copies = privacyService.discoverMemoryCopies(deletionRequest.getMemoryId());

            response.put("derivedMemories", derivedMemories);
            response.put("memoryCopies", copies);
            response.put("totalAffected", derivedMemories.size() + copies.size());
        }

        return ResponseEntity.ok(response);
    }
}
