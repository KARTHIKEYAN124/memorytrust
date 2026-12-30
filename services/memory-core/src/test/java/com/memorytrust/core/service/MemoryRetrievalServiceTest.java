package com.memorytrust.core.service;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.ProvenanceEvent;
import com.memorytrust.core.entity.Workspace;
import org.springframework.kafka.core.KafkaTemplate;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.ProvenanceEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemoryRetrievalServiceTest {

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private ProvenanceEventRepository provenanceEventRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private MemoryRetrievalService memoryRetrievalService;

    private Memory testMemory;

    @BeforeEach
    void setUp() {
        Workspace workspace = new Workspace();
        workspace.setId(1L);
        testMemory = new Memory();
        testMemory.setWorkspace(workspace);
        testMemory.setId(1L);
        testMemory.setExternalId("mem-001");
        testMemory.setContent("Test memory content");
        testMemory.setSummary("Test summary");
        testMemory.setStatus(Memory.MemoryStatus.ACTIVE);
        testMemory.setTrustScore(0.85f);
        testMemory.setTrustLevel(Memory.MemoryTrustLevel.HIGH);
        testMemory.setCategory(Memory.MemoryCategory.GENERAL);
        testMemory.setCreatedAt(LocalDateTime.now());
        testMemory.setUpdatedAt(LocalDateTime.now());
    }

    @Test
    void testGetMemoryById_Success() {
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));

        MemoryDTO result = memoryRetrievalService.getMemoryById(1L, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getExternalId()).isEqualTo("mem-001");
    }

    @Test
    void testGetMemoryById_NotFound() {
        when(memoryRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memoryRetrievalService.getMemoryById(1L, 1L))
            .isInstanceOf(Exception.class);
    }

    @Test
    void testGetMemoryByExternalId_Success() {
        when(memoryRepository.findByExternalIdAndWorkspaceId("mem-001", 1L))
            .thenReturn(Optional.of(testMemory));

        MemoryDTO result = memoryRetrievalService.getMemoryByExternalId("mem-001", 1L);

        assertThat(result).isNotNull();
        assertThat(result.getExternalId()).isEqualTo("mem-001");
    }

    @Test
    void testGetWorkspaceMemories() {
        List<Memory> memories = new ArrayList<>();
        memories.add(testMemory);
        Page<Memory> page = new PageImpl<>(memories);
        Pageable pageable = PageRequest.of(0, 20);

        when(memoryRepository.findByWorkspaceAndStatus(1L, Memory.MemoryStatus.ACTIVE, pageable))
            .thenReturn(page);

        Page<MemoryDTO> result = memoryRetrievalService.getWorkspaceMemories(1L, pageable);

        assertThat(result).isNotEmpty();
        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    void testGetMemoriesByAgent() {
        List<Memory> memories = new ArrayList<>();
        memories.add(testMemory);

        when(memoryRepository.findByWorkspaceAndAgentWithStatuses(
            eq(1L), eq("agent-001"), any()))
            .thenReturn(memories);

        List<MemoryDTO> result = memoryRetrievalService.getMemoriesByAgent(1L, "agent-001");

        assertThat(result).hasSize(1);
    }

    @Test
    void testGetMemoriesByTag() {
        testMemory.setTags(new HashSet<>(List.of("tag1", "tag2")));
        List<Memory> memories = new ArrayList<>();
        memories.add(testMemory);
        Page<Memory> page = new PageImpl<>(memories);
        Pageable pageable = PageRequest.of(0, 20);

        when(memoryRepository.findByWorkspaceAndTag(1L, "tag1", pageable))
            .thenReturn(page);

        Page<MemoryDTO> result = memoryRetrievalService.getMemoriesByTag(1L, "tag1", pageable);

        assertThat(result).isNotEmpty();
    }

    @Test
    void testGetMemoriesByTrustLevel() {
        List<Memory> memories = new ArrayList<>();
        memories.add(testMemory);
        Page<Memory> page = new PageImpl<>(memories);
        Pageable pageable = PageRequest.of(0, 20);

        when(memoryRepository.findByWorkspaceAndTrustLevel(1L, Memory.MemoryTrustLevel.HIGH, pageable))
            .thenReturn(page);

        Page<MemoryDTO> result = memoryRetrievalService.getMemoriesByTrustLevel(
            1L, Memory.MemoryTrustLevel.HIGH, pageable);

        assertThat(result).isNotEmpty();
    }

    @Test
    void testGetHighTrustMemories() {
        List<Memory> memories = new ArrayList<>();
        memories.add(testMemory);
        Page<Memory> page = new PageImpl<>(memories);
        Pageable pageable = PageRequest.of(0, 20);

        when(memoryRepository.findHighTrustMemories(1L, 0.7f, pageable))
            .thenReturn(page);

        Page<MemoryDTO> result = memoryRetrievalService.getHighTrustMemories(1L, 0.7f, pageable);

        assertThat(result).isNotEmpty();
    }

    @Test
    void testGetActiveMemories() {
        List<Memory> memories = new ArrayList<>();
        memories.add(testMemory);

        when(memoryRepository.findActiveMemoriesByWorkspace(eq(1L), any(), any()))
            .thenReturn(memories);

        List<MemoryDTO> result = memoryRetrievalService.getActiveMemories(1L);

        assertThat(result).hasSize(1);
    }

    @Test
    void testGetExpiredMemories() {
        List<Memory> memories = new ArrayList<>();
        Memory expiredMemory = new Memory();
        expiredMemory.setId(2L);
        expiredMemory.setExternalId("mem-002");
        expiredMemory.setWorkspace(testMemory.getWorkspace());
        expiredMemory.setStatus(Memory.MemoryStatus.EXPIRED);
        expiredMemory.setCategory(Memory.MemoryCategory.GENERAL);
        expiredMemory.setTrustLevel(Memory.MemoryTrustLevel.UNVERIFIED);
        expiredMemory.setExpiresAt(LocalDateTime.now().minusHours(1));
        memories.add(expiredMemory);

        when(memoryRepository.findExpiredMemories(eq(1L), any(), any()))
            .thenReturn(memories);

        List<MemoryDTO> result = memoryRetrievalService.getExpiredMemories(1L);

        assertThat(result).hasSize(1);
    }

    @Test
    void testGetMemoryAuditTrail() {
        List<ProvenanceEvent> events = new ArrayList<>();
        ProvenanceEvent event = new ProvenanceEvent();
        event.setId(1L);
        event.setEventType(ProvenanceEvent.EventType.MEMORY_CREATED);
        event.setActor("system");
        events.add(event);

        when(provenanceEventRepository.findByMemoryIdOrderByCreatedDesc(1L)).thenReturn(events);

        List<ProvenanceEvent> result = memoryRetrievalService.getMemoryAuditTrail(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getEventType()).isEqualTo(ProvenanceEvent.EventType.MEMORY_CREATED);
    }
}
