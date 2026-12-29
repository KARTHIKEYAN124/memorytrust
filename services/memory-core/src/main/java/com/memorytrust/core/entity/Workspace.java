package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "workspaces", indexes = {
    @Index(name = "idx_ws_slug", columnList = "slug"),
    @Index(name = "idx_ws_organization", columnList = "organization_id"),
    @Index(name = "idx_ws_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"organization", "users", "memories", "agentIds"})
@ToString(exclude = {"organization", "users", "memories", "agentIds"})
public class Workspace {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 255)
    private String slug;

    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private WorkspaceStatus status = WorkspaceStatus.ACTIVE;

    @ManyToMany(mappedBy = "workspaces", fetch = FetchType.LAZY)
    private Set<User> users = new HashSet<>();

    @OneToMany(mappedBy = "workspace", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Memory> memories = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "workspace_agents", joinColumns = @JoinColumn(name = "workspace_id"))
    @Column(name = "agent_id")
    private Set<String> agentIds = new HashSet<>();

    @Column(nullable = false)
    private Long totalMemories = 0L;

    @Column(nullable = false)
    private Long totalActiveMemories = 0L;

    @Column(nullable = false)
    private Long totalQuarantinedMemories = 0L;

    @Column(nullable = false)
    private Boolean vectorSearchEnabled = true;

    @Column(nullable = false)
    private Boolean semanticDeduplicationEnabled = true;

    @Column(nullable = false)
    private Integer deduplicationThreshold = 85;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column
    private LocalDateTime deletedAt;

    @Version
    private Long version;

    public enum WorkspaceStatus {
        ACTIVE, INACTIVE, MAINTENANCE, ARCHIVED
    }

    public boolean isActive() {
        return status == WorkspaceStatus.ACTIVE && deletedAt == null;
    }

    public void registerAgent(String agentId) {
        if (agentIds == null) {
            agentIds = new HashSet<>();
        }
        agentIds.add(agentId);
    }

    public void unregisterAgent(String agentId) {
        if (agentIds != null) {
            agentIds.remove(agentId);
        }
    }

    public boolean hasAgent(String agentId) {
        return agentIds != null && agentIds.contains(agentId);
    }
}
