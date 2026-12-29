package com.memorytrust.core.service;

import com.memorytrust.core.entity.DurableWorkflowJob;
import com.memorytrust.core.entity.OutboxEvent;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.repository.DurableWorkflowJobRepository;
import com.memorytrust.core.repository.OutboxEventRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DurableWorkflowEngineTest {

    @Mock
    private DurableWorkflowJobRepository workflowJobRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    private DurableWorkflowEngine engine;
    private Workspace workspace;

    @BeforeEach
    void setUp() {
        engine = new DurableWorkflowEngine(workflowJobRepository, outboxEventRepository,
            workspaceRepository, kafkaTemplate);

        workspace = new Workspace();
        workspace.setId(1L);
        workspace.setName("Test Workspace");
    }

    @Test
    void testSubmitWorkflow_CreatesJobWithPendingStatus() {
        // Arrange
        String payload = "{\"memoryId\": 123}";
        DurableWorkflowJob savedJob = new DurableWorkflowJob();
        savedJob.setId(1L);
        savedJob.setWorkflowId("wf-123");
        savedJob.setStatus(DurableWorkflowJob.WorkflowStatus.PENDING);

        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(savedJob);

        // Act
        DurableWorkflowJob job = engine.submitWorkflow("MEMORY_REPAIR", payload, workspace, "repair-context", 3);

        // Assert
        assertNotNull(job);
        assertEquals("MEMORY_REPAIR", job.getWorkflowType());
        assertEquals(DurableWorkflowJob.WorkflowStatus.PENDING, job.getStatus());
        assertEquals(0, job.getAttempt());
        verify(workflowJobRepository).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testProcessWorkflow_MarksAsRunningThenCompletes() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setWorkflowType("MEMORY_REPAIR");
        job.setStatus(DurableWorkflowJob.WorkflowStatus.PENDING);
        job.setPayload("{\"memoryId\": 123}");

        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(job);

        // Act
        engine.processWorkflow(job);

        // Assert
        assertEquals(DurableWorkflowJob.WorkflowStatus.COMPLETED, job.getStatus());
        assertNotNull(job.getResult());
        assertNotNull(job.getCompletedAt());
        verify(workflowJobRepository, atLeast(2)).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testOutboxDeliveryGuarantees_PublishesUnpublishedEvents() {
        // Arrange
        OutboxEvent event1 = new OutboxEvent();
        event1.setEventId("evt-1");
        event1.setAggregateId("mem-1");
        event1.setPublished(false);

        OutboxEvent event2 = new OutboxEvent();
        event2.setEventId("evt-2");
        event2.setAggregateId("mem-2");
        event2.setPublished(false);

        List<OutboxEvent> unpublished = Arrays.asList(event1, event2);

        when(outboxEventRepository.findUnpublishedEvents()).thenReturn(unpublished);
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        engine.processOutboxEvents();

        // Assert
        verify(outboxEventRepository).findUnpublishedEvents();
        verify(outboxEventRepository, times(2)).save(any(OutboxEvent.class));
        verify(kafkaTemplate, times(2)).send(anyString(), anyString(), any());
    }

    @Test
    void testIdempotentProcessing_ProcessingSameworkflowTwiceIsIdempotent() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setWorkflowType("MEMORY_REPAIR");
        job.setStatus(DurableWorkflowJob.WorkflowStatus.COMPLETED);
        job.setResult("Already completed");

        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(job);

        // Act
        engine.processWorkflow(job);

        // Assert - should not process already completed workflows
        verify(workflowJobRepository, never()).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testRetryBehavior_ExponentialBackoff() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setWorkflowType("MEMORY_REPAIR");
        job.setStatus(DurableWorkflowJob.WorkflowStatus.PENDING);
        job.setAttempt(0);
        job.setMaxRetries(3);
        job.setInitialDelayMs(1000L);
        job.setBackoffMultiplier(2L);

        // Act
        job.scheduleRetry();

        // Assert
        assertNotNull(job.getNextRetryAt());
        assertTrue(job.getNextRetryAt().isAfter(LocalDateTime.now()));
    }

    @Test
    void testRetryBehavior_RespectsMaxRetries() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setStatus(DurableWorkflowJob.WorkflowStatus.FAILED);
        job.setAttempt(3);
        job.setMaxRetries(3);

        // Act
        boolean shouldRetry = job.shouldRetry();

        // Assert
        assertFalse(shouldRetry);
    }

    @Test
    void testDeadLetterQueueHandling_MovesFailedJobsToDeadLetter() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setStatus(DurableWorkflowJob.WorkflowStatus.FAILED);
        job.setAttempt(3);
        job.setMaxRetries(3);

        // Act
        job.moveToDeadLetter("Max retries exceeded");

        // Assert
        assertEquals(DurableWorkflowJob.WorkflowStatus.DEAD_LETTER, job.getStatus());
        assertEquals("Max retries exceeded", job.getDeadLetterReason());
        assertNotNull(job.getCompletedAt());
    }

    @Test
    void testCompensationLogic_RollsBackFailedWorkflows() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setWorkflowType("MEMORY_REPAIR");
        job.setStatus(DurableWorkflowJob.WorkflowStatus.RUNNING);

        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(job);

        // Act
        engine.startCompensation(job, "Workflow failed - initiating rollback");

        // Assert
        assertEquals("IN_PROGRESS", job.getCompensationStatus());
        verify(workflowJobRepository, atLeast(1)).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testRecoveryOnWorkerCrash_RecoverTimedOutWorkflows() {
        // Arrange
        DurableWorkflowJob timedOutJob = new DurableWorkflowJob();
        timedOutJob.setId(1L);
        timedOutJob.setWorkflowId("wf-123");
        timedOutJob.setStatus(DurableWorkflowJob.WorkflowStatus.RUNNING);
        timedOutJob.setStartedAt(LocalDateTime.now().minusMinutes(10));

        LocalDateTime timeoutThreshold = LocalDateTime.now().minusMinutes(5);
        when(workflowJobRepository.findTimedOutWorkflows(any(LocalDateTime.class)))
            .thenReturn(Arrays.asList(timedOutJob));
        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(timedOutJob);

        // Act
        engine.recoverFromWorkerCrash();

        // Assert
        assertEquals(DurableWorkflowJob.WorkflowStatus.RETRYING, timedOutJob.getStatus());
        verify(workflowJobRepository).findTimedOutWorkflows(any(LocalDateTime.class));
        verify(workflowJobRepository).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testPublishMemoryEvent_SavesEventToOutbox() {
        // Arrange
        OutboxEvent savedEvent = new OutboxEvent();
        savedEvent.setEventId("evt-123");
        savedEvent.setAggregateId("mem-1");
        savedEvent.setEventType("MEMORY_CREATED");

        when(outboxEventRepository.save(any(OutboxEvent.class))).thenReturn(savedEvent);

        // Act
        OutboxEvent event = engine.publishMemoryEvent("mem-1", "MEMORY_CREATED", "{}", "ws-1");

        // Assert
        assertNotNull(event);
        assertEquals("mem-1", event.getAggregateId());
        assertEquals("MEMORY_CREATED", event.getEventType());
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    void testManuallyRetryDeadLetterJob_ReturnsJobToPending() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setStatus(DurableWorkflowJob.WorkflowStatus.DEAD_LETTER);
        job.setDeadLetterReason("Max retries exceeded");

        when(workflowJobRepository.findById(1L)).thenReturn(Optional.of(job));
        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(job);

        // Act
        engine.manuallyRetryDeadLetterJob(1L);

        // Assert
        assertEquals(DurableWorkflowJob.WorkflowStatus.PENDING, job.getStatus());
        assertEquals(0, job.getAttempt());
        verify(workflowJobRepository).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testSagaPattern_CompensateMemoryRepair() {
        // Arrange
        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setId(1L);
        job.setWorkflowId("wf-123");
        job.setWorkflowType("MEMORY_REPAIR");

        when(workflowJobRepository.save(any(DurableWorkflowJob.class))).thenReturn(job);

        // Act
        engine.startCompensation(job, "Repair failed");

        // Assert
        assertNotNull(job.getCompensationStatus());
        verify(workflowJobRepository, atLeast(1)).save(any(DurableWorkflowJob.class));
    }

    @Test
    void testWorkflowHistory_RetrievesWorkflowsByDateRange() {
        // Arrange
        DurableWorkflowJob job1 = new DurableWorkflowJob();
        job1.setWorkflowId("wf-1");
        job1.setCreatedAt(LocalDateTime.now().minusDays(2));

        DurableWorkflowJob job2 = new DurableWorkflowJob();
        job2.setWorkflowId("wf-2");
        job2.setCreatedAt(LocalDateTime.now().minusDays(1));

        when(workflowJobRepository.findByWorkspaceAndDateRange(
            eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
            .thenReturn(Arrays.asList(job1, job2));

        // Act
        List<DurableWorkflowJob> history = engine.getWorkflowHistory(1L, 7);

        // Assert
        assertEquals(2, history.size());
        verify(workflowJobRepository).findByWorkspaceAndDateRange(
            eq(1L), any(LocalDateTime.class), any(LocalDateTime.class));
    }
}
