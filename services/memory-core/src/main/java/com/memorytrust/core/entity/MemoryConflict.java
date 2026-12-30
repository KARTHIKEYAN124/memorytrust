package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "memory_conflicts", indexes = {
    @Index(name = "idx_conflict_primary_memory", columnList = "primary_memory_id"),
    @Index(name = "idx_conflict_conflicting_memory", columnList = "conflicting_memory_id"),
    @Index(name = "idx_conflict_workspace", columnList = "workspace_id"),
    @Index(name = "idx_conflict_status", columnList = "status"),
    @Index(name = "idx_conflict_created_at", columnList = "detected_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"primaryMemory", "conflictingMemory"})
@ToString(exclude = {"primaryMemory", "conflictingMemory"})
public class MemoryConflict {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "primary_memory_id", nullable = false)
    private Memory primaryMemory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conflicting_memory_id", nullable = false)
    private Memory conflictingMemory;

    @Column(nullable = false)
    private Long workspaceId;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ConflictType conflictType;

    @Column(nullable = false)
    private Float similarityScore;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ConflictStatus status = ConflictStatus.UNRESOLVED;

    @Column
    @Enumerated(EnumType.STRING)
    private ResolutionStrategy resolutionStrategy;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String analysisDetails;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime detectedAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime resolvedAt;

    @Column(length = 500)
    private String resolutionRationale;

    @Version
    private Long version;

    public enum ConflictType {
        DIRECT_CONTRADICTION, SEMANTIC_SIMILARITY, TEMPORAL_CONFLICT,
        CONTENT_SUPERSEDED, INCONSISTENT_FACTS, VERSION_MISMATCH, UNKNOWN
    }

    public enum ConflictStatus {
        UNRESOLVED, RESOLVED, IGNORED, ESCALATED, AUTO_RESOLVED
    }

    public enum ResolutionStrategy {
        RETAIN_PRIMARY, RETAIN_CONFLICTING, MERGE, SUPERSEDE, MARK_EXPIRED,
        MANUAL_REVIEW, AUTO_DEDUP, CUSTOM
    }

    public void markResolved(ResolutionStrategy strategy, String rationale) {
        this.status = ConflictStatus.RESOLVED;
        this.resolutionStrategy = strategy;
        this.resolutionRationale = rationale;
        this.resolvedAt = LocalDateTime.now();
    }

    public void markIgnored() {
        this.status = ConflictStatus.IGNORED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void escalateForReview() {
        this.status = ConflictStatus.ESCALATED;
    }
}
