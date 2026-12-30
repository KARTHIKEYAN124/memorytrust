package com.memorytrust.core;

import com.memorytrust.core.entity.*;
import com.memorytrust.core.repository.*;
import com.memorytrust.core.service.KnowledgeGraphService;
import com.memorytrust.core.service.MemoryRepairService;
import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;
import com.memorytrust.core.service.ProvenanceService;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

@DataJpaTest
@org.springframework.context.annotation.Import({MemoryRepairService.class, KnowledgeGraphService.class})
@ActiveProfiles("test")
class MemoryRepairIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private MemoryRepository memoryRepository;

    @Autowired
    private RepairJobRepository repairJobRepository;

    @Autowired
    private MemoryVersionRepository memoryVersionRepository;

    @Autowired
    private MemoryConflictRepository memoryConflictRepository;

    @Autowired
    private KnowledgeGraphService knowledgeGraphService;

    private MemoryRepairService memoryRepairService;
    private Workspace workspace;
    private Memory testMemory;

    @MockBean
    private ProvenanceService provenanceService;

    @MockBean
    private KafkaTemplate<String, Object> kafkaTemplate;

    @BeforeEach
    void setUp() {
        memoryRepairService = new MemoryRepairService(
            memoryRepository,
            repairJobRepository,
            memoryVersionRepository,
            null, // SecurityIncidentRepository
            null, // MemoryTrustAssessmentRepository
            knowledgeGraphService,
            provenanceService,
            kafkaTemplate
        );

        Organization organization = new Organization();
        organization.setName("Test Organization");
        organization.setSlug("repair-test-org");
        organization = entityManager.persistAndFlush(organization);
        workspace = new Workspace();
        workspace.setName("Test Workspace");
        workspace.setSlug("repair-test-workspace");
        workspace.setOrganization(organization);
        workspace.setStatus(Workspace.WorkspaceStatus.ACTIVE);
        workspace.setTotalMemories(0L);
        workspace = entityManager.persistAndFlush(workspace);

        // Create test memory
        testMemory = new Memory();
        testMemory.setExternalId("test-mem-001");
        testMemory.setWorkspace(workspace);
        testMemory.setAgentId("agent-001");
        testMemory.setContent("Original corrupted content");
        testMemory.setContentHash(DigestUtils.sha256Hex("Original corrupted content"));
        testMemory.setStatus(Memory.MemoryStatus.ACTIVE);
        testMemory.setCategory(Memory.MemoryCategory.GENERAL);
        testMemory.setTrustLevel(Memory.MemoryTrustLevel.MEDIUM);
        testMemory.setTrustScore(0.6f);
        testMemory.setMetadata(new HashMap<>());
        testMemory = entityManager.persistAndFlush(testMemory);

        // Create version history
        MemoryVersion v1 = new MemoryVersion();
        v1.setMemory(testMemory);
        v1.setVersionNumber(1);
        v1.setContent("Original good content");
        v1.setContentHash(DigestUtils.sha256Hex("Original good content"));
        v1.setChangeType(MemoryVersion.ChangeType.CREATION);
        v1.setIsCurrentVersion(false);
        v1 = entityManager.persistAndFlush(v1);

        // Create current (corrupted) version
        MemoryVersion v2 = new MemoryVersion();
        v2.setMemory(testMemory);
        v2.setVersionNumber(2);
        v2.setContent("Original corrupted content");
        v2.setContentHash(DigestUtils.sha256Hex("Original corrupted content"));
        v2.setPreviousContent("Original good content");
        v2.setPreviousHash(v1.getContentHash());
        v2.setChangeType(MemoryVersion.ChangeType.UPDATE);
        v2.setIsCurrentVersion(true);
        v2 = entityManager.persistAndFlush(v2);

        entityManager.flush();
    }

    @Test
    void testRepairCorruptedMemory_RestorePreviousVersion() {
        // Execute
        RepairJob repairJob = memoryRepairService.repairCorruptedMemory(
            testMemory.getId(),
            "Memory corrupted by injection",
            "admin"
        );

        // Verify
        assertThat(repairJob).isNotNull();
        assertThat(repairJob.getMemory().getId()).isEqualTo(testMemory.getId());
        assertThat(repairJob.getStrategy()).isIn(
            RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION,
            RepairJob.RepairStrategy.QUARANTINE_AFFECTED
        );
    }

    @Test
    void testKnowledgeGraphService_CreateMemoryNode() {
        // Execute
        knowledgeGraphService.createMemoryNode(testMemory);

        // Verify
        Memory updatedMemory = memoryRepository.findById(testMemory.getId()).orElseThrow();
        assertThat(updatedMemory.getMetadata())
            .containsKey("graph_node_created")
            .containsKey("dependency_count");
    }

    @Test
    void testKnowledgeGraphService_CreateRelationship() {
        // Create second memory
        Memory memory2 = new Memory();
        memory2.setExternalId("test-mem-002");
        memory2.setWorkspace(workspace);
        memory2.setAgentId("agent-002");
        memory2.setContent("Related content");
        memory2.setContentHash(DigestUtils.sha256Hex("Related content"));
        memory2.setStatus(Memory.MemoryStatus.ACTIVE);
        memory2.setMetadata(new HashMap<>());
        memory2 = entityManager.persistAndFlush(memory2);

        // Execute
        knowledgeGraphService.createRelationship("depends_on", testMemory, memory2);

        // Verify
        Memory updatedMemory = memoryRepository.findById(testMemory.getId()).orElseThrow();
        assertThat(updatedMemory.getMetadata())
            .containsKey("relationship_depends_on_count");
    }

    @Test
    void testKnowledgeGraphService_TrackDependencies() {
        // Create related memories
        Memory memory2 = new Memory();
        memory2.setExternalId("mem-002");
        memory2.setWorkspace(workspace);
        memory2.setAgentId("agent-002");
        memory2.setContent("Content 2");
        memory2.setContentHash(DigestUtils.sha256Hex("Content 2"));
        memory2.setStatus(Memory.MemoryStatus.ACTIVE);
        memory2 = entityManager.persistAndFlush(memory2);

        // Create conflict
        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(testMemory);
        conflict.setConflictingMemory(memory2);
        conflict.setWorkspaceId(workspace.getId());
        conflict.setConflictType(MemoryConflict.ConflictType.INCONSISTENT_FACTS);
        conflict.setSimilarityScore(0.8f);
        conflict.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
        conflict = entityManager.persistAndFlush(conflict);

        // Execute
        Set<Long> dependencies = knowledgeGraphService.trackDependencies(testMemory);

        // Verify
        assertThat(dependencies).contains(memory2.getId());
    }

    @Test
    void testKnowledgeGraphService_FindDownstreamImpact() {
        // Create dependent memories
        Memory memory2 = new Memory();
        memory2.setExternalId("mem-002");
        memory2.setWorkspace(workspace);
        memory2.setAgentId("agent-002");
        memory2.setContent("Content 2");
        memory2.setContentHash(DigestUtils.sha256Hex("Content 2"));
        memory2.setStatus(Memory.MemoryStatus.ACTIVE);
        memory2 = entityManager.persistAndFlush(memory2);

        // Create conflict: memory2 depends on testMemory
        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(memory2);
        conflict.setConflictingMemory(testMemory);
        conflict.setWorkspaceId(workspace.getId());
        conflict.setConflictType(MemoryConflict.ConflictType.INCONSISTENT_FACTS);
        conflict.setSimilarityScore(0.8f);
        conflict.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
        conflict = entityManager.persistAndFlush(conflict);

        // Execute
        Set<Long> impacts = knowledgeGraphService.findDownstreamImpact(testMemory.getId());

        // Verify
        assertThat(impacts).contains(memory2.getId());
    }

    @Test
    void testKnowledgeGraphService_InvalidateDependentMemory() {
        // Create dependent memory
        Memory memory2 = new Memory();
        memory2.setExternalId("mem-002");
        memory2.setWorkspace(workspace);
        memory2.setAgentId("agent-002");
        memory2.setContent("Content 2");
        memory2.setContentHash(DigestUtils.sha256Hex("Content 2"));
        memory2.setStatus(Memory.MemoryStatus.ACTIVE);
        memory2 = entityManager.persistAndFlush(memory2);

        // Create conflict
        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(memory2);
        conflict.setConflictingMemory(testMemory);
        conflict.setWorkspaceId(workspace.getId());
        conflict.setConflictType(MemoryConflict.ConflictType.INCONSISTENT_FACTS);
        conflict.setSimilarityScore(0.8f);
        conflict.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
        conflict = entityManager.persistAndFlush(conflict);

        // Execute
        int invalidatedCount = knowledgeGraphService.invalidateDependentMemory(testMemory.getId());

        // Verify
        assertThat(invalidatedCount).isEqualTo(1);

        Memory invalidated = memoryRepository.findById(memory2.getId()).orElseThrow();
        assertThat(invalidated.getStatus()).isEqualTo(Memory.MemoryStatus.CONTESTED);
    }

    @Test
    void testKnowledgeGraphService_RebuildGraphProjection() {
        // Execute
        int updateCount = knowledgeGraphService.rebuildGraphProjection(workspace.getId());

        // Verify
        assertThat(updateCount).isGreaterThanOrEqualTo(1);
    }

    @Test
    void testKnowledgeGraphService_DetectCycles() {
        // Create cyclic relationship
        Memory memory2 = new Memory();
        memory2.setExternalId("mem-002");
        memory2.setWorkspace(workspace);
        memory2.setAgentId("agent-002");
        memory2.setContent("Content 2");
        memory2.setContentHash(DigestUtils.sha256Hex("Content 2"));
        memory2.setStatus(Memory.MemoryStatus.ACTIVE);
        memory2 = entityManager.persistAndFlush(memory2);

        // Create bidirectional conflict
        MemoryConflict conflict1 = new MemoryConflict();
        conflict1.setPrimaryMemory(testMemory);
        conflict1.setConflictingMemory(memory2);
        conflict1.setWorkspaceId(workspace.getId());
        conflict1.setConflictType(MemoryConflict.ConflictType.INCONSISTENT_FACTS);
        conflict1.setSimilarityScore(0.8f);
        conflict1.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
        conflict1 = entityManager.persistAndFlush(conflict1);

        MemoryConflict conflict2 = new MemoryConflict();
        conflict2.setPrimaryMemory(memory2);
        conflict2.setConflictingMemory(testMemory);
        conflict2.setWorkspaceId(workspace.getId());
        conflict2.setConflictType(MemoryConflict.ConflictType.INCONSISTENT_FACTS);
        conflict2.setSimilarityScore(0.8f);
        conflict2.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
        conflict2 = entityManager.persistAndFlush(conflict2);

        // Execute
        Set<Long> cycles = knowledgeGraphService.detectCycles();

        // Verify
        assertThat(cycles).isNotEmpty();
        assertThat(cycles).contains(testMemory.getId(), memory2.getId());
    }

    @Test
    void testRepairJob_StatusTransitions() {
        // Create repair job
        RepairJob repairJob = new RepairJob();
        repairJob.setJobId("job-test-001");
        repairJob.setMemory(testMemory);
        repairJob.setWorkspace(workspace);
        repairJob.setStatus(RepairJob.RepairStatus.PENDING);
        repairJob.setStrategy(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION);
        repairJob.setOriginalContent(testMemory.getContent());
        repairJob.setOriginalContentHash(testMemory.getContentHash());
        repairJob.setProposedCorrection("Repaired content");
        repairJob.setProposedHash(DigestUtils.sha256Hex("Repaired content"));
        repairJob = entityManager.persistAndFlush(repairJob);

        // Test status transitions
        assertThat(repairJob.isPending()).isTrue();

        repairJob.markAsAwaitingApproval("approver-001");
        assertThat(repairJob.isAwaitingApproval()).isTrue();

        repairJob.approve("approver-001", "Looks good");
        assertThat(repairJob.isApproved()).isTrue();

        repairJob.markAsInProgress("executor-001");
        repairJob.markAsCompleted();
        assertThat(repairJob.isCompleted()).isTrue();
    }

    @Test
    void testRepairJobCreation_WithValidation() {
        // Create repair job
        RepairJob job = new RepairJob();
        job.setJobId(UUID.randomUUID().toString());
        job.setMemory(testMemory);
        job.setWorkspace(workspace);
        job.setStatus(RepairJob.RepairStatus.PENDING);
        job.setStrategy(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION);
        job.setOriginalContent("corrupted");
        job.setOriginalContentHash(DigestUtils.sha256Hex("corrupted"));
        job.setProposedCorrection("repaired");
        job.setProposedHash(DigestUtils.sha256Hex("repaired"));
        job.setApprovalRequired(false);
        job.setInitiatedBy("admin");

        job = entityManager.persistAndFlush(job);

        // Verify persistence
        RepairJob retrieved = repairJobRepository.findById(job.getId()).orElseThrow();
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getJobId()).isEqualTo(job.getJobId());
        assertThat(retrieved.getStrategy()).isEqualTo(RepairJob.RepairStrategy.RESTORE_PREVIOUS_VERSION);
    }
}
