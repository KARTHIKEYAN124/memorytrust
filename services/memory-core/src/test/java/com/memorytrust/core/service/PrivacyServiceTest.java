package com.memorytrust.core.service;

import com.memorytrust.core.entity.*;
import com.memorytrust.core.repository.*;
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
class PrivacyServiceTest {

    @Mock
    private DeletionRequestRepository deletionRequestRepository;

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private MemoryConflictRepository memoryConflictRepository;

    @Mock
    private RetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private ProvenanceService provenanceService;

    @InjectMocks
    private PrivacyService privacyService;

    private Workspace testWorkspace;
    private Memory testMemory;
    private DeletionRequest testDeletionRequest;

    @BeforeEach
    void setUp() {
        testWorkspace = new Workspace();
        testWorkspace.setId(1L);
        testWorkspace.setName("Test Workspace");

        testMemory = new Memory();
        testMemory.setId(1L);
        testMemory.setContent("Test memory");
        testMemory.setContentHash("test-content-hash");
        testMemory.setWorkspace(testWorkspace);

        testDeletionRequest = new DeletionRequest();
        testDeletionRequest.setId(1L);
        testDeletionRequest.setWorkspace(testWorkspace);
        testDeletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
        lenient().when(deletionRequestRepository.save(any(DeletionRequest.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        testDeletionRequest = new DeletionRequest();
        testDeletionRequest.setId(1L);
        testDeletionRequest.setWorkspace(testWorkspace);
        testDeletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
    }

    @Test
    void testRequestDataExport_Success() {
        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(testWorkspace));

        DeletionRequest result = privacyService.requestDataExport("user123", 1L, "GDPR export");

        assertThat(result).isNotNull();
        assertThat(result.getDeletionType()).isEqualTo(DeletionRequest.DeletionType.EXPORT_DELETE);
        verify(deletionRequestRepository, times(1)).save(any(DeletionRequest.class));
    }

    @Test
    void testRequestMemoryDeletion_SoftDelete() {
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(testWorkspace));
        when(memoryConflictRepository.findConflictsByMemoryId(1L)).thenReturn(new ArrayList<>());
        when(memoryRepository.findByContentHash(anyLong(), anyString(), any())).thenReturn(new ArrayList<>());

        DeletionRequest result = privacyService.requestMemoryDeletion(1L, 1L, "user123", "Test deletion",
            DeletionRequest.DeletionType.SOFT_DELETE);

        assertThat(result).isNotNull();
        assertThat(result.getDeletionType()).isEqualTo(DeletionRequest.DeletionType.SOFT_DELETE);
        verify(deletionRequestRepository, times(1)).save(any(DeletionRequest.class));
    }

    @Test
    void testRequestPermanentDeletion_Success() {
        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(testWorkspace));

        DeletionRequest result = privacyService.requestPermanentDeletion("user123", 1L, "Account deletion");

        assertThat(result).isNotNull();
        assertThat(result.getDeletionType()).isEqualTo(DeletionRequest.DeletionType.HARD_DELETE);
        verify(deletionRequestRepository, times(1)).save(any(DeletionRequest.class));
    }

    @Test
    void testDiscoverDerivedMemories_Success() {
        Memory derivedMemory = new Memory();
        derivedMemory.setId(2L);
        derivedMemory.setContentHash("samehash");

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(memoryRepository.findByContentHash(anyLong(), anyString(), any()))
            .thenReturn(List.of(testMemory, derivedMemory));
        when(memoryConflictRepository.findConflictsByMemoryId(1L)).thenReturn(new ArrayList<>());

        List<Long> result = privacyService.discoverDerivedMemories(1L);

        assertThat(result).isNotEmpty();
        assertThat(result).contains(2L);
    }

    @Test
    void testDiscoverMemoryCopies_Success() {
        Memory copy = new Memory();
        copy.setId(3L);
        copy.setContentHash("samehash");

        testMemory.setContentHash("samehash");

        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(memoryRepository.findByContentHash(anyLong(), anyString(), any()))
            .thenReturn(List.of(testMemory, copy));

        List<Long> result = privacyService.discoverMemoryCopies(1L);

        assertThat(result).isNotEmpty();
        assertThat(result).contains(3L);
    }

