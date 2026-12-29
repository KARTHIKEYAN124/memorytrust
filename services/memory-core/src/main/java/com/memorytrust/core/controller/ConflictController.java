package com.memorytrust.core.controller;

import com.memorytrust.core.dto.ConflictDTO;
import com.memorytrust.core.entity.MemoryConflict;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.service.ConflictDetectionService;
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
@RequestMapping("/v1/conflicts")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", maxAge = 3600)
public class ConflictController {

    private final ConflictDetectionService conflictDetectionService;

    @GetMapping("/memory/{memoryId}")
    public ResponseEntity<List<ConflictDTO.ConflictResponse>> getConflictsByMemory(
            @PathVariable Long memoryId) {
        log.info("Retrieving conflicts for memory: {}", memoryId);

        try {
            List<ConflictDTO.ConflictResponse> conflicts = conflictDetectionService.getConflictsByMemory(memoryId);
            return ResponseEntity.ok(conflicts);
        } catch (ResourceNotFoundException e) {
            log.warn("Memory not found: {}", memoryId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<Page<ConflictDTO.ConflictResponse>> getConflictsByWorkspace(
            @PathVariable Long workspaceId,
            @RequestParam(required = false, defaultValue = "UNRESOLVED") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Retrieving conflicts for workspace: {} with status: {}", workspaceId, status);

        try {
            Pageable pageable = PageRequest.of(page, size);
            MemoryConflict.ConflictStatus conflictStatus = MemoryConflict.ConflictStatus.valueOf(status);
            Page<ConflictDTO.ConflictResponse> conflicts = conflictDetectionService.getConflictsByWorkspace(
                workspaceId, conflictStatus, pageable);
            return ResponseEntity.ok(conflicts);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid conflict status: {}", status);
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }
    }

    @GetMapping("/workspace/{workspaceId}/unresolved")
    public ResponseEntity<List<ConflictDTO.ConflictResponse>> getUnresolvedConflicts(
            @PathVariable Long workspaceId) {
        log.info("Retrieving unresolved conflicts for workspace: {}", workspaceId);

        try {
            List<ConflictDTO.ConflictResponse> conflicts = conflictDetectionService.getUnresolvedConflicts(workspaceId);
            return ResponseEntity.ok(conflicts);
        } catch (ResourceNotFoundException e) {
            log.warn("Workspace not found: {}", workspaceId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/memory/{memoryId}/analysis")
    public ResponseEntity<ConflictDTO.ConflictAnalysis> analyzeConflicts(
            @PathVariable Long memoryId) {
        log.info("Analyzing conflicts for memory: {}", memoryId);

        try {
            ConflictDTO.ConflictAnalysis analysis = conflictDetectionService.analyzeMemoryConflicts(memoryId);
            return ResponseEntity.ok(analysis);
        } catch (ResourceNotFoundException e) {
            log.warn("Memory not found: {}", memoryId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @PostMapping("/{conflictId}/resolve")
    public ResponseEntity<ConflictDTO.ResolutionResponse> resolveConflict(
            @PathVariable Long conflictId,
            @Valid @RequestBody ConflictDTO.ResolutionRequest request) {
        log.info("Resolving conflict: {} with strategy: {}", conflictId, request.getStrategy());

        try {
            ConflictDTO.ResolutionResponse response = conflictDetectionService.resolveConflict(conflictId, request);
            return ResponseEntity.ok(response);
        } catch (ResourceNotFoundException e) {
            log.warn("Conflict not found: {}", conflictId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (IllegalStateException | IllegalArgumentException e) {
            log.warn("Error resolving conflict: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }
    }

    @PostMapping("/{conflictId}/ignore")
    public ResponseEntity<Void> ignoreConflict(
            @PathVariable Long conflictId) {
        log.info("Ignoring conflict: {}", conflictId);

        try {
            conflictDetectionService.ignoreConflict(conflictId);
            return ResponseEntity.ok().build();
        } catch (ResourceNotFoundException e) {
            log.warn("Conflict not found: {}", conflictId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/workspace/{workspaceId}/statistics")
    public ResponseEntity<ConflictDTO.ConflictStatistics> getStatistics(
            @PathVariable Long workspaceId) {
        log.info("Retrieving conflict statistics for workspace: {}", workspaceId);

        try {
            ConflictDTO.ConflictStatistics stats = conflictDetectionService.getConflictStatistics(workspaceId);
            return ResponseEntity.ok(stats);
        } catch (ResourceNotFoundException e) {
            log.warn("Workspace not found: {}", workspaceId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }
}
