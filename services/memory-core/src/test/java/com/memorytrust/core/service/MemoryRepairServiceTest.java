package com.memorytrust.core.service;

import com.memorytrust.core.entity.*;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.*;
import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemoryRepairServiceTest {

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private RepairJobRepository repairJobRepository;

    @Mock
    private MemoryVersionRepository memoryVersionRepository;

    @Mock
    private SecurityIncidentRepository securityIncidentRepository;

    @Mock
    private MemoryTrustAssessmentRepository memoryTrustAssessmentRepository;

    @Mock
    private KnowledgeGraphService knowledgeGraphService;

    @Mock
    private ProvenanceService provenanceService;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private MemoryRepairService memoryRepairService;

    private Memory testMemory;
    private Workspace testWorkspace;
    private RepairJob testRepairJob;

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
        testMemory.setAgentId("agent-001");
        testMemory.setContent("Original content");
        testMemory.setContentHash(DigestUtils.sha256Hex("Original content"));
        testMemory.setStatus(Memory.MemoryStatus.ACTIVE);
        testMemory.setCategory(Memory.MemoryCategory.GENERAL);
        testMemory.setTrustLevel(Memory.MemoryTrustLevel.MEDIUM);
    }

    @Test
    void testRepairCorruptedMemory_Success() {
        // Setup
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));

        // Create mock memory versions
        MemoryVersion previousVersion = new MemoryVersion();
        previousVersion.setId(1L);
        previousVersion.setVersionNumber(1);
        previousVersion.setContent("Repaired content");
        previousVersion.setContentHash(DigestUtils.sha256Hex("Repaired content"));
        previousVersion.setIsCurrentVersion(false);

        when(memoryVersionRepository.findByMemory(testMemory)).thenReturn(List.of(previousVersion));
        when(repairJobRepository.save(any(RepairJob.class))).thenAnswer(invocation -> {
            RepairJob job = invocation.getArgument(0);
            job.setId(1L);
            return job;
        });

        // Execute
        RepairJob result = memoryRepairService.repairCorruptedMemory(1L, "Memory corrupted", "admin");

        // Verify
        assertThat(result).isNotNull();
        assertThat(result.getMemory().getId()).isEqualTo(1L);
        assertThat(result.getStrategy()).isIn(
            RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION,
            RepairJob.RepairStrategy.QUARANTINE_AFFECTED
        );

        verify(repairJobRepository, times(1)).save(any(RepairJob.class));
        verify(provenanceService, times(1)).recordRepairInitiation(any(), any(), anyString());
        verify(kafkaTemplate, times(1)).send(eq("repair-events"), anyString(), any());
    }

    @Test
    void testRepairCorruptedMemory_MemoryNotFound() {
        when(memoryRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memoryRepairService.repairCorruptedMemory(999L, "Repair", "admin"))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void testIdentifyRepairCandidates_WithPreviousVersion() {
        // Setup
        MemoryVersion previousVersion = new MemoryVersion();
        previousVersion.setId(1L);
        previousVersion.setVersionNumber(1);
        previousVersion.setContent("Previous content");
        previousVersion.setIsCurrentVersion(false);

        when(memoryVersionRepository.findByMemory(testMemory)).thenReturn(List.of(previousVersion));
        when(memoryTrustAssessmentRepository.findByMemoryIdOrderByCreatedDesc(testMemory.getId())).thenReturn(new ArrayList<>());

        // Execute
        List<MemoryRepairService.RepairCandidate> candidates = memoryRepairService.identifyRepairCandidates(testMemory);

        // Verify
        assertThat(candidates).isNotEmpty();
        assertThat(candidates).anySatisfy(candidate ->
            assertThat(candidate.strategy).isEqualTo(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION)
        );
    }

    @Test
    void testIdentifyRepairCandidates_QuarantineStrategy() {
        // Setup
        when(memoryVersionRepository.findByMemory(testMemory)).thenReturn(new ArrayList<>());
        when(memoryTrustAssessmentRepository.findByMemoryIdOrderByCreatedDesc(testMemory.getId())).thenReturn(new ArrayList<>());

        // Execute
        List<MemoryRepairService.RepairCandidate> candidates = memoryRepairService.identifyRepairCandidates(testMemory);

        // Verify
        assertThat(candidates).isNotEmpty();
        assertThat(candidates).anySatisfy(candidate ->
            assertThat(candidate.strategy).isEqualTo(RepairJob.RepairStrategy.QUARANTINE_AFFECTED)
        );
    }

    @Test
    void testApplyRepairCorrection_Success() {
        // Setup
        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setJobId("job-001");
        testRepairJob.setMemory(testMemory);
        testRepairJob.setWorkspace(testWorkspace);
        testRepairJob.setOriginalContent("Original content");
        testRepairJob.setOriginalContentHash(DigestUtils.sha256Hex("Original content"));
        testRepairJob.setProposedCorrection("Corrected content");
        testRepairJob.setProposedHash(DigestUtils.sha256Hex("Corrected content"));
        testRepairJob.setStatus(RepairJob.RepairStatus.APPROVED);

        when(memoryVersionRepository.findMaxVersionNumberForMemory(1L)).thenReturn(1L);
        when(memoryVersionRepository.save(any(MemoryVersion.class))).thenReturn(new MemoryVersion());
        when(memoryRepository.save(any(Memory.class))).thenReturn(testMemory);
        when(repairJobRepository.save(any(RepairJob.class))).thenReturn(testRepairJob);

        // Execute
        memoryRepairService.applyRepairCorrection(testRepairJob, "admin");

        // Verify
        ArgumentCaptor<Memory> memoryCaptor = ArgumentCaptor.forClass(Memory.class);
        verify(memoryRepository).save(memoryCaptor.capture());

        Memory savedMemory = memoryCaptor.getValue();
        assertThat(savedMemory.getContent()).isEqualTo("Corrected content");
        assertThat(savedMemory.getContentHash()).isEqualTo(DigestUtils.sha256Hex("Corrected content"));
        assertThat(savedMemory.getStatus()).isEqualTo(Memory.MemoryStatus.ACTIVE);

        verify(provenanceService).recordRepairApplied(any(), any(), anyString());
        verify(repairJobRepository).save(any(RepairJob.class));
    }

    @Test
    void testRevalidateDependencies_Success() {
        // Setup
        Memory dependentMemory = new Memory();
        dependentMemory.setId(2L);
        dependentMemory.setStatus(Memory.MemoryStatus.CONTESTED);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(knowledgeGraphService.trackDependencies(testMemory)).thenReturn(Set.of(2L));
        when(memoryRepository.findById(2L)).thenReturn(Optional.of(dependentMemory));
        when(memoryRepository.save(any(Memory.class))).thenReturn(dependentMemory);

        // Execute
        int revalidatedCount = memoryRepairService.revalidateDependencies(1L);

        // Verify
        assertThat(revalidatedCount).isEqualTo(1);

        ArgumentCaptor<Memory> memoryCaptor = ArgumentCaptor.forClass(Memory.class);
        verify(memoryRepository).save(memoryCaptor.capture());

        Memory savedMemory = memoryCaptor.getValue();
        assertThat(savedMemory.getStatus()).isEqualTo(Memory.MemoryStatus.ACTIVE);
    }

    @Test
    void testApproveRepair_Success() {
        // Setup
        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setJobId("job-001");
        testRepairJob.setMemory(testMemory);
        testRepairJob.setWorkspace(testWorkspace);
        testRepairJob.setStatus(RepairJob.RepairStatus.AWAITING_APPROVAL);

        when(repairJobRepository.findById(1L)).thenReturn(Optional.of(testRepairJob));
        when(repairJobRepository.save(any(RepairJob.class))).thenReturn(testRepairJob);

        // Execute
        RepairJob result = memoryRepairService.approveRepair(1L, "approver-001", "Approved");

        // Verify
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(RepairJob.RepairStatus.APPROVED);
        assertThat(result.getApproverId()).isEqualTo("approver-001");

        verify(provenanceService).recordRepairApproval(any(), any(), anyString());
        verify(kafkaTemplate).send(eq("repair-events"), anyString(), any());
    }

    @Test
    void testRejectRepair_Success() {
        // Setup
        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setJobId("job-001");
        testRepairJob.setMemory(testMemory);
        testRepairJob.setWorkspace(testWorkspace);
        testRepairJob.setStatus(RepairJob.RepairStatus.AWAITING_APPROVAL);

        when(repairJobRepository.findById(1L)).thenReturn(Optional.of(testRepairJob));
        when(repairJobRepository.save(any(RepairJob.class))).thenReturn(testRepairJob);

        // Execute
        RepairJob result = memoryRepairService.rejectRepair(1L, "approver-001", "Invalid repair");

        // Verify
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(RepairJob.RepairStatus.REJECTED);

        verify(kafkaTemplate).send(eq("repair-events"), anyString(), any());
    }

    @Test
    void testExecuteApprovedRepair_Success() {
        // Setup
        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setJobId("job-001");
        testRepairJob.setMemory(testMemory);
        testRepairJob.setWorkspace(testWorkspace);
        testRepairJob.setStatus(RepairJob.RepairStatus.APPROVED);
        testRepairJob.setOriginalContent("Original");
        testRepairJob.setOriginalContentHash(DigestUtils.sha256Hex("Original"));
        testRepairJob.setProposedCorrection("Corrected");
        testRepairJob.setProposedHash(DigestUtils.sha256Hex("Corrected"));

        when(repairJobRepository.findById(1L)).thenReturn(Optional.of(testRepairJob));
        when(repairJobRepository.save(any(RepairJob.class))).thenReturn(testRepairJob);
        when(memoryVersionRepository.findMaxVersionNumberForMemory(1L)).thenReturn(1L);
        when(memoryVersionRepository.save(any(MemoryVersion.class))).thenReturn(new MemoryVersion());
        when(memoryRepository.save(any(Memory.class))).thenReturn(testMemory);
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(knowledgeGraphService.trackDependencies(testMemory)).thenReturn(new HashSet<>());

        // Execute
        RepairJob result = memoryRepairService.executeApprovedRepair(1L, "executor-001");

        // Verify
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(RepairJob.RepairStatus.COMPLETED);
        assertThat(result.getExecutedBy()).isEqualTo("executor-001");

        verify(provenanceService).recordRepairApplied(any(), any(), anyString());
        verify(kafkaTemplate).send(eq("repair-events"), anyString(), any());
    }

    @Test
    void testExecuteApprovedRepair_NotApproved() {
        // Setup
        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setStatus(RepairJob.RepairStatus.PENDING);

        when(repairJobRepository.findById(1L)).thenReturn(Optional.of(testRepairJob));

        // Execute & Verify
        assertThatThrownBy(() -> memoryRepairService.executeApprovedRepair(1L, "executor-001"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("not approved");
    }

    @Test
    void testRecordRepairHistory_Success() {
        // Setup
        testRepairJob = new RepairJob();
        testRepairJob.setId(1L);
        testRepairJob.setJobId("job-001");
        testRepairJob.setMemory(testMemory);
        testRepairJob.setStrategy(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION);
        testRepairJob.setStatus(RepairJob.RepairStatus.COMPLETED);
        testRepairJob.setInitiatedBy("admin");
        testRepairJob.setCreatedAt(LocalDateTime.now());
        testRepairJob.setCompletedAt(LocalDateTime.now());

        testMemory.setMetadata(new HashMap<>());

        when(memoryRepository.save(any(Memory.class))).thenReturn(testMemory);

        // Execute
        memoryRepairService.recordRepairHistory(testRepairJob);

        // Verify
        verify(memoryRepository).save(any(Memory.class));

        ArgumentCaptor<Memory> memoryCaptor = ArgumentCaptor.forClass(Memory.class);
        verify(memoryRepository).save(memoryCaptor.capture());

        Memory savedMemory = memoryCaptor.getValue();
        assertThat(savedMemory.getMetadata()).containsKey("repair_history_1");
    }
}