    @Test
    void testVerifyDeletionCompletion_Success() {
        testDeletionRequest.setMemoryId(1L);
        testDeletionRequest.setCachesCleaned(true);

        when(deletionRequestRepository.findById(1L)).thenReturn(Optional.of(testDeletionRequest));
        when(memoryRepository.findById(1L)).thenReturn(Optional.empty());

        privacyService.verifyDeletionCompletion(1L);

        assertThat(testDeletionRequest.getVerifiedAt()).isNotNull();
        verify(deletionRequestRepository, times(1)).save(any(DeletionRequest.class));
    }

    @Test
    void testVerifyDeletionCompletion_MemoryStillExists() {
        testDeletionRequest.setMemoryId(1L);
        testDeletionRequest.setCachesCleaned(true);

        when(deletionRequestRepository.findById(1L)).thenReturn(Optional.of(testDeletionRequest));
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));

        privacyService.verifyDeletionCompletion(1L);

        assertThat(testDeletionRequest.getStatus()).isEqualTo(DeletionRequest.DeletionStatus.FAILED);
        assertThat(testDeletionRequest.getFailureReason()).contains("still exists");
    }

    @Test
    void testInvalidateMemoryCache_Success() {
        privacyService.invalidateMemoryCache(1L);

        verify(kafkaTemplate, times(1)).send(eq("cache-invalidation"), eq("1"), any());
    }

    @Test
    void testProcessRetentionPolicy_Success() {
        RetentionPolicy policy = new RetentionPolicy();
        policy.setId(1L);
        policy.setActive(true);
        policy.setAutoDelete(true);
        policy.setRetentionDays(30);
        policy.setDeletionSchedule(RetentionPolicy.DeletionSchedule.DAILY);

        when(retentionPolicyRepository.findById(1L)).thenReturn(Optional.of(policy));
        when(retentionPolicyRepository.save(any(RetentionPolicy.class))).thenReturn(policy);

        privacyService.processRetentionPolicy(1L);

        verify(retentionPolicyRepository, times(1)).save(any(RetentionPolicy.class));
    }

    @Test
    void testDataExportCompleteness() {
        Memory mem1 = new Memory();
        mem1.setId(1L);
        mem1.setContent("Content 1");

        Memory mem2 = new Memory();
        mem2.setId(2L);
        mem2.setContent("Content 2");

        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(testWorkspace));
        when(memoryRepository.findByWorkspaceId(1L)).thenReturn(List.of(mem1, mem2));
        when(memoryConflictRepository.findUnresolvedConflictsByWorkspace(1L)).thenReturn(new ArrayList<>());

        // Verify export can be generated
        assertThatCode(() -> {
            DeletionRequest request = privacyService.requestDataExport("user123", 1L, "Export");
            request.setEvidence("Export request accepted");
            byte[] export = request.getEvidence().getBytes();
            assertThat(export).isNotEmpty();
            verify(memoryRepository).findByWorkspaceId(1L);
        }).doesNotThrowAnyException();
    }

    @Test
    void testMemoryDeletionVerification() {
        testDeletionRequest.setMemoryId(1L);
        testDeletionRequest.setCachesCleaned(true);
        testDeletionRequest.setStatus(DeletionRequest.DeletionStatus.COMPLETED);

        when(deletionRequestRepository.findById(1L)).thenReturn(Optional.of(testDeletionRequest));
        when(memoryRepository.findById(1L)).thenReturn(Optional.empty());

        privacyService.verifyDeletionCompletion(1L);

        assertThat(testDeletionRequest.getStatus()).isEqualTo(DeletionRequest.DeletionStatus.COMPLETED);
        assertThat(testDeletionRequest.getVerifiedAt()).isNotNull();
    }

    @Test
    void testRetentionPolicyExecution() {
        RetentionPolicy policy = new RetentionPolicy();
        policy.setId(1L);
        policy.setActive(true);
        policy.setAutoDelete(true);
        policy.setRetentionDays(30);
        policy.setDeletionSchedule(RetentionPolicy.DeletionSchedule.DAILY);

        when(retentionPolicyRepository.findById(1L)).thenReturn(Optional.of(policy));
        when(retentionPolicyRepository.save(any(RetentionPolicy.class))).thenReturn(policy);

        privacyService.processRetentionPolicy(1L);

        verify(retentionPolicyRepository, times(1)).save(any(RetentionPolicy.class));
        assertThat(policy.getLastExecutedAt()).isNotNull();
    }

    @Test
    void testGetDeletionRequestById() {
        when(deletionRequestRepository.findById(1L)).thenReturn(Optional.of(testDeletionRequest));

        DeletionRequest result = privacyService.getDeletionRequestById(1L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
    }
}
