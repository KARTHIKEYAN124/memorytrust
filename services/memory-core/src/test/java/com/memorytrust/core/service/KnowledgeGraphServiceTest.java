package com.memorytrust.core.service;

import com.memorytrust.core.entity.*;
import com.memorytrust.core.repository.MemoryConflictRepository;
import com.memorytrust.core.repository.MemoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeGraphServiceTest {

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private MemoryConflictRepository memoryConflictRepository;

    @InjectMocks
    private KnowledgeGraphService knowledgeGraphService;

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
        testMemory.setMetadata(new HashMap<>());
    }

    @Test
    void testCreateMemoryNode_Success() {
        // Execute
        knowledgeGraphService.createMemoryNode(testMemory);

        // Verify
        assertThat(testMemory.getMetadata())
            .containsKey("graph_node_created")
            .containsKey("dependency_count")
            .containsKey("dependent_count");

        assertThat(testMemory.getMetadata().get("dependency_count")).isEqualTo("0");
        assertThat(testMemory.getMetadata().get("dependent_count")).isEqualTo("0");
    }

    @Test
    void testCreateRelationship_Success() {
        // Setup
        Memory targetMemory = new Memory();
        targetMemory.setId(2L);
        targetMemory.setExternalId("mem-002");
        targetMemory.setWorkspace(testWorkspace);

        testMemory.setMetadata(new HashMap<>());
        targetMemory.setMetadata(new HashMap<>());

        when(memoryConflictRepository.findByMemoryAndRelatedMemory(testMemory, targetMemory))
            .thenReturn(new ArrayList<>());
        when(memoryConflictRepository.save(any(MemoryConflict.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // Execute
        knowledgeGraphService.createRelationship("depends_on", testMemory, targetMemory);

        // Verify
        assertThat(testMemory.getMetadata()).containsKey("relationship_depends_on_count");
        assertThat(testMemory.getMetadata().get("relationship_depends_on_count")).isEqualTo("1");

        verify(memoryConflictRepository).save(any(MemoryConflict.class));
    }

    @Test
    void testCreateRelationship_SelfReference() {
        // Execute
        knowledgeGraphService.createRelationship("relates_to", testMemory, testMemory);

        // Verify - no interaction with repository
        verify(memoryConflictRepository, never()).save(any(MemoryConflict.class));
    }

    @Test
    void testTrackDependencies_WithConflicts() {
        // Setup
        Memory dependency = new Memory();
        dependency.setId(2L);

        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(testMemory);
        conflict.setConflictingMemory(dependency);

        when(memoryConflictRepository.findByMemory(testMemory)).thenReturn(List.of(conflict));
        when(memoryConflictRepository.findByRelatedMemory(testMemory)).thenReturn(new ArrayList<>());

        // Execute
        Set<Long> dependencies = knowledgeGraphService.trackDependencies(testMemory);

        // Verify
        assertThat(dependencies).contains(2L);
        assertThat(dependencies).hasSize(1);
    }

    @Test
    void testTrackDependencies_Empty() {
        // Setup
        when(memoryConflictRepository.findByMemory(testMemory)).thenReturn(new ArrayList<>());
        when(memoryConflictRepository.findByRelatedMemory(testMemory)).thenReturn(new ArrayList<>());

        // Execute
        Set<Long> dependencies = knowledgeGraphService.trackDependencies(testMemory);

        // Verify
        assertThat(dependencies).isEmpty();
    }

    @Test
    void testFindDownstreamImpact_SingleLevel() {
        // Setup
        Memory dependentMemory = new Memory();
        dependentMemory.setId(2L);
        dependentMemory.setWorkspace(testWorkspace);

        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(dependentMemory);
        conflict.setConflictingMemory(testMemory);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(memoryRepository.findById(2L)).thenReturn(Optional.of(dependentMemory));
        when(memoryConflictRepository.findByRelatedMemory(testMemory)).thenReturn(List.of(conflict));
        when(memoryConflictRepository.findByRelatedMemory(dependentMemory)).thenReturn(new ArrayList<>());

        // Execute
        Set<Long> impacts = knowledgeGraphService.findDownstreamImpact(1L);

        // Verify
        assertThat(impacts).contains(2L);
    }

    @Test
    void testFindDownstreamImpact_MultipleLevels() {
        // Setup
        Memory dependency1 = new Memory();
        dependency1.setId(2L);
        dependency1.setWorkspace(testWorkspace);

        Memory dependency2 = new Memory();
        dependency2.setId(3L);
        dependency2.setWorkspace(testWorkspace);

        MemoryConflict conflict1 = new MemoryConflict();
        conflict1.setPrimaryMemory(dependency1);
        conflict1.setConflictingMemory(testMemory);

        MemoryConflict conflict2 = new MemoryConflict();
        conflict2.setPrimaryMemory(dependency2);
        conflict2.setConflictingMemory(dependency1);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(memoryRepository.findById(2L)).thenReturn(Optional.of(dependency1));
        when(memoryRepository.findById(3L)).thenReturn(Optional.of(dependency2));
        when(memoryConflictRepository.findByRelatedMemory(testMemory)).thenReturn(List.of(conflict1));
        when(memoryConflictRepository.findByRelatedMemory(dependency1)).thenReturn(List.of(conflict2));
        when(memoryConflictRepository.findByRelatedMemory(dependency2)).thenReturn(new ArrayList<>());

        // Execute
        Set<Long> impacts = knowledgeGraphService.findDownstreamImpact(1L);

        // Verify
        assertThat(impacts).contains(2L, 3L);
    }

    @Test
    void testInvalidateDependentMemory_Success() {
        // Setup
        Memory dependentMemory = new Memory();
        dependentMemory.setId(2L);
        dependentMemory.setStatus(Memory.MemoryStatus.ACTIVE);
        dependentMemory.setWorkspace(testWorkspace);

        MemoryConflict conflict = new MemoryConflict();
        conflict.setPrimaryMemory(dependentMemory);
        conflict.setConflictingMemory(testMemory);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(memoryConflictRepository.findByRelatedMemory(testMemory)).thenReturn(List.of(conflict));
        when(memoryRepository.save(any(Memory.class))).thenReturn(dependentMemory);

        // Execute
        int invalidatedCount = knowledgeGraphService.invalidateDependentMemory(1L);

        // Verify
        assertThat(invalidatedCount).isEqualTo(1);

        verify(memoryRepository).save(any(Memory.class));
    }

    @Test
    void testRebuildGraphProjection_Success() {
        // Setup
        List<Memory> memories = List.of(testMemory);
        when(memoryRepository.findByWorkspaceId(1L)).thenReturn(memories);
        when(memoryConflictRepository.findByMemory_Workspace_Id(1L)).thenReturn(new ArrayList<>());
        when(memoryRepository.save(any(Memory.class))).thenReturn(testMemory);

        // Execute
        int updateCount = knowledgeGraphService.rebuildGraphProjection(1L);

        // Verify
        assertThat(updateCount).isEqualTo(1);

        verify(memoryRepository).save(any(Memory.class));
        verify(memoryConflictRepository).deleteAll(any());
    }

    @Test
    void testDetectCycles_NoCycles() {
        // Setup
        Memory memory1 = new Memory();
        memory1.setId(1L);

        Memory memory2 = new Memory();
        memory2.setId(2L);

        when(memoryRepository.findAll()).thenReturn(List.of(memory1, memory2));
        when(memoryConflictRepository.findByMemory(memory1)).thenReturn(new ArrayList<>());
        when(memoryConflictRepository.findByMemory(memory2)).thenReturn(new ArrayList<>());

        // Execute
        Set<Long> cycles = knowledgeGraphService.detectCycles();

        // Verify
        assertThat(cycles).isEmpty();
    }

    @Test
    void testDetectCycles_WithCycle() {
        // Setup
        Memory memory1 = new Memory();
        memory1.setId(1L);

        Memory memory2 = new Memory();
        memory2.setId(2L);

        MemoryConflict conflict1 = new MemoryConflict();
        conflict1.setPrimaryMemory(memory1);
        conflict1.setConflictingMemory(memory2);

        MemoryConflict conflict2 = new MemoryConflict();
        conflict2.setPrimaryMemory(memory2);
        conflict2.setConflictingMemory(memory1);

        when(memoryRepository.findAll()).thenReturn(List.of(memory1, memory2));
        when(memoryConflictRepository.findByMemory(memory1)).thenReturn(List.of(conflict1));
        when(memoryConflictRepository.findByMemory(memory2)).thenReturn(List.of(conflict2));

        // Execute
        Set<Long> cycles = knowledgeGraphService.detectCycles();

        // Verify
        assertThat(cycles).isNotEmpty();
        assertThat(cycles).contains(1L, 2L);
    }

    @Test
    void testGetGraphStatistics_Success() {
        // Setup
        List<Memory> memories = List.of(testMemory);
        List<MemoryConflict> conflicts = new ArrayList<>();

        when(memoryRepository.findByWorkspaceId(1L)).thenReturn(memories);
        when(memoryConflictRepository.findByMemory_Workspace_Id(1L)).thenReturn(conflicts);
        when(memoryRepository.findAll()).thenReturn(memories);
        when(memoryConflictRepository.findByMemory(any())).thenReturn(new ArrayList<>());

        // Execute
        Map<String, Object> stats = knowledgeGraphService.getGraphStatistics(1L);

        // Verify
        assertThat(stats)
            .containsKey("total_nodes")
            .containsKey("total_edges")
            .containsKey("nodes_in_cycles")
            .containsKey("average_degree");

        assertThat(stats.get("total_nodes")).isEqualTo(1);
        assertThat(stats.get("total_edges")).isEqualTo(0);
    }
}
