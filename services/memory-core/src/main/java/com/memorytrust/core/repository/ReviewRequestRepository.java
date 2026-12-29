package com.memorytrust.core.repository;

import com.memorytrust.core.entity.ReviewRequest;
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
public interface ReviewRequestRepository extends JpaRepository<ReviewRequest, Long> {

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.status = :status ORDER BY r.priority DESC, r.createdAt ASC")
    Page<ReviewRequest> findPendingReviewsByWorkspace(
        @Param("workspaceId") Long workspaceId,
        @Param("status") ReviewRequest.ReviewStatus status,
        Pageable pageable
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.reviewer.id = :reviewerId AND r.status IN :statuses ORDER BY r.priority DESC, r.assignedAt ASC")
    Page<ReviewRequest> findAssignedToReviewer(
        @Param("workspaceId") Long workspaceId,
        @Param("reviewerId") Long reviewerId,
        @Param("statuses") java.util.Set<ReviewRequest.ReviewStatus> statuses,
        Pageable pageable
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.itemId = :itemId AND r.itemType = :itemType ORDER BY r.createdAt DESC")
    List<ReviewRequest> findByItemIdAndType(
        @Param("workspaceId") Long workspaceId,
        @Param("itemId") Long itemId,
        @Param("itemType") ReviewRequest.ItemType itemType
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.status = :status ORDER BY r.priority DESC, r.createdAt ASC")
    List<ReviewRequest> findByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") ReviewRequest.ReviewStatus status
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.priority = :priority AND r.status IN :statuses ORDER BY r.createdAt ASC")
    List<ReviewRequest> findByPriorityAndStatuses(
        @Param("workspaceId") Long workspaceId,
        @Param("priority") ReviewRequest.Priority priority,
        @Param("statuses") java.util.Set<ReviewRequest.ReviewStatus> statuses
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.reviewer.id = :reviewerId ORDER BY r.updatedAt DESC")
    Page<ReviewRequest> findAllForReviewer(
        @Param("workspaceId") Long workspaceId,
        @Param("reviewerId") Long reviewerId,
        Pageable pageable
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.createdAt BETWEEN :startDate AND :endDate ORDER BY r.createdAt DESC")
    List<ReviewRequest> findByDateRange(
        @Param("workspaceId") Long workspaceId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.reviewer IS NULL AND r.status IN :statuses ORDER BY r.priority DESC, r.createdAt ASC LIMIT 10")
    List<ReviewRequest> findUnassignedReviews(
        @Param("workspaceId") Long workspaceId,
        @Param("statuses") java.util.Set<ReviewRequest.ReviewStatus> statuses
    );

    @Query("SELECT COUNT(r) FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.status = :status")
    Long countByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") ReviewRequest.ReviewStatus status
    );

    @Query("SELECT COUNT(r) FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.reviewer.id = :reviewerId AND r.status = :status")
    Long countAssignedToReviewer(
        @Param("workspaceId") Long workspaceId,
        @Param("reviewerId") Long reviewerId,
        @Param("status") ReviewRequest.ReviewStatus status
    );

    @Query("SELECT AVG(DATEDIFF(HOUR, r.createdAt, r.reviewedAt)) FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.reviewedAt IS NOT NULL")
    Double calculateAverageReviewTimeHours(
        @Param("workspaceId") Long workspaceId
    );

    @Query("SELECT r FROM ReviewRequest r WHERE r.workspace.id = :workspaceId AND r.escalationCount > 0 ORDER BY r.escalationCount DESC, r.priority DESC")
    List<ReviewRequest> findEscalatedReviews(
        @Param("workspaceId") Long workspaceId
    );
}
