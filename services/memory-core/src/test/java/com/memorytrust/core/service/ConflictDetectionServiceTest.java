package com.memorytrust.core.service;

import com.memorytrust.core.dto.ConflictDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryConflict;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.repository.MemoryConflictRepository;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConflictDetectionServiceTest {

    @Mock
    private MemoryConflictRepository memoryConflictRepository;

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private ConflictDetectionService conflictDetectionService;

    private Memory memory1;
    private Memory memory2;
    private Workspace workspace;
    private MemoryConflict conflict;

    @BeforeEach
    void setUp() {
        workspace = new Workspace();
        workspace.setId(1L);
        workspace.setName("Test Workspace");

        memory1 = new Memory();
        memory1.setId(1L);
        memory1.setExternalId("mem-001");
        memory1.setContent("Test content 1");
        memory1.setWorkspace(workspace);
        memory1.setStatus(Memory.MemoryStatus.ACTIVE);

        memory2 = new Memory();
        memory2.setId(2L);
        memory2.setExternalId("mem-002");
        memory2.setContent("Test content 2");
        memory2.setWorkspace(workspace);
        memory2.setStatus(Memory.MemoryStatus.ACTIVE);

        conflict = new MemoryConflict();
        conflict.setId(1L);
        conflict.setPrimaryMemory(memory1);
        conflict.setConflictingMemory(memory2);
        conflict.setWorkspaceId(1L);
        conflict.setConflictType(MemoryConflict.ConflictType.SEMANTIC_SIMILARITY);
        conflict.setSimilarityScore(0.85f);
        conflict.setStatus(MemoryConflict.ConflictStatus.UNRESOLVED);
    }

    @Test
    void testDetectAndCreateConflict_Success() {
        when(memoryConflictRepository.save(any(MemoryConflict.class))).thenReturn(conflict);

        MemoryConflict result = conflictDetectionService.detectAndCreateConflict(memory1, memory2, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getPrimaryMemory().getId()).isEqualTo(1L);
        assertThat(result.getConflictingMemory().getId()).isEqualTo(2L);
        verify(memoryConflictRepository, times(1)).save(any(MemoryConflict.class));
    }

    @Test
    void testGetConflictsByMemory() {
        List<MemoryConflict> conflicts = new ArrayList<>();
        conflicts.add(conflict);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(memory1));
        when(memoryConflictRepository.findConflictsByMemoryId(1L)).thenReturn(conflicts);

        List<ConflictDTO.ConflictResponse> result = conflictDetectionService.getConflictsByMemory(1L);

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(0).getSimilarityScore()).isEqualTo(0.85f);
    }

    @Test
    void testResolveConflict_RetainPrimary() {
        when(memoryConflictRepository.findById(1L)).thenReturn(Optional.of(conflict));
        when(memoryRepository.save(any(Memory.class))).thenReturn(memory2);

        ConflictDTO.ResolutionRequest request = new ConflictDTO.ResolutionRequest();
        request.setConflictId(1L);
        request.setStrategy("RETAIN_PRIMARY");
        request.setRationale("Primary memory is more accurate");

        ConflictDTO.ResolutionResponse response = conflictDetectionService.resolveConflict(1L, request);

        assertThat(response).isNotNull();
        assertThat(response.getConflictId()).isEqualTo(1L);
        assertThat(response.getStrategy()).isEqualTo("RETAIN_PRIMARY");
        assertThat(response.getStatus()).isEqualTo("RESOLVED");
        verify(memoryConflictRepository, times(1)).save(any(MemoryConflict.class));
    }

    @Test
    void testResolveConflict_AlreadyResolved() {
        conflict.setStatus(MemoryConflict.ConflictStatus.RESOLVED);
        when(memoryConflictRepository.findById(1L)).thenReturn(Optional.of(conflict));

        ConflictDTO.ResolutionRequest request = new ConflictDTO.ResolutionRequest();
        request.setConflictId(1L);
        request.setStrategy("RETAIN_PRIMARY");

        assertThatThrownBy(() -> conflictDetectionService.resolveConflict(1L, request))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("already resolved");
    }

    @Test
    void testIgnoreConflict() {
        when(memoryConflictRepository.findById(1L)).thenReturn(Optional.of(conflict));

        conflictDetectionService.ignoreConflict(1L);

        assertThat(conflict.getStatus()).isEqualTo(MemoryConflict.ConflictStatus.IGNORED);
        verify(memoryConflictRepository, times(1)).save(conflict);
    }

    @Test
    void testAnalyzeMemoryConflicts() {
        List<MemoryConflict> conflicts = new ArrayList<>();
        MemoryConflict c1 = new MemoryConflict();
        c1.setPrimaryMemory(memory1);
        c1.setConflictingMemory(memory2);
        c1.setConflictType(MemoryConflict.ConflictType.SEMANTIC_SIMILARITY);
        c1.setSimilarityScore(0.85f);
        MemoryConflict c2 = new MemoryConflict();
        c2.setPrimaryMemory(memory1);
        c2.setConflictingMemory(memory2);
        c2.setConflictType(MemoryConflict.ConflictType.SEMANTIC_SIMILARITY);
        c2.setSimilarityScore(0.75f);
        conflicts.add(c1);
        conflicts.add(c2);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(memory1));
        when(memoryConflictRepository.findConflictsByMemoryId(1L)).thenReturn(conflicts);

        ConflictDTO.ConflictAnalysis analysis = conflictDetectionService.analyzeMemoryConflicts(1L);

        assertThat(analysis).isNotNull();
        assertThat(analysis.getConflictCount()).isEqualTo(2);
        assertThat(analysis.getAverageSimilarity()).isEqualTo(0.8f);
    }

    @Test
    void testGetUnresolvedConflicts() {
        List<MemoryConflict> unresolvedConflicts = new ArrayList<>();
        unresolvedConflicts.add(conflict);

        when(memoryConflictRepository.findUnresolvedConflictsByWorkspace(1L)).thenReturn(unresolvedConflicts);

        List<ConflictDTO.ConflictResponse> result = conflictDetectionService.getUnresolvedConflicts(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo("UNRESOLVED");
    }

    @Test
    void testGetConflictStatistics() {
        when(memoryConflictRepository.countByWorkspace(1L)).thenReturn(10L);
        when(memoryConflictRepository.countUnresolvedByWorkspace(1L)).thenReturn(3L);
        when(memoryConflictRepository.getAverageSimilarityByWorkspace(1L)).thenReturn(Optional.of(0.8f));

        ConflictDTO.ConflictStatistics stats = conflictDetectionService.getConflictStatistics(1L);

        assertThat(stats).isNotNull();
        assertThat(stats.getTotalConflicts()).isEqualTo(10);
        assertThat(stats.getUnresolvedConflicts()).isEqualTo(3);
        assertThat(stats.getResolvedConflicts()).isEqualTo(7);
        assertThat(stats.getAverageConflictScore()).isEqualTo(0.8f);
    }
}
