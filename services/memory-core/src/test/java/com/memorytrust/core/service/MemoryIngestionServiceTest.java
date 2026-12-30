package com.memorytrust.core.service;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryVersion;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.MemoryVersionRepository;
import com.memorytrust.core.repository.MemoryTrustAssessmentRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemoryIngestionServiceTest {

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private MemoryVersionRepository memoryVersionRepository;

    @Mock
    private MemoryTrustAssessmentRepository memoryTrustAssessmentRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private MemoryIngestionService memoryIngestionService;

    private Workspace workspace;
    private MemoryDTO.MemoryCreateRequest createRequest;

    @BeforeEach
    void setUp() {
        workspace = new Workspace();
        workspace.setId(1L);
        workspace.setName("Test Workspace");
        workspace.setStatus(Workspace.WorkspaceStatus.ACTIVE);
        workspace.setTotalMemories(0L);

        createRequest = new MemoryDTO.MemoryCreateRequest();
        createRequest.externalId = "mem-001";
        createRequest.workspaceId = 1L;
        createRequest.agentId = "agent-001";
        createRequest.content = "Test memory content";
        createRequest.summary = "Test summary";
        createRequest.sourceContext = "test-context";
    }

    @Test
    void testIngestMemory_Success() {
        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(workspace));
        when(memoryRepository.findByExternalIdAndWorkspaceId("mem-001", 1L)).thenReturn(Optional.empty());

        Memory savedMemory = new Memory();
        savedMemory.setId(1L);
        savedMemory.setExternalId("mem-001");
        savedMemory.setWorkspace(workspace);
        savedMemory.setAgentId("agent-001");
        savedMemory.setContent("Test memory content");
        savedMemory.setStatus(Memory.MemoryStatus.CANDIDATE);

        when(memoryRepository.save(any(Memory.class))).thenReturn(savedMemory);
        when(memoryVersionRepository.save(any(MemoryVersion.class))).thenReturn(new MemoryVersion());

        Memory result = memoryIngestionService.ingestMemory(createRequest);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getExternalId()).isEqualTo("mem-001");
        assertThat(result.getStatus()).isEqualTo(Memory.MemoryStatus.CANDIDATE);

        verify(memoryRepository).save(any(Memory.class));
        verify(workspaceRepository).save(workspace);
        verify(memoryVersionRepository).save(any(MemoryVersion.class));
    }

    @Test
    void testIngestMemory_WorkspaceNotFound() {
        when(workspaceRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memoryIngestionService.ingestMemory(createRequest))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Workspace not found");

        verify(memoryRepository, never()).save(any());
    }

    @Test
    void testIngestMemory_InactiveWorkspace() {
        workspace.setStatus(Workspace.WorkspaceStatus.INACTIVE);
        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(workspace));

        assertThatThrownBy(() -> memoryIngestionService.ingestMemory(createRequest))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Workspace is not active");

        verify(memoryRepository, never()).save(any());
    }

    @Test
    void testValidateMemory_Success() {
        Memory memory = new Memory();
        memory.setId(1L);
        memory.setStatus(Memory.MemoryStatus.VALIDATING);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(memory));
        when(memoryRepository.save(any(Memory.class))).thenReturn(memory);

        memoryIngestionService.validateMemory(1L, true);

        verify(memoryRepository).save(argThat(m -> m.getStatus() == Memory.MemoryStatus.ACTIVE));
    }

    @Test
    void testValidateMemory_Rejected() {
        Memory memory = new Memory();
        memory.setId(1L);
        memory.setStatus(Memory.MemoryStatus.VALIDATING);

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(memory));
        when(memoryRepository.save(any(Memory.class))).thenReturn(memory);

        memoryIngestionService.validateMemory(1L, false);

        verify(memoryRepository).save(argThat(m -> m.getStatus() == Memory.MemoryStatus.REJECTED));
    }

    @Test
    void testGetMemory_Success() {
        Memory memory = new Memory();
        memory.setId(1L);
        memory.setExternalId("mem-001");

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(memory));

        Memory result = memoryIngestionService.getMemory(1L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void testGetMemory_NotFound() {
        when(memoryRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memoryIngestionService.getMemory(1L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Memory not found");
    }
}
