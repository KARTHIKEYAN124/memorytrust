package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "repair_jobs", indexes = {
    @Index(name = "idx_rj_memory", columnList = "memory_id"),
    @Index(name = "idx_rj_workspace", columnList = "workspace_id"),
    @Index(name = "idx_rj_status", columnList = "status"),
    @Index(name = "idx_rj_strategy", columnList = "strategy"),
    @Index(name = "idx_rj_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"memory", "workspace", "relatedVersion", "relatedIncident"})
@ToString(exclude = {"memory", "workspace", "relatedVersion", "relatedIncident"})
public class RepairJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String jobId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "memory_id", nullable = false)
    private Memory memory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private RepairStatus status = RepairStatus.PENDING;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private RepairStrategy strategy;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String originalContent;

    @Column(length = 500, nullable = false)
    private String originalContentHash;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String proposedCorrection;

    @Column(length = 500, nullable = false)
    private String proposedHash;

    @Column(columnDefinition = "TEXT")
    private String evidence;

    @Column(columnDefinition = "TEXT")
    private String reasoning;

    @Column(columnDefinition = "TEXT")
    private String repairDetails;

    @Column
    private Boolean approvalRequired = false;

    @Column(length = 255)
    private String approverId;

    @Column
    private LocalDateTime approvalRequestedAt;

    @Column
    private LocalDateTime approvalRespondedAt;

    @Column(columnDefinition = "TEXT")
    private String approvalNotes;

    @Column(length = 100)
    private String initiatedBy;

    @Column(length = 100)
    private String executedBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "related_version_id")
    private MemoryVersion relatedVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "related_incident_id")
    private SecurityIncident relatedIncident;

    @Column(columnDefinition = "TEXT")
    private String executionLog;

    @Column
    private Long dependenciesRevalidatedCount = 0L;

    @Version
    private Long version;

    public enum RepairStatus {
        PENDING, AWAITING_APPROVAL, APPROVED, REJECTED, IN_PROGRESS,
        COMPLETED, FAILED, CANCELLED, ROLLED_BACK, ARCHIVED
    }

    public enum RepairStrategy {
        RESTORE_PREVIOUS_VERSION,
        CORRECT_WITH_EVIDENCE,
        SUPERSEDE_OUTDATED,
        SPLIT_MERGED_MEMORIES,
        MERGE_DUPLICATES,
        REMOVE_UNSUPPORTED_INFERENCES,
        RECALCULATE_TRUST,
        QUARANTINE_AFFECTED
    }

    public boolean isPending() {
        return status == RepairStatus.PENDING;
    }

    public boolean isAwaitingApproval() {
        return status == RepairStatus.AWAITING_APPROVAL;
    }

    public boolean isApproved() {
        return status == RepairStatus.APPROVED;
    }

    public boolean isCompleted() {
        return status == RepairStatus.COMPLETED;
    }

    public boolean isFailed() {
        return status == RepairStatus.FAILED;
    }

    public boolean requiresApproval() {
        return approvalRequired != null && approvalRequired;
    }

    public void markAsAwaitingApproval(String approverId) {
        this.status = RepairStatus.AWAITING_APPROVAL;
        this.approverId = approverId;
        this.approvalRequestedAt = LocalDateTime.now();
    }

    public void approve(String approverId, String notes) {
        this.status = RepairStatus.APPROVED;
        this.approverId = approverId;
        this.approvalRespondedAt = LocalDateTime.now();
        this.approvalNotes = notes;
    }

    public void reject(String approverId, String notes) {
        this.status = RepairStatus.REJECTED;
        this.approverId = approverId;
        this.approvalRespondedAt = LocalDateTime.now();
        this.approvalNotes = notes;
    }

    public void markAsInProgress(String executedBy) {
        this.status = RepairStatus.IN_PROGRESS;
        this.executedBy = executedBy;
    }

    public void markAsCompleted() {
        this.status = RepairStatus.COMPLETED;
        this.completedAt = LocalDateTime.now();
    }

    public void markAsFailed(String errorDetails) {
        this.status = RepairStatus.FAILED;
        this.completedAt = LocalDateTime.now();
        this.executionLog = errorDetails;
    }
}
