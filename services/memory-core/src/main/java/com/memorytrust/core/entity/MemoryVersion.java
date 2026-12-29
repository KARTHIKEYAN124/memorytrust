package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "memory_versions", indexes = {
    @Index(name = "idx_mv_memory", columnList = "memory_id"),
    @Index(name = "idx_mv_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"memory"})
@ToString(exclude = {"memory"})
public class MemoryVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "memory_id", nullable = false)
    private Memory memory;

    @Column(nullable = false)
    private Integer versionNumber;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, length = 500)
    private String contentHash;

    @Column(columnDefinition = "TEXT")
    private String changeReason;

    @Column(length = 255)
    private String changedBy;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ChangeType changeType;

    @Column(columnDefinition = "TEXT")
    private String previousContent;

    @Column
    private String previousHash;

    @Column(nullable = false)
    private Boolean isCurrentVersion = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum ChangeType {
        CREATION, UPDATE, REPAIR, SUPERSEDE, REJECTION, REACTIVATION, MANUAL_EDIT
    }

    public static MemoryVersion createForNewMemory(Memory memory, String content, String contentHash) {
        MemoryVersion version = new MemoryVersion();
        version.setMemory(memory);
        version.setVersionNumber(1);
        version.setContent(content);
        version.setContentHash(contentHash);
        version.setChangeType(ChangeType.CREATION);
        version.setIsCurrentVersion(true);
        return version;
    }

    public static MemoryVersion createForUpdate(Memory memory, String newContent, String newHash,
                                                String previousContent, String previousHash,
                                                String reason, String changedBy, Integer nextVersion) {
        MemoryVersion version = new MemoryVersion();
        version.setMemory(memory);
        version.setVersionNumber(nextVersion);
        version.setContent(newContent);
        version.setContentHash(newHash);
        version.setPreviousContent(previousContent);
        version.setPreviousHash(previousHash);
        version.setChangeReason(reason);
        version.setChangedBy(changedBy);
        version.setChangeType(ChangeType.UPDATE);
        version.setIsCurrentVersion(true);
        return version;
    }
}
