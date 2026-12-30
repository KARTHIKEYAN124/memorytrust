package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "memory_audit_logs", indexes = {
    @Index(name = "idx_audit_memory", columnList = "memory_id"),
    @Index(name = "idx_audit_workspace", columnList = "workspace_id"),
    @Index(name = "idx_audit_user", columnList = "user_id"),
    @Index(name = "idx_audit_action", columnList = "action"),
    @Index(name = "idx_audit_created_at", columnList = "created_at"),
    @Index(name = "idx_audit_resource_type", columnList = "resource_type")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode
@ToString
public class MemoryAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String auditId;

    @Column(length = 100)
    private String memoryId;

    @Column(nullable = false, length = 100)
    private String workspaceId;

    @Column(nullable = false, length = 100)
    private String userId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(nullable = false, length = 50)
    private String resourceType;

    @Column(length = 100)
    private String resourceId;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String oldValue;

    @Column(columnDefinition = "TEXT")
    private String newValue;

    @Column(length = 255)
    private String ipAddress;

    @Column(length = 255)
    private String userAgent;

    @Column(length = 100)
    private String status;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "audit_log_metadata", joinColumns = @JoinColumn(name = "log_id"))
    @MapKeyColumn(name = "metadata_key")
    @Column(name = "metadata_value", columnDefinition = "TEXT")
    private Map<String, String> metadata = new HashMap<>();

    @Column(nullable = false)
    private Boolean immutable = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Version
    private Long version;

    public enum AuditAction {
        CREATE, READ, UPDATE, DELETE, EXPORT, QUARANTINE, RESTORE,
        VERIFY, INHERIT_PERMISSIONS, GRANT_ACCESS, REVOKE_ACCESS,
        CHANGE_STATUS, ASSESS_TRUST, DETECT_CONFLICT, REPAIR
    }

    public enum ResourceType {
        MEMORY, WORKSPACE, USER, ACCESS_CONTROL, SECURITY_INCIDENT,
        TRUST_ASSESSMENT, PROVENANCE_EVENT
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

    public static MemoryAuditLog ofMemoryAccess(String memoryId, String workspaceId, String userId,
                                                 String action, String description,
                                                 String ipAddress, String userAgent) {
        MemoryAuditLog log = new MemoryAuditLog();
        log.setAuditId(UUID.randomUUID().toString());
        log.setMemoryId(memoryId);
        log.setWorkspaceId(workspaceId);
        log.setUserId(userId);
        log.setAction(action);
        log.setResourceType(ResourceType.MEMORY.name());
        log.setResourceId(memoryId);
        log.setDescription(description);
        log.setIpAddress(ipAddress);
        log.setUserAgent(userAgent);
        log.setStatus("SUCCESS");
        log.setImmutable(true);
        return log;
    }

    public static MemoryAuditLog ofAccessControl(String workspaceId, String userId,
                                                  String action, String description,
                                                 String ipAddress, String userAgent) {
        MemoryAuditLog log = new MemoryAuditLog();
        log.setAuditId(UUID.randomUUID().toString());
        log.setWorkspaceId(workspaceId);
        log.setUserId(userId);
        log.setAction(action);
        log.setResourceType(ResourceType.ACCESS_CONTROL.name());
        log.setDescription(description);
        log.setIpAddress(ipAddress);
        log.setUserAgent(userAgent);
        log.setStatus("SUCCESS");
        log.setImmutable(true);
        return log;
    }
}
