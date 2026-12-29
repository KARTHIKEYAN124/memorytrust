package com.memorytrust.core.repository;

import com.memorytrust.core.entity.RetentionPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RetentionPolicyRepository extends JpaRepository<RetentionPolicy, Long> {

    @Query("SELECT p FROM RetentionPolicy p WHERE p.organizationId = :organizationId AND p.active = true")
    List<RetentionPolicy> findActiveByOrganization(
        @Param("organizationId") Long organizationId
    );

    @Query("SELECT p FROM RetentionPolicy p WHERE p.organizationId = :organizationId AND p.dataType = :dataType AND p.active = true")
    Optional<RetentionPolicy> findByOrganizationAndDataType(
        @Param("organizationId") Long organizationId,
        @Param("dataType") RetentionPolicy.DataType dataType
    );

    @Query("SELECT p FROM RetentionPolicy p WHERE p.organizationId = :organizationId AND p.autoDelete = true AND p.active = true")
    List<RetentionPolicy> findAutoDeletePolicies(
        @Param("organizationId") Long organizationId
    );

    @Query("SELECT p FROM RetentionPolicy p WHERE p.organizationId = :organizationId AND p.autoDelete = true AND p.deletionSchedule = :schedule AND (p.lastExecutedAt IS NULL OR p.lastExecutedAt < :cutoffTime)")
    List<RetentionPolicy> findPoliciesDueForExecution(
        @Param("organizationId") Long organizationId,
        @Param("schedule") RetentionPolicy.DeletionSchedule schedule,
        @Param("cutoffTime") LocalDateTime cutoffTime
    );

    @Query("SELECT p FROM RetentionPolicy p WHERE p.organizationId = :organizationId AND p.requiresApproval = true AND p.active = true")
    List<RetentionPolicy> findPoliciesRequiringApproval(
        @Param("organizationId") Long organizationId
    );

    @Query("SELECT p FROM RetentionPolicy p WHERE p.organizationId = :organizationId ORDER BY p.createdAt DESC")
    List<RetentionPolicy> findAllByOrganization(
        @Param("organizationId") Long organizationId
    );

    @Query("SELECT SUM(p.itemsDeletedCount) FROM RetentionPolicy p WHERE p.organizationId = :organizationId")
    Long sumItemsDeletedByOrganization(
        @Param("organizationId") Long organizationId
    );

    @Query("SELECT SUM(p.itemsFailedCount) FROM RetentionPolicy p WHERE p.organizationId = :organizationId")
    Long sumItemsFailedByOrganization(
        @Param("organizationId") Long organizationId
    );
}
