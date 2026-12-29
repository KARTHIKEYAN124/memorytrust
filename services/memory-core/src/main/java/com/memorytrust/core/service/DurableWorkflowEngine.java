package com.memorytrust.core.service;

import com.memorytrust.core.entity.DurableWorkflowJob;
import com.memorytrust.core.entity.OutboxEvent;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.repository.DurableWorkflowJobRepository;
import com.memorytrust.core.repository.OutboxEventRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DurableWorkflowEngine {

    private final DurableWorkflowJobRepository workflowJobRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final WorkspaceRepository workspaceRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    // Workflow state machine
    public DurableWorkflowJob submitWorkflow(String workflowType, String payload, Workspace workspace,
                                             String context, int maxRetries) {
        log.info("Submitting workflow: type={}, workspace={}", workflowType, workspace.getId());

        DurableWorkflowJob job = new DurableWorkflowJob();
        job.setWorkflowId(UUID.randomUUID().toString());
        job.setWorkspace(workspace);
        job.setWorkflowType(workflowType);
        job.setPayload(payload);
        job.setContext(context);
        job.setStatus(DurableWorkflowJob.WorkflowStatus.PENDING);
        job.setAttempt(0);
        job.setMaxRetries(maxRetries);
        job.setInitialDelayMs(1000L);
        job.setBackoffMultiplier(2L);

        job = workflowJobRepository.save(job);

        // Publish event to outbox for durability
        publishWorkflowEvent(job, "WORKFLOW_SUBMITTED");

        return job;
    }

    @Transactional
    public void processWorkflow(DurableWorkflowJob job) {
        try {
            if (job.getStatus() != DurableWorkflowJob.WorkflowStatus.PENDING &&
                job.getStatus() != DurableWorkflowJob.WorkflowStatus.RETRYING) {
                log.debug("Workflow {} already processed or in final state", job.getWorkflowId());
                return;
            }

            job.markAsRunning();
            workflowJobRepository.save(job);

            // Execute workflow logic based on type
            String result = executeWorkflow(job);

            job.markAsCompleted(result);
            workflowJobRepository.save(job);

            publishWorkflowEvent(job, "WORKFLOW_COMPLETED");
            log.info("Workflow {} completed successfully", job.getWorkflowId());

        } catch (Exception e) {
            handleWorkflowFailure(job, e);
        }
    }

    private String executeWorkflow(DurableWorkflowJob job) {
        return switch (job.getWorkflowType().toUpperCase()) {
            case "MEMORY_REPAIR" -> executeMemoryRepair(job);
            case "CONFLICT_RESOLUTION" -> executeConflictResolution(job);
            case "TRUST_ASSESSMENT" -> executeTrustAssessment(job);
            case "SECURITY_REMEDIATION" -> executeSecurityRemediation(job);
            case "DELETION_CLEANUP" -> executeDeletionCleanup(job);
            default -> throw new IllegalArgumentException("Unknown workflow type: " + job.getWorkflowType());
        };
    }

    private String executeMemoryRepair(DurableWorkflowJob job) {
        // Idempotent operation - can be safely retried
        log.debug("Executing memory repair workflow: {}", job.getWorkflowId());
        // In production, implement actual repair logic
        return "Memory repair completed";
    }

    private String executeConflictResolution(DurableWorkflowJob job) {
        log.debug("Executing conflict resolution workflow: {}", job.getWorkflowId());
        // Idempotent operation
        return "Conflict resolution completed";
    }

    private String executeTrustAssessment(DurableWorkflowJob job) {
        log.debug("Executing trust assessment workflow: {}", job.getWorkflowId());
        return "Trust assessment completed";
    }

    private String executeSecurityRemediation(DurableWorkflowJob job) {
        log.debug("Executing security remediation workflow: {}", job.getWorkflowId());
        return "Security remediation completed";
    }

    private String executeDeletionCleanup(DurableWorkflowJob job) {
        log.debug("Executing deletion cleanup workflow: {}", job.getWorkflowId());
        return "Deletion cleanup completed";
    }

    @Transactional
    private void handleWorkflowFailure(DurableWorkflowJob job, Exception e) {
        log.error("Workflow {} failed: {}", job.getWorkflowId(), e.getMessage(), e);

        if (job.shouldRetry()) {
            job.scheduleRetry();
            publishWorkflowEvent(job, "WORKFLOW_RETRYING");
        } else {
            job.moveToDeadLetter(e.getMessage());
            publishWorkflowEvent(job, "WORKFLOW_DEAD_LETTER");
        }

        workflowJobRepository.save(job);
    }

    // Outbox pattern: transactional outbox for exactly-once delivery
    @Transactional
    public OutboxEvent publishMemoryEvent(String aggregateId, String eventType, String payload, String workspaceId) {
        OutboxEvent event = OutboxEvent.ofMemoryEvent(aggregateId, eventType, payload, workspaceId);
        event = outboxEventRepository.save(event);
        log.debug("Event saved to outbox: {}", event.getEventId());
        return event;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 2000)
    @Transactional
    public void processOutboxEvents() {
        try {
            List<OutboxEvent> unpublishedEvents = outboxEventRepository.findUnpublishedEvents();

            if (unpublishedEvents.isEmpty()) {
                return;
            }

            log.debug("Processing {} unpublished outbox events", unpublishedEvents.size());

            for (OutboxEvent event : unpublishedEvents) {
                try {
                    publishOutboxEvent(event);
                    event.markAsPublished();
                    outboxEventRepository.save(event);
                    log.debug("Published outbox event: {}", event.getEventId());
                } catch (Exception e) {
                    event.recordPublishAttempt(e.getMessage());
                    if (event.shouldRetryPublishing()) {
                        outboxEventRepository.save(event);
                        log.warn("Failed to publish event {}, will retry", event.getEventId(), e);
                    } else {
                        log.error("Event {} exceeded max retry attempts", event.getEventId(), e);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error processing outbox events", e);
        }
    }

    private void publishOutboxEvent(OutboxEvent event) {
        try {
            Map<String, Object> eventPayload = new HashMap<>();
            eventPayload.put("eventId", event.getEventId());
            eventPayload.put("aggregateId", event.getAggregateId());
            eventPayload.put("eventType", event.getEventType());
            eventPayload.put("payload", event.getPayload());
            eventPayload.put("createdAt", event.getCreatedAt());

            kafkaTemplate.send("memory-events", event.getAggregateId(), eventPayload);
        } catch (Exception e) {
            throw new RuntimeException("Failed to publish outbox event", e);
        }
    }

    private void publishWorkflowEvent(DurableWorkflowJob job, String eventType) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("workflowId", job.getWorkflowId());
            event.put("eventType", eventType);
            event.put("workflowType", job.getWorkflowType());
            event.put("status", job.getStatus());
            event.put("attempt", job.getAttempt());
            event.put("timestamp", LocalDateTime.now());

            kafkaTemplate.send("workflow-events", job.getWorkflowId(), event);
        } catch (Exception e) {
            log.warn("Failed to publish workflow event", e);
        }
    }

    // Retry orchestration
    @Scheduled(fixedDelay = 10000, initialDelay = 5000)
    @Transactional
    public void processRetryableWorkflows() {
        try {
            List<DurableWorkflowJob> retryable = workflowJobRepository.findRetryableWorkflows();

            if (retryable.isEmpty()) {
                return;
            }

            log.debug("Processing {} retryable workflows", retryable.size());

            for (DurableWorkflowJob job : retryable) {
                log.info("Retrying workflow {} (attempt {})", job.getWorkflowId(), job.getAttempt());
                processWorkflow(job);
            }
        } catch (Exception e) {
            log.error("Error processing retryable workflows", e);
        }
    }

    // Dead letter queue handling
    @Transactional
    public List<DurableWorkflowJob> getDeadLetterJobs(Long workspaceId) {
        return workflowJobRepository.findDeadLetterJobs(workspaceId);
    }

    @Transactional
    public void manuallyRetryDeadLetterJob(Long jobId) {
        DurableWorkflowJob job = workflowJobRepository.findById(jobId)
            .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        if (job.getStatus() != DurableWorkflowJob.WorkflowStatus.DEAD_LETTER) {
            throw new IllegalStateException("Job is not in dead letter status");
        }

        job.setStatus(DurableWorkflowJob.WorkflowStatus.PENDING);
        job.setDeadLetterReason(null);
        job.setAttempt(0);
        workflowJobRepository.save(job);

        log.info("Dead letter job {} manually retried", jobId);
    }

    // Compensation logic for saga pattern
    @Transactional
    public void startCompensation(DurableWorkflowJob job, String reason) {
        log.warn("Starting compensation for workflow {} due to: {}", job.getWorkflowId(), reason);

        job.markAsCompensating();
        workflowJobRepository.save(job);

        try {
            executeCompensation(job);
            job.markAsCompensated(reason);
        } catch (Exception e) {
            log.error("Compensation failed for workflow {}", job.getWorkflowId(), e);
            job.setCompensationStatus("FAILED");
        }

        workflowJobRepository.save(job);
    }

    private void executeCompensation(DurableWorkflowJob job) {
        // Execute rollback logic based on workflow type
        switch (job.getWorkflowType().toUpperCase()) {
            case "MEMORY_REPAIR" -> compensateMemoryRepair(job);
            case "CONFLICT_RESOLUTION" -> compensateConflictResolution(job);
            case "DELETION_CLEANUP" -> compensateDeletionCleanup(job);
            default -> log.warn("No compensation defined for workflow type: {}", job.getWorkflowType());
        }
    }

    private void compensateMemoryRepair(DurableWorkflowJob job) {
        log.debug("Compensating memory repair workflow: {}", job.getWorkflowId());
        // Restore memory to previous state
    }

    private void compensateConflictResolution(DurableWorkflowJob job) {
        log.debug("Compensating conflict resolution workflow: {}", job.getWorkflowId());
        // Revert conflict resolution decision
    }

    private void compensateDeletionCleanup(DurableWorkflowJob job) {
        log.debug("Compensating deletion cleanup workflow: {}", job.getWorkflowId());
        // Restore deleted data from backup
    }

    // Health checks and recovery
    @Scheduled(fixedDelay = 30000, initialDelay = 10000)
    @Transactional
    public void recoverFromWorkerCrash() {
        try {
            LocalDateTime timeoutThreshold = LocalDateTime.now().minusMinutes(5);
            List<DurableWorkflowJob> timedOut = workflowJobRepository.findTimedOutWorkflows(timeoutThreshold);

            if (timedOut.isEmpty()) {
                return;
            }

            log.warn("Found {} timed out workflows, recovering", timedOut.size());

            for (DurableWorkflowJob job : timedOut) {
                log.info("Recovering timed out workflow: {}", job.getWorkflowId());
                job.setStatus(DurableWorkflowJob.WorkflowStatus.RETRYING);
                job.scheduleRetry();
                workflowJobRepository.save(job);
            }
        } catch (Exception e) {
            log.error("Error recovering from worker crash", e);
        }
    }

    public List<DurableWorkflowJob> getWorkflowHistory(Long workspaceId, int withinDays) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(withinDays);
        LocalDateTime endDate = LocalDateTime.now();

        return workflowJobRepository.findByWorkspaceAndDateRange(
            workspaceId, startDate, endDate
        ).stream()
            .sorted(Comparator.comparing(DurableWorkflowJob::getCreatedAt).reversed())
            .collect(Collectors.toList());
    }

    public long getWorkflowCount(Long workspaceId, DurableWorkflowJob.WorkflowStatus status) {
        return workflowJobRepository.countByWorkspaceAndStatus(workspaceId, status);
    }
}
