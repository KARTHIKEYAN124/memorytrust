package com.memorytrust.core.repository;

import com.memorytrust.core.entity.DurableWorkflowJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.*;

@Repository
public interface DurableWorkflowJobRepository extends JpaRepository<DurableWorkflowJob, Long> {

    Optional<DurableWorkflowJob> findByWorkflowId(String workflowId);

    List<DurableWorkflowJob> findByStatus(DurableWorkflowJob.WorkflowStatus status);

    @Query("SELECT w FROM DurableWorkflowJob w WHERE w.status = 'RETRYING' AND w.nextRetryAt <= CURRENT_TIMESTAMP")
    List<DurableWorkflowJob> findRetryableWorkflows();

    @Query("SELECT w FROM DurableWorkflowJob w WHERE w.status = 'DEAD_LETTER' AND w.workspace.id = :workspaceId")
    List<DurableWorkflowJob> findDeadLetterJobs(@Param("workspaceId") Long workspaceId);

    @Query("SELECT w FROM DurableWorkflowJob w WHERE w.status = 'PENDING' AND w.workspace.id = :workspaceId ORDER BY w.createdAt ASC")
    List<DurableWorkflowJob> findPendingJobs(@Param("workspaceId") Long workspaceId);

    @Query("SELECT COUNT(w) FROM DurableWorkflowJob w WHERE w.workspace.id = :workspaceId AND w.status = :status")
    long countByWorkspaceAndStatus(@Param("workspaceId") Long workspaceId, @Param("status") DurableWorkflowJob.WorkflowStatus status);

    @Query("SELECT w FROM DurableWorkflowJob w WHERE w.workspace.id = :workspaceId AND w.createdAt BETWEEN :startDate AND :endDate")
    List<DurableWorkflowJob> findByWorkspaceAndDateRange(
        @Param("workspaceId") Long workspaceId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT w FROM DurableWorkflowJob w WHERE w.status = 'COMPENSATING' OR w.status = 'COMPENSATED'")
    List<DurableWorkflowJob> findCompensationJobs();

    @Query("SELECT w FROM DurableWorkflowJob w WHERE w.status = 'RUNNING' AND w.startedAt < :timeoutThreshold")
    List<DurableWorkflowJob> findTimedOutWorkflows(@Param("timeoutThreshold") LocalDateTime timeoutThreshold);
}
