package com.memorytrust.core.repository;

import com.memorytrust.core.entity.MemoryTrustAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MemoryTrustAssessmentRepository extends JpaRepository<MemoryTrustAssessment, Long> {

    @Query("SELECT mta FROM MemoryTrustAssessment mta WHERE mta.memory.id = :memoryId ORDER BY mta.createdAt DESC")
    List<MemoryTrustAssessment> findByMemoryIdOrderByCreatedDesc(@Param("memoryId") Long memoryId);

    @Query("SELECT mta FROM MemoryTrustAssessment mta WHERE mta.memory.id = :memoryId AND mta.isFinal = true")
    Optional<MemoryTrustAssessment> findFinalAssessment(@Param("memoryId") Long memoryId);

    @Query("SELECT mta FROM MemoryTrustAssessment mta WHERE mta.memory.id = :memoryId AND mta.status = :status")
    List<MemoryTrustAssessment> findByMemoryAndStatus(
        @Param("memoryId") Long memoryId,
        @Param("status") MemoryTrustAssessment.AssessmentStatus status
    );

    @Query("SELECT AVG(mta.trustScore) FROM MemoryTrustAssessment mta WHERE mta.memory.id = :memoryId")
    Optional<Double> getAverageTrustScore(@Param("memoryId") Long memoryId);
}
