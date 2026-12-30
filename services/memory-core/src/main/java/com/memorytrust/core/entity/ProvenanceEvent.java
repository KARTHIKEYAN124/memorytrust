package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "provenance_events", indexes = {
    @Index(name = "idx_pe_memory", columnList = "memory_id"),
    @Index(name = "idx_pe_workspace", columnList = "workspace_id"),
    @Index(name = "idx_pe_event_type", columnList = "event_type"),
    @Index(name = "idx_pe_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"memory", "workspace"})
@ToString(exclude = {"memory", "workspace"})
public class ProvenanceEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String eventId;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "memory_id")
    private Memory memory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private EventType eventType;

    @Column(length = 255)
    private String actor;

    @Column(length = 255)
    private String actorType;

    @Column(columnDefinition = "TEXT")
    private String actionDescription;

    @Column(columnDefinition = "TEXT")
    private String sourceContext;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "provenance_event_metadata", joinColumns = @JoinColumn(name = "event_id"))
    @MapKeyColumn(name = "metadata_key")
    @Column(name = "metadata_value", columnDefinition = "TEXT")
    private Map<String, String> metadata = new HashMap<>();

    @Column(columnDefinition = "TEXT")
    private String oldValue;

    @Column(columnDefinition = "TEXT")
    private String newValue;

    @Column(length = 100)
    private String changeHash;

    @Column(nullable = false)
    private Boolean isVerified = false;

    @Column(length = 255)
    private String verificationMethod;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum EventType {
        MEMORY_CREATED, MEMORY_UPDATED, MEMORY_DELETED,
        MEMORY_STATUS_CHANGED, TRUST_ASSESSMENT_ADDED,
        SECURITY_INCIDENT_REPORTED, REMEDIATION_APPLIED,
        MEMORY_RETRIEVED, MEMORY_QUARANTINED,
        CONFLICT_DETECTED, REPAIR_INITIATED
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

    public void markAsVerified(String verificationMethod) {
        this.isVerified = true;
        this.verificationMethod = verificationMethod;
    }

    public static ProvenanceEvent ofMemoryCreation(Memory memory, Workspace workspace,
                                                    String actor, String actorType) {
        ProvenanceEvent event = new ProvenanceEvent();
        event.setMemory(memory);
        event.setWorkspace(workspace);
        event.setEventType(EventType.MEMORY_CREATED);
        event.setActor(actor);
        event.setActorType(actorType);
        event.setActionDescription("Memory record created");
        return event;
    }

    public static ProvenanceEvent ofMemoryUpdate(Memory memory, Workspace workspace,
                                                 String oldValue, String newValue,
                                                 String actor, String actorType) {
        ProvenanceEvent event = new ProvenanceEvent();
        event.setMemory(memory);
        event.setWorkspace(workspace);
        event.setEventType(EventType.MEMORY_UPDATED);
        event.setOldValue(oldValue);
        event.setNewValue(newValue);
        event.setActor(actor);
        event.setActorType(actorType);
        event.setActionDescription("Memory record updated");
        return event;
    }
}
