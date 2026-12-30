package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "durable_workflow_jobs", indexes = {
    @Index(name = "idx_workflow_status", columnList = "status"),
    @Index(name = "idx_workflow_created_at", columnList = "created_at"),
    @Index(name = "idx_workflow_next_retry", columnList = "next_retry_at"),
    @Index(name = "idx_workflow_workspace", columnList = "workspace_id")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"workspace"})
@ToString(exclude = {"workspace"})
public class DurableWorkflowJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String workflowId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private WorkflowStatus status = WorkflowStatus.PENDING;

    @Column(nullable = false, length = 100)
    private String workflowType;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Column(columnDefinition = "TEXT")
    private String context;

    @Column(columnDefinition = "TEXT")
    private String result;

    @Column(nullable = false)
    private Integer attempt = 0;

    @Column(nullable = false)
    private Integer maxRetries = 3;

    @Column(nullable = false)
    private Long backoffMultiplier = 2L;

    @Column(nullable = false)
    private Long initialDelayMs = 1000L;

    @Column
    private String deadLetterReason;

    @Column(columnDefinition = "TEXT")
    private String deadLetterPayload;

    @Column
    private String compensationStatus;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "workflow_job_metadata", joinColumns = @JoinColumn(name = "job_id"))
    @MapKeyColumn(name = "metadata_key")
    @Column(name = "metadata_value", columnDefinition = "TEXT")
    private Map<String, String> metadata = new HashMap<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime startedAt;

    @Column
    private LocalDateTime completedAt;

    @Column
    private LocalDateTime nextRetryAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    public enum WorkflowStatus {
        PENDING, RUNNING, COMPLETED, FAILED, RETRYING, DEAD_LETTER, COMPENSATING, COMPENSATED
    }

    public boolean shouldRetry() {
        return attempt < maxRetries && (status == WorkflowStatus.FAILED || status == WorkflowStatus.RETRYING);
    }

    public void markAsRunning() {
        this.status = WorkflowStatus.RUNNING;
        this.startedAt = LocalDateTime.now();
    }

    public void markAsCompleted(String result) {
        this.status = WorkflowStatus.COMPLETED;
        this.completedAt = LocalDateTime.now();
        this.result = result;
    }

    public void markAsFailed(String reason) {
        this.status = WorkflowStatus.FAILED;
        this.attempt++;

        if (shouldRetry()) {
            scheduleRetry();
        } else {
            moveToDeadLetter(reason);
        }
    }

    public void scheduleRetry() {
        this.status = WorkflowStatus.RETRYING;
        long delayMs = initialDelayMs * (long) Math.pow(backoffMultiplier, attempt);
        this.nextRetryAt = LocalDateTime.now().plusNanos(delayMs * 1_000_000);
    }

    public void moveToDeadLetter(String reason) {
        this.status = WorkflowStatus.DEAD_LETTER;
        this.deadLetterReason = reason;
        this.deadLetterPayload = this.payload;
        this.completedAt = LocalDateTime.now();
    }

    public void markAsCompensating() {
        this.status = WorkflowStatus.COMPENSATING;
        this.compensationStatus = "IN_PROGRESS";
    }

    public void markAsCompensated(String reason) {
        this.status = WorkflowStatus.COMPENSATED;
        this.compensationStatus = "COMPLETED";
        this.completedAt = LocalDateTime.now();
    }

    public void setMetadata(String key, String value) {
        if (metadata == null) {
            metadata = new HashMap<>();
        }
        metadata.put(key, value);
    }

    public String getMetadata(String key) {
        return metadata != null ? metadata.get(key) : null;
    }
}
