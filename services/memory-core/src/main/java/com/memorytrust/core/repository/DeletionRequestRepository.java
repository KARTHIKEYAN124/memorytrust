package com.memorytrust.core.repository;

import com.memorytrust.core.entity.DeletionRequest;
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
public interface DeletionRequestRepository extends JpaRepository<DeletionRequest, Long> {

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.userId = :userId ORDER BY d.createdAt DESC")
    List<DeletionRequest> findByUserIdAndWorkspace(
        @Param("userId") String userId,
        @Param("workspaceId") Long workspaceId
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.memoryId = :memoryId ORDER BY d.createdAt DESC")
    List<DeletionRequest> findByMemoryIdAndWorkspace(
        @Param("memoryId") Long memoryId,
        @Param("workspaceId") Long workspaceId
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.status = :status ORDER BY d.createdAt ASC")
    Page<DeletionRequest> findByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") DeletionRequest.DeletionStatus status,
        Pageable pageable
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.status IN :statuses ORDER BY d.createdAt ASC")
    List<DeletionRequest> findByWorkspaceAndStatusIn(
        @Param("workspaceId") Long workspaceId,
        @Param("statuses") java.util.Set<DeletionRequest.DeletionStatus> statuses
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.deletionType = :deletionType AND d.status = :status ORDER BY d.createdAt DESC")
    List<DeletionRequest> findByDeletionType(
        @Param("workspaceId") Long workspaceId,
        @Param("deletionType") DeletionRequest.DeletionType deletionType,
        @Param("status") DeletionRequest.DeletionStatus status
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.createdAt BETWEEN :startDate AND :endDate ORDER BY d.createdAt DESC")
    List<DeletionRequest> findByDateRange(
        @Param("workspaceId") Long workspaceId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.status = :status AND d.retryCount < :maxRetries ORDER BY d.nextRetryAt ASC")
    List<DeletionRequest> findFailedDeletionsForRetry(
        @Param("workspaceId") Long workspaceId,
        @Param("status") DeletionRequest.DeletionStatus status,
        @Param("maxRetries") Integer maxRetries
    );

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.completedAt IS NOT NULL AND d.verifiedAt IS NULL")
    List<DeletionRequest> findCompletedButNotVerified(
        @Param("workspaceId") Long workspaceId
    );

    @Query("SELECT COUNT(d) FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.status = :status")
    Long countByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") DeletionRequest.DeletionStatus status
    );

    @Query("SELECT SUM(d.derivedMemoriesCount) FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.completedAt IS NOT NULL")
    Long sumDerivedMemoriesDeleted(
        @Param("workspaceId") Long workspaceId
    );

    Optional<DeletionRequest> findByIdAndWorkspaceId(Long id, Long workspaceId);

    @Query("SELECT d FROM DeletionRequest d WHERE d.workspace.id = :workspaceId AND d.userId = :userId AND d.deletionType = 'HARD_DELETE' AND d.status = 'COMPLETED'")
    Optional<DeletionRequest> findCompletedHardDeleteForUser(
        @Param("userId") String userId,
        @Param("workspaceId") Long workspaceId
    );
}
