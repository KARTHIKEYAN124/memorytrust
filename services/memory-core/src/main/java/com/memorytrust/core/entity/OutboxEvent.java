package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "outbox_events", indexes = {
    @Index(name = "idx_outbox_published", columnList = "published"),
    @Index(name = "idx_outbox_created_at", columnList = "created_at"),
    @Index(name = "idx_outbox_aggregate", columnList = "aggregate_id"),
    @Index(name = "idx_outbox_event_type", columnList = "event_type")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode
@ToString
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String eventId;

    @Column(nullable = false, length = 100)
    private String aggregateId;

    @Column(nullable = false, length = 100)
    private String aggregateType;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Column(length = 100)
    private String sourceWorkspaceId;

    @Column(nullable = false)
    private Boolean published = false;

    @Column
    private LocalDateTime publishedAt;

    @Column
    private Integer publishAttempts = 0;

    @Column(length = 500)
    private String publishError;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "outbox_event_metadata", joinColumns = @JoinColumn(name = "event_id"))
    @MapKeyColumn(name = "metadata_key")
    @Column(name = "metadata_value", columnDefinition = "TEXT")
    private Map<String, String> metadata = new HashMap<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    public void markAsPublished() {
        this.published = true;
        this.publishedAt = LocalDateTime.now();
    }

    public void recordPublishAttempt(String error) {
        this.publishAttempts++;
        if (error != null) {
            this.publishError = error;
        }
    }

    public boolean shouldRetryPublishing() {
        // Retry up to 5 times with exponential backoff
        return !published && publishAttempts < 5;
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

    public static OutboxEvent ofMemoryEvent(String aggregateId, String eventType, String payload, String workspaceId) {
        OutboxEvent event = new OutboxEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setAggregateId(aggregateId);
        event.setAggregateType("MEMORY");
        event.setEventType(eventType);
        event.setPayload(payload);
        event.setSourceWorkspaceId(workspaceId);
        event.setPublished(false);
        return event;
    }
}
