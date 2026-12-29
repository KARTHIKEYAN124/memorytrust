package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "security_incidents", indexes = {
    @Index(name = "idx_si_memory", columnList = "memory_id"),
    @Index(name = "idx_si_workspace", columnList = "workspace_id"),
    @Index(name = "idx_si_severity", columnList = "severity"),
    @Index(name = "idx_si_status", columnList = "status"),
    @Index(name = "idx_si_created_at", columnList = "created_at")
})
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"memory", "workspace"})
@ToString(exclude = {"memory", "workspace"})
public class SecurityIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String incidentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "memory_id")
    private Memory memory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private IncidentType type;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Severity severity;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private IncidentStatus status = IncidentStatus.OPEN;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(columnDefinition = "TEXT")
    private String evidence;

    @Column(columnDefinition = "TEXT")
    private String detectionMethod;

    @Column(length = 255)
    private String detectedBy;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "incident_affected_memories", joinColumns = @JoinColumn(name = "incident_id"))
    @Column(name = "memory_id")
    @Builder.Default
    private Set<Long> affectedMemoryIds = new HashSet<>();

    @Column(columnDefinition = "TEXT")
    private String remediationSteps;

    @Column(nullable = false)
    @Builder.Default
    private Boolean quarantineApplied = false;

    @Column
    private LocalDateTime quarantineStartedAt;

    @Column
    private LocalDateTime quarantineResolvedAt;

    @Column(length = 500)
    private String remediatedBy;

    @Column(columnDefinition = "TEXT")
    private String investigationNotes;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime resolvedAt;

    @Version
    private Long version;

    public enum IncidentType {
        UNAUTHORIZED_ACCESS, DATA_POISONING, PROMPT_INJECTION, CONTRADICTION,
        HALLUCINATION, INCONSISTENCY, DELETION_ANOMALY, EXTERNAL_MODIFICATION,
        SUSPICIOUS_PATTERN, CONFIGURATION_BREACH
    }

    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL
    }

    public enum IncidentStatus {
        OPEN, INVESTIGATING, QUARANTINED, REMEDIATED, RESOLVED, DISMISSED, ARCHIVED
    }

    public void markAsQuarantined() {
        this.status = IncidentStatus.QUARANTINED;
        this.quarantineApplied = true;
        this.quarantineStartedAt = LocalDateTime.now();
    }

    public void markAsResolved(String remediationSteps, String remediatedBy) {
        this.status = IncidentStatus.RESOLVED;
        this.remediationSteps = remediationSteps;
        this.remediatedBy = remediatedBy;
        this.resolvedAt = LocalDateTime.now();
        if (quarantineApplied) {
            this.quarantineResolvedAt = LocalDateTime.now();
        }
    }

    public void addAffectedMemory(Long memoryId) {
        if (affectedMemoryIds == null) {
            affectedMemoryIds = new HashSet<>();
        }
        affectedMemoryIds.add(memoryId);
    }

    public boolean isOpen() {
        return status == IncidentStatus.OPEN || status == IncidentStatus.INVESTIGATING;
    }

    public boolean isCritical() {
        return severity == Severity.CRITICAL;
    }
}
