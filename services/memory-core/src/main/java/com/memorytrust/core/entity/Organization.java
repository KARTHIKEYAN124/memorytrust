package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "organizations", indexes = {
    @Index(name = "idx_org_slug", columnList = "slug"),
    @Index(name = "idx_org_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"workspaces", "users"})
@ToString(exclude = {"workspaces", "users"})
public class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, unique = true, length = 255)
    private String slug;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private OrgStatus status = OrgStatus.ACTIVE;

    @OneToMany(mappedBy = "organization", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Set<Workspace> workspaces = new HashSet<>();

    @ManyToMany(mappedBy = "organizations", fetch = FetchType.LAZY)
    private Set<User> users = new HashSet<>();

    @Column(nullable = false)
    private Long maxMemories = 1000000L;

    @Column(nullable = false)
    private Long maxWorkspaces = 100L;

    @Column(nullable = false)
    private Long maxUsersPerWorkspace = 1000L;

    @Column(nullable = false)
    private Integer retentionDays = 365;

    @Column(nullable = false)
    private Boolean quarantineEnabled = true;

    @Column(nullable = false)
    private Boolean provenanceTrackingEnabled = true;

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

    public enum OrgStatus {
        ACTIVE, INACTIVE, SUSPENDED, ARCHIVED
    }

    public boolean isActive() {
        return status == OrgStatus.ACTIVE && deletedAt == null;
    }
}
