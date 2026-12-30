package com.memorytrust.core.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "retention_policies", indexes = {
    @Index(name = "idx_retention_org_id", columnList = "organization_id"),
    @Index(name = "idx_retention_data_type", columnList = "data_type"),
    @Index(name = "idx_retention_active", columnList = "active")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"organization"})
@ToString(exclude = {"organization"})
public class RetentionPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", insertable = false, updatable = false)
    private Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DataType dataType;

    @Column(nullable = false)
    private Integer retentionDays;

    @Column(nullable = false)
    private Boolean autoDelete;

    @Column(nullable = false)
    private Boolean active;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeletionSchedule deletionSchedule;

    @Column
    private Integer gracePeriodDays;

    @Column
    private Boolean requiresApproval;

    @Column(columnDefinition = "TEXT")
    private String description;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime lastExecutedAt;

    @Column
    private LocalDateTime nextExecutionAt;

    @Column(columnDefinition = "TEXT")
    private String executionLog;

    @Column
    private Long itemsDeletedCount;

    @Column
    private Long itemsFailedCount;

    public enum DataType {
        ALL_MEMORIES,
        SUPERSEDED_MEMORIES,
        EXPIRED_MEMORIES,
        REJECTED_MEMORIES,
        CONFLICTED_MEMORIES,
        TEMPORARY_EXPORTS,
        AUDIT_LOGS,
        SESSION_DATA
    }

    public enum DeletionSchedule {
        IMMEDIATE,         // Delete immediately after retention period
        DAILY,            // Once daily
        WEEKLY,           // Once weekly
        MONTHLY,          // Once monthly
        QUARTERLY,        // Once quarterly
        MANUAL            // Manual execution only
    }

    @PrePersist
    public void prePersist() {
        gracePeriodDays = 7;
        requiresApproval = false;
        itemsDeletedCount = 0L;
        itemsFailedCount = 0L;
    }
}
