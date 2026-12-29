package com.memorytrust.core.repository;

import com.memorytrust.core.entity.RepairJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RepairJobRepository extends JpaRepository<RepairJob, Long> {

    Optional<RepairJob> findByJobId(String jobId);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.memory.id = :memoryId ORDER BY rj.createdAt DESC")
    List<RepairJob> findByMemoryId(@Param("memoryId") Long memoryId);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.memory.id = :memoryId ORDER BY rj.createdAt DESC")
    Page<RepairJob> findByMemoryId(@Param("memoryId") Long memoryId, Pageable pageable);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.workspace.id = :workspaceId AND rj.status IN :statuses")
    List<RepairJob> findByWorkspaceAndStatuses(
        @Param("workspaceId") Long workspaceId,
        @Param("statuses") java.util.Set<RepairJob.RepairStatus> statuses
    );

    @Query("SELECT rj FROM RepairJob rj WHERE rj.status = :status ORDER BY rj.createdAt ASC")
    List<RepairJob> findPendingRepairs(@Param("status") RepairJob.RepairStatus status);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.status = :status AND rj.workspace.id = :workspaceId")
    Page<RepairJob> findByStatusAndWorkspace(
        @Param("status") RepairJob.RepairStatus status,
        @Param("workspaceId") Long workspaceId,
        Pageable pageable
    );

    @Query("SELECT rj FROM RepairJob rj WHERE rj.strategy = :strategy")
    List<RepairJob> findByStrategy(@Param("strategy") RepairJob.RepairStrategy strategy);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.workspace.id = :workspaceId AND rj.strategy = :strategy")
    Page<RepairJob> findByWorkspaceAndStrategy(
        @Param("workspaceId") Long workspaceId,
        @Param("strategy") RepairJob.RepairStrategy strategy,
        Pageable pageable
    );

    @Query("SELECT rj FROM RepairJob rj WHERE rj.status = :status AND rj.approvalRequired = true")
    List<RepairJob> findAwaitingApproval(@Param("status") RepairJob.RepairStatus status);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.workspace.id = :workspaceId AND rj.createdAt BETWEEN :startDate AND :endDate")
    List<RepairJob> findByWorkspaceAndDateRange(
        @Param("workspaceId") Long workspaceId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT rj FROM RepairJob rj WHERE rj.memory.id IN :memoryIds AND rj.status IN :statuses")
    List<RepairJob> findByMemoryIdsAndStatuses(
        @Param("memoryIds") List<Long> memoryIds,
        @Param("statuses") java.util.Set<RepairJob.RepairStatus> statuses
    );

    @Query("SELECT COUNT(rj) FROM RepairJob rj WHERE rj.workspace.id = :workspaceId AND rj.status = :status")
    Long countByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") RepairJob.RepairStatus status
    );

    @Query("SELECT rj FROM RepairJob rj WHERE rj.memory.id = :memoryId AND rj.status = :status ORDER BY rj.createdAt DESC LIMIT 1")
    Optional<RepairJob> findLatestByMemoryAndStatus(
        @Param("memoryId") Long memoryId,
        @Param("status") RepairJob.RepairStatus status
    );

    @Query("SELECT rj FROM RepairJob rj WHERE rj.relatedIncident.id = :incidentId")
    List<RepairJob> findByRelatedIncident(@Param("incidentId") Long incidentId);

    @Query("SELECT rj FROM RepairJob rj WHERE rj.memory.id = :memoryId AND rj.completedAt IS NOT NULL ORDER BY rj.completedAt DESC")
    List<RepairJob> findCompletedRepairHistory(@Param("memoryId") Long memoryId);
}
