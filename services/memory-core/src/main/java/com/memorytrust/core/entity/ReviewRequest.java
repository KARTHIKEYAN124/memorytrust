package com.memorytrust.core.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "review_requests", indexes = {
    @Index(name = "idx_review_workspace", columnList = "workspace_id"),
    @Index(name = "idx_review_status", columnList = "status"),
    @Index(name = "idx_review_priority", columnList = "priority"),
    @Index(name = "idx_review_item_id", columnList = "item_id"),
    @Index(name = "idx_review_reviewer_id", columnList = "reviewer_id"),
    @Index(name = "idx_review_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"workspace", "reviewer"})
@ToString(exclude = {"workspace", "reviewer"})
public class ReviewRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long itemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ItemType itemType;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReviewStatus status;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = true)
    private ReviewDecision decision;

    @Column(columnDefinition = "TEXT")
    private String decisionReason;

    @Column(columnDefinition = "TEXT")
    private String evidenceSummary;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(nullable = true)
    private LocalDateTime reviewedAt;

    @Column(nullable = true)
    private LocalDateTime assignedAt;

    @Column(nullable = false)
    private Integer escalationCount;

    @Column(columnDefinition = "TEXT")
    private String auditLog;

    public enum ItemType {
        MEMORY,
        CONFLICT,
        REPAIR,
        DELETION,
        EXPORT
    }

    public enum Priority {
        LOW,
        MEDIUM,
        HIGH,
        URGENT
    }

    public enum ReviewStatus {
        PENDING,
        IN_PROGRESS,
        APPROVED,
        REJECTED,
        ESCALATED,
        CANCELLED
    }

    public enum ReviewDecision {
        APPROVED,
        REJECTED,
        NEEDS_REVISION,
        ESCALATED_TO_ADMIN
    }

    @PrePersist
    public void prePersist() {
        escalationCount = 0;
        auditLog = "Created at " + LocalDateTime.now();
    }
}
