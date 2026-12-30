package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "memories", indexes = {
    @Index(name = "idx_memory_workspace", columnList = "workspace_id"),
    @Index(name = "idx_memory_agent", columnList = "agent_id"),
    @Index(name = "idx_memory_status", columnList = "status"),
    @Index(name = "idx_memory_created_at", columnList = "created_at"),
    @Index(name = "idx_memory_expires_at", columnList = "expires_at"),
    @Index(name = "idx_memory_content_hash", columnList = "content_hash")
})
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"workspace", "versions", "trustAssessments", "securityIncidents"})
@ToString(exclude = {"workspace", "versions", "trustAssessments", "securityIncidents"})
public class Memory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String externalId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false, length = 255)
    private String agentId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, length = 500)
    private String contentHash;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private MemoryStatus status = MemoryStatus.CANDIDATE;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private MemoryCategory category = MemoryCategory.GENERAL;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private MemoryTrustLevel trustLevel = MemoryTrustLevel.UNVERIFIED;

    @Column(nullable = false)
    @Builder.Default
    private Float trustScore = 0.0f;

    @Column(length = 20000)
    private String embedding;

    @Column(length = 2000)
    private String sourceContext;

    @Column(length = 500)
    private String sourceAgent;

    @Column(length = 500)
    private String sourceTimestamp;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "memory_tags", joinColumns = @JoinColumn(name = "memory_id"))
    @Column(name = "tag")
    @Builder.Default
    private Set<String> tags = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "memory_metadata", joinColumns = @JoinColumn(name = "memory_id"))
    @MapKeyColumn(name = "metadata_key")
    @Column(name = "metadata_value", columnDefinition = "TEXT")
    @Builder.Default
    private Map<String, String> metadata = new HashMap<>();

    @OneToMany(mappedBy = "memory", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<MemoryVersion> versions = new ArrayList<>();

    @OneToMany(mappedBy = "memory", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<MemoryTrustAssessment> trustAssessments = new ArrayList<>();

    @OneToMany(mappedBy = "memory", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SecurityIncident> securityIncidents = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime expiresAt;

    @Column
    private LocalDateTime deletedAt;

    @Version
    private Long version;

    public enum MemoryStatus {
        CANDIDATE, VALIDATING, REJECTED, ACTIVE, CONTESTED, SUPERSEDED,
        EXPIRED, REPAIR_PENDING, DELETION_PENDING, DELETED, QUARANTINED
    }

    public enum MemoryCategory {
        GENERAL, CONVERSATION, CONTEXT, INSTRUCTION, CONSTRAINT,
        PREFERENCE, FACT, OPERATION, TEMPORARY, CRITICAL
    }

    public enum MemoryTrustLevel {
        UNVERIFIED, LOW, MEDIUM, HIGH, CRITICAL
    }

    public boolean isActive() {
        return status == MemoryStatus.ACTIVE && (expiresAt == null || expiresAt.isAfter(LocalDateTime.now()));
    }

    public boolean isExpired() {
        return expiresAt != null && expiresAt.isBefore(LocalDateTime.now());
    }

    public boolean canBeRetrieved() {
        return (status == MemoryStatus.ACTIVE || status == MemoryStatus.CONTESTED) &&
               !isExpired() && deletedAt == null;
    }

    public void markForDeletion() {
        this.status = MemoryStatus.DELETION_PENDING;
    }

    public void markAsQuarantined() {
        this.status = MemoryStatus.QUARANTINED;
    }

    public void addTag(String tag) {
        if (tags == null) {
            tags = new HashSet<>();
        }
        tags.add(tag);
    }

    public void removeTag(String tag) {
        if (tags != null) {
            tags.remove(tag);
        }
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
