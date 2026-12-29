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
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HumanReviewServiceTest {

    @Mock
    private ReviewRequestRepository reviewRequestRepository;

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private MemoryConflictRepository memoryConflictRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private ProvenanceService provenanceService;

    @InjectMocks
    private HumanReviewService humanReviewService;

    private Workspace testWorkspace;
    private User testReviewer;
    private Memory testMemory;
    private ReviewRequest testReviewRequest;

    @BeforeEach
    void setUp() {
        testWorkspace = new Workspace();
        testWorkspace.setId(1L);
        testWorkspace.setName("Test Workspace");

        testReviewer = new User();
        testReviewer.setId(1L);
        testReviewer.setUsername("reviewer1");

        testMemory = new Memory();
        testMemory.setId(1L);
        testMemory.setContent("Test memory content");
        testMemory.setWorkspace(testWorkspace);

        testReviewRequest = new ReviewRequest();
        testReviewRequest.setId(1L);
        testReviewRequest.setItemId(1L);
        testReviewRequest.setItemType(ReviewRequest.ItemType.MEMORY);
        testReviewRequest.setWorkspace(testWorkspace);
        testReviewRequest.setPriority(ReviewRequest.Priority.MEDIUM);
        testReviewRequest.setStatus(ReviewRequest.ReviewStatus.PENDING);
        testReviewRequest.setReason("Test review");
    }

    @Test
    void testCreateReviewRequest_Success() {
        when(workspaceRepository.findById(1L)).thenReturn(Optional.of(testWorkspace));
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));
        when(reviewRequestRepository.save(any(ReviewRequest.class))).thenReturn(testReviewRequest);

        ReviewRequest result = humanReviewService.createReviewRequest(
            1L,
            ReviewRequest.ItemType.MEMORY,
            1L,
            "Test review",
            ReviewRequest.Priority.MEDIUM
        );

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getStatus()).isEqualTo(ReviewRequest.ReviewStatus.PENDING);
        verify(reviewRequestRepository, times(1)).save(any(ReviewRequest.class));
    }

    @Test
    void testCalculateReviewPriority_UrgentDeletion() {
        testReviewRequest.setItemType(ReviewRequest.ItemType.DELETION);
        testReviewRequest.setPriority(ReviewRequest.Priority.HIGH);
        testReviewRequest.setCreatedAt(LocalDateTime.now().minusHours(72));

        ReviewRequest.Priority result = humanReviewService.calculateReviewPriority(testReviewRequest);

        assertThat(result).isEqualTo(ReviewRequest.Priority.URGENT);
    }

    @Test
    void testCalculateReviewPriority_LowMemory() {
        testReviewRequest.setItemType(ReviewRequest.ItemType.MEMORY);
        testReviewRequest.setPriority(ReviewRequest.Priority.LOW);
        testReviewRequest.setCreatedAt(LocalDateTime.now().minusMinutes(10));

        ReviewRequest.Priority result = humanReviewService.calculateReviewPriority(testReviewRequest);

        assertThat(result).isEqualTo(ReviewRequest.Priority.LOW);
    }

    @Test
    void testAssignReviewer_Success() {
        when(reviewRequestRepository.findById(1L)).thenReturn(Optional.of(testReviewRequest));
        when(userRepository.findById(1L)).thenReturn(Optional.of(testReviewer));
        when(reviewRequestRepository.countAssignedToReviewer(1L, 1L, ReviewRequest.ReviewStatus.IN_PROGRESS))
            .thenReturn(5L);
        when(reviewRequestRepository.save(any(ReviewRequest.class))).thenReturn(testReviewRequest);

        ReviewRequest result = humanReviewService.assignReviewer(1L, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getReviewer()).isNotNull();
        verify(reviewRequestRepository, times(1)).save(any(ReviewRequest.class));
    }

    @Test
    void testAssignReviewer_WorkloadExceeded() {
        when(reviewRequestRepository.findById(1L)).thenReturn(Optional.of(testReviewRequest));
        when(userRepository.findById(1L)).thenReturn(Optional.of(testReviewer));
        when(reviewRequestRepository.countAssignedToReviewer(1L, 1L, ReviewRequest.ReviewStatus.IN_PROGRESS))
            .thenReturn(21L); // Exceeds max

        assertThatThrownBy(() -> humanReviewService.assignReviewer(1L, 1L))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void testApproveItem_Success() {
        testReviewRequest.setReviewer(testReviewer);
        when(reviewRequestRepository.findById(1L)).thenReturn(Optional.of(testReviewRequest));
        when(reviewRequestRepository.save(any(ReviewRequest.class))).thenReturn(testReviewRequest);

        ReviewRequest result = humanReviewService.approveItem(1L, 1L, "Looks good");

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ReviewRequest.ReviewStatus.APPROVED);
        assertThat(result.getDecision()).isEqualTo(ReviewRequest.ReviewDecision.APPROVED);
        verify(reviewRequestRepository, times(1)).save(any(ReviewRequest.class));
    }

    @Test
    void testRejectItem_Success() {
        testReviewRequest.setReviewer(testReviewer);
        when(reviewRequestRepository.findById(1L)).thenReturn(Optional.of(testReviewRequest));
        when(reviewRequestRepository.save(any(ReviewRequest.class))).thenReturn(testReviewRequest);

        ReviewRequest result = humanReviewService.rejectItem(1L, 1L, "Invalid content");

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ReviewRequest.ReviewStatus.REJECTED);
        assertThat(result.getDecision()).isEqualTo(ReviewRequest.ReviewDecision.REJECTED);
        verify(reviewRequestRepository, times(1)).save(any(ReviewRequest.class));
    }

    @Test
    void testEscalateReview_Success() {
        testReviewRequest.setEscalationCount(0);
        when(reviewRequestRepository.findById(1L)).thenReturn(Optional.of(testReviewRequest));
        when(reviewRequestRepository.save(any(ReviewRequest.class))).thenReturn(testReviewRequest);

        humanReviewService.escalateReview(1L, "Requires admin review");

        assertThat(testReviewRequest.getEscalationCount()).isGreaterThan(0);
        verify(reviewRequestRepository, times(1)).save(any(ReviewRequest.class));
    }

    @Test
    void testGenerateEvidenceSummary_Memory() {
        when(memoryRepository.findById(1L)).thenReturn(Optional.of(testMemory));

        String summary = humanReviewService.generateEvidenceSummary(1L, ReviewRequest.ItemType.MEMORY, testWorkspace);

        assertThat(summary).contains("Evidence Summary");
        assertThat(summary).contains("MEMORY");
        assertThat(summary).contains("Test memory content");
    }

    @Test
    void testGetReviewQueueSize() {
        when(reviewRequestRepository.countByWorkspaceAndStatus(1L, ReviewRequest.ReviewStatus.PENDING))
            .thenReturn(15L);

        Long result = humanReviewService.getReviewQueueSize(1L);

        assertThat(result).isEqualTo(15L);
        verify(reviewRequestRepository, times(1)).countByWorkspaceAndStatus(1L, ReviewRequest.ReviewStatus.PENDING);
    }

    @Test
    void testGetAverageReviewTimeHours() {
        when(reviewRequestRepository.calculateAverageReviewTimeHours(1L)).thenReturn(2.5);

        Double result = humanReviewService.getAverageReviewTimeHours(1L);

        assertThat(result).isEqualTo(2.5);
        verify(reviewRequestRepository, times(1)).calculateAverageReviewTimeHours(1L);
    }

    @Test
    void testRecordReviewerDecision() {
        testReviewRequest.setReviewer(testReviewer);
        testReviewRequest.setDecisionReason("Test reason");

        humanReviewService.recordReviewerDecision(testReviewRequest, ReviewRequest.ReviewDecision.APPROVED);

        assertThat(testReviewRequest.getAuditLog()).isNotNull();
        assertThat(testReviewRequest.getAuditLog()).contains("APPROVED");
    }
}
