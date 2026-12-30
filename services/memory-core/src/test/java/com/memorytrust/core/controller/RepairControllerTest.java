package com.memorytrust.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.memorytrust.core.dto.RepairDTO;
import com.memorytrust.core.entity.*;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.RepairJobRepository;
import com.memorytrust.core.service.MemoryRepairService;
import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepairControllerTest {

    @Mock
    private MemoryRepairService memoryRepairService;

    @Mock
    private RepairJobRepository repairJobRepository;

    @Mock
    private MemoryRepository memoryRepository;

    @InjectMocks
    private RepairController repairController;

    private RepairDTO.RepairRequest repairRequest;
    private RepairJob testRepairJob;
    private Memory testMemory;
    private Workspace testWorkspace;

    @BeforeEach
    void setUp() {
        testWorkspace = new Workspace();
        testWorkspace.setId(1L);
        testWorkspace.setName("Test Workspace");
        testWorkspace.setStatus(Workspace.WorkspaceStatus.ACTIVE);

        testMemory = new Memory();
        testMemory.setId(1L);
        testMemory.setExternalId("mem-001");
        testMemory.setWorkspace(testWorkspace);
        testMemory.setContent("Test content");
        testMemory.setContentHash(DigestUtils.sha256Hex("Test content"));
        testMemory.setStatus(Memory.MemoryStatus.ACTIVE);

        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setJobId("job-001");
        testRepairJob.setMemory(testMemory);
        testRepairJob.setWorkspace(testWorkspace);
        testRepairJob.setStrategy(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION);
        testRepairJob.setStatus(RepairJob.RepairStatus.PENDING);
        testRepairJob.setOriginalContent("Original");
        testRepairJob.setProposedCorrection("Corrected");
        testRepairJob.setInitiatedBy("admin");
        testRepairJob.setCreatedAt(LocalDateTime.now());

        repairRequest = new RepairDTO.RepairRequest();
        repairRequest.memoryId = 1L;
        repairRequest.reason = "Memory corrupted";
        repairRequest.strategy = "RESTORE_PREVIOUS_VERSION";
    }

    @Test
    void testInitiateRepair_Success() {
        // Setup
        when(memoryRepairService.repairCorruptedMemory(1L, "Memory corrupted", "admin"))
            .thenReturn(testRepairJob);

        // Execute
        ResponseEntity<RepairDTO.RepairResponse> response = repairController.initiateRepair(repairRequest, "admin");

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().jobId).isEqualTo("job-001");
        assertThat(response.getBody().memoryId).isEqualTo(1L);

        verify(memoryRepairService).repairCorruptedMemory(1L, "Memory corrupted", "admin");
    }

    @Test
    void testInitiateRepair_MemoryNotFound() {
        // Setup
        when(memoryRepairService.repairCorruptedMemory(999L, "Memory corrupted", "admin"))
            .thenThrow(new ResourceNotFoundException("Memory not found"));

        RepairDTO.RepairRequest request = new RepairDTO.RepairRequest();
        request.memoryId = 999L;
        request.reason = "Memory corrupted";

        // Execute
        ResponseEntity<RepairDTO.RepairResponse> response = repairController.initiateRepair(request, "admin");

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void testGetRepairStatus_Success() {
        // Setup
        when(repairJobRepository.findByJobId("job-001")).thenReturn(Optional.of(testRepairJob));

        // Execute
        ResponseEntity<RepairDTO.RepairStatusResponse> response = repairController.getRepairStatus("job-001");

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().jobId).isEqualTo("job-001");
        assertThat(response.getBody().status).isEqualTo("PENDING");
    }

    @Test
    void testGetRepairStatus_JobNotFound() {
        // Setup
        when(repairJobRepository.findByJobId("invalid")).thenReturn(Optional.empty());

        // Execute
        ResponseEntity<RepairDTO.RepairStatusResponse> response = repairController.getRepairStatus("invalid");

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void testApproveRepair_Success() {
        // Setup
        RepairDTO.RepairApprovalRequest approvalRequest = new RepairDTO.RepairApprovalRequest();
        approvalRequest.approverId = "approver-001";
        approvalRequest.notes = "Looks good";
        approvalRequest.approved = true;

        testRepairJob.setStatus(RepairJob.RepairStatus.AWAITING_APPROVAL);

        when(memoryRepairService.approveRepair(1L, "approver-001", "Looks good"))
            .thenReturn(testRepairJob);

        // Execute
        ResponseEntity<RepairDTO.RepairResponse> response = repairController.approveRepair(1L, approvalRequest);

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();

        verify(memoryRepairService).approveRepair(1L, "approver-001", "Looks good");
    }

    @Test
    void testRejectRepair_Success() {
        // Setup
        RepairDTO.RepairApprovalRequest rejectRequest = new RepairDTO.RepairApprovalRequest();
        rejectRequest.approverId = "approver-001";
        rejectRequest.reason = "Invalid repair";
        rejectRequest.approved = false;

        testRepairJob.setStatus(RepairJob.RepairStatus.REJECTED);

        when(memoryRepairService.rejectRepair(1L, "approver-001", "Invalid repair"))
            .thenReturn(testRepairJob);

        // Execute
        ResponseEntity<RepairDTO.RepairResponse> response = repairController.rejectRepair(1L, rejectRequest);

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();

        verify(memoryRepairService).rejectRepair(1L, "approver-001", "Invalid repair");
    }

    @Test
    void testExecuteRepair_Success() {
        // Setup
        testRepairJob.setStatus(RepairJob.RepairStatus.COMPLETED);
        testRepairJob.setExecutedBy("executor-001");
        testRepairJob.setCompletedAt(LocalDateTime.now());

        when(memoryRepairService.executeApprovedRepair(1L, "executor-001"))
            .thenReturn(testRepairJob);

        // Execute
        ResponseEntity<RepairDTO.RepairResponse> response = repairController.executeRepair(1L, "executor-001");

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status).isEqualTo("COMPLETED");

        verify(memoryRepairService).executeApprovedRepair(1L, "executor-001");
    }

    @Test
    void testListPendingRepairs_Success() {
        // Setup
        List<RepairJob> pendingJobs = List.of(testRepairJob);
        when(repairJobRepository.findPendingRepairs(RepairJob.RepairStatus.AWAITING_APPROVAL))
            .thenReturn(pendingJobs);

        // Execute
        ResponseEntity<List<RepairDTO.RepairResponse>> response = repairController.listPendingRepairs(0, 20);

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).jobId).isEqualTo("job-001");

        verify(repairJobRepository).findPendingRepairs(RepairJob.RepairStatus.AWAITING_APPROVAL);
    }

    @Test
    void testGetMemoryRepairHistory_Success() {
        // Setup
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));

        Page<RepairJob> repairPage = new PageImpl<>(List.of(testRepairJob), PageRequest.of(0, 20), 1);
        when(repairJobRepository.findByMemoryId(1L, PageRequest.of(0, 20))).thenReturn(repairPage);

        // Execute
        ResponseEntity<RepairDTO.MemoryRepairHistory> response = repairController.getMemoryRepairHistory(1L, 0, 20);

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().memoryId).isEqualTo(1L);
        assertThat(response.getBody().totalRepairs).isEqualTo(1);
        assertThat(response.getBody().repairs).hasSize(1);

        verify(memoryRepository).findById(1L);
        verify(repairJobRepository).findByMemoryId(1L, PageRequest.of(0, 20));
    }

    @Test
    void testGetMemoryRepairHistory_MemoryNotFound() {
        // Setup
        when(memoryRepository.findById(999L)).thenReturn(Optional.empty());

        // Execute
        ResponseEntity<RepairDTO.MemoryRepairHistory> response = repairController.getMemoryRepairHistory(999L, 0, 20);

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void testListRepairsByStrategy_Success() {
        // Setup
        RepairJob strategyJob = new RepairJob();
        strategyJob.setStrategy(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION);
        strategyJob.setStatus(RepairJob.RepairStatus.COMPLETED);
        strategyJob.setMemory(new Memory());
        strategyJob.setWorkspace(new Workspace());

        Page<RepairJob> strategyPage = new PageImpl<>(List.of(strategyJob), PageRequest.of(0, 20), 1);
        when(repairJobRepository.findByWorkspaceAndStrategy(
            1L, RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION, PageRequest.of(0, 20)
        )).thenReturn(strategyPage);

        // Execute
        ResponseEntity<Page<RepairDTO.RepairResponse>> response = repairController.listRepairsByStrategy(
            "RESTORE_PREVIOUS_VERSION", 1L, 0, 20
        );

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTotalElements()).isEqualTo(1);
    }

    @Test
    void testListRepairsByStrategy_InvalidStrategy() {
        // Execute
        ResponseEntity<Page<RepairDTO.RepairResponse>> response = repairController.listRepairsByStrategy(
            "INVALID_STRATEGY", 1L, 0, 20
        );

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void testGetRepairStatistics_Success() {
        // Setup
        when(repairJobRepository.countByWorkspaceAndStatus(1L, RepairJob.RepairStatus.PENDING)).thenReturn(5L);
        when(repairJobRepository.countByWorkspaceAndStatus(1L, RepairJob.RepairStatus.AWAITING_APPROVAL)).thenReturn(2L);
        when(repairJobRepository.countByWorkspaceAndStatus(1L, RepairJob.RepairStatus.COMPLETED)).thenReturn(10L);
        when(repairJobRepository.countByWorkspaceAndStatus(1L, RepairJob.RepairStatus.FAILED)).thenReturn(1L);

        // Execute
        ResponseEntity<Map<String, Object>> response = repairController.getRepairStatistics(1L);

        // Verify
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
            .containsEntry("pending", 5L)
            .containsEntry("awaitingApproval", 2L)
            .containsEntry("completed", 10L)
            .containsEntry("failed", 1L)
            .containsEntry("total", 18L);

        verify(repairJobRepository, times(4)).countByWorkspaceAndStatus(anyLong(), any());
    }

    @Test
    void testTruncateContent() {
        // This tests the helper method indirectly through response mapping
        testRepairJob.setOriginalContent("x".repeat(150));
        testRepairJob.setProposedCorrection("y".repeat(150));

        when(memoryRepairService.approveRepair(1L, "approver-001", "OK"))
            .thenReturn(testRepairJob);

        RepairDTO.RepairApprovalRequest approvalRequest = new RepairDTO.RepairApprovalRequest();
        approvalRequest.approverId = "approver-001";
        approvalRequest.approved = true;
        approvalRequest.notes = "OK";

        // Execute
        ResponseEntity<RepairDTO.RepairResponse> response = repairController.approveRepair(1L, approvalRequest);

        // Verify content is truncated
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().originalContent).endsWith("...");
        assertThat(response.getBody().originalContent.length()).isLessThan(testRepairJob.getOriginalContent().length());
    }
}
