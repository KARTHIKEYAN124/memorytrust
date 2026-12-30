package com.memorytrust.core.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "deletion_requests", indexes = {
    @Index(name = "idx_deletion_workspace", columnList = "workspace_id"),
    @Index(name = "idx_deletion_user_id", columnList = "user_id"),
    @Index(name = "idx_deletion_status", columnList = "status"),
    @Index(name = "idx_deletion_memory_id", columnList = "memory_id"),
    @Index(name = "idx_deletion_created_at", columnList = "created_at"),
    @Index(name = "idx_deletion_completed_at", columnList = "completed_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"workspace", "user"})
@ToString(exclude = {"workspace", "user"})
public class DeletionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = true)
    private Long memoryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeletionType deletionType;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_entity_id")
    private User user;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeletionStatus status;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(nullable = true)
    private LocalDateTime completedAt;

    @Column(nullable = true)
    private LocalDateTime verifiedAt;

    @Column(columnDefinition = "TEXT")
    private String evidence;

    @Column(columnDefinition = "TEXT")
    private String remainingLimitations;

    @Column
    private Long derivedMemoriesCount;

    @Column
    private Long memoryCopiesCount;

    @Column(columnDefinition = "TEXT")
    private String cacheInvalidationStatus;

    @Column
    private Boolean cachesCleaned;

    @Column
    private Boolean backupsProcessed;

    @Column(columnDefinition = "TEXT")
    private String failureReason;

    @Column
    private Integer retryCount;

    @Transient
    private Long itemsFailedCount;

    @Column(nullable = true)
    private LocalDateTime nextRetryAt;

    public enum DeletionType {
        SOFT_DELETE,      // Mark as deleted but keep data
        HARD_DELETE,      // Completely remove data
        EXPORT_DELETE,    // Export first then delete
        RETENTION_DELETE  // Auto-delete aged data
    }

    public enum DeletionStatus {
        PENDING,
        AUTHORIZED,
        IN_PROGRESS,
        COMPLETED,
        FAILED,
        PARTIALLY_COMPLETED,
        PENDING_VERIFICATION
    }

    @PrePersist
    public void prePersist() {
        cachesCleaned = false;
        backupsProcessed = false;
        retryCount = 0;
    }
}
