package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "memory_trust_assessments", indexes = {
    @Index(name = "idx_mta_memory", columnList = "memory_id"),
    @Index(name = "idx_mta_assessor", columnList = "assessor"),
    @Index(name = "idx_mta_created_at", columnList = "created_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"memory"})
@ToString(exclude = {"memory"})
public class MemoryTrustAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "memory_id", nullable = false)
    private Memory memory;

    @Column(nullable = false, length = 255)
    private String assessor;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private AssessmentType type;

    @Column(nullable = false)
    private Float trustScore;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TrustLevel trustLevel;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private AssessmentStatus status = AssessmentStatus.PENDING;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "trust_assessment_factors", joinColumns = @JoinColumn(name = "assessment_id"))
    @MapKeyColumn(name = "factor")
    @Column(name = "score")
    private Map<String, Float> factors = new HashMap<>();

    @Column(columnDefinition = "TEXT")
    private String reasoning;

    @Column(columnDefinition = "TEXT")
    private String evidence;

    @Column
    private Boolean isRejected = false;

    @Column(columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(nullable = false)
    private Boolean isFinal = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime resolvedAt;

    public enum AssessmentType {
        AUTOMATED_VALIDATION, AUTOMATED_DEDUPLICATION, MANUAL_REVIEW,
        CONFLICT_DETECTION, CONSISTENCY_CHECK, SECURITY_SCAN
    }

    public enum TrustLevel {
        UNVERIFIED, LOW, MEDIUM, HIGH, CRITICAL
    }

    public enum AssessmentStatus {
        PENDING, IN_PROGRESS, COMPLETED, FAILED, SKIPPED
    }

    public void addFactor(String factor, Float score) {
        if (factors == null) {
            factors = new HashMap<>();
        }
        factors.put(factor, Math.max(0.0f, Math.min(1.0f, score)));
    }

    public Float getAverageFactor() {
        if (factors == null || factors.isEmpty()) {
            return 0.0f;
        }
        return factors.values().stream()
            .reduce(0.0f, Float::sum) / factors.size();
    }

    public void markAsRejected(String reason) {
        this.isRejected = true;
        this.rejectionReason = reason;
        this.status = AssessmentStatus.COMPLETED;
    }

    public void markAsCompleted() {
        this.status = AssessmentStatus.COMPLETED;
        this.resolvedAt = LocalDateTime.now();
    }
}
