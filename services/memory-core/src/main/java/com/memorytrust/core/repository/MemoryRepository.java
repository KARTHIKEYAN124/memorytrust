package com.memorytrust.core.repository;

import com.memorytrust.core.entity.Memory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface MemoryRepository extends JpaRepository<Memory, Long> {

    Optional<Memory> findByExternalIdAndWorkspaceId(String externalId, Long workspaceId);

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.status = :status")
    Page<Memory> findByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") Memory.MemoryStatus status,
        Pageable pageable
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.agentId = :agentId AND m.status IN :statuses")
    List<Memory> findByWorkspaceAndAgentWithStatuses(
        @Param("workspaceId") Long workspaceId,
        @Param("agentId") String agentId,
        @Param("statuses") Set<Memory.MemoryStatus> statuses
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.status IN :statuses AND m.expiresAt IS NULL OR m.expiresAt > :now")
    List<Memory> findActiveMemoriesByWorkspace(
        @Param("workspaceId") Long workspaceId,
        @Param("statuses") Set<Memory.MemoryStatus> statuses,
        @Param("now") LocalDateTime now
    );

    @Query(value = "SELECT m.* FROM memories m WHERE m.workspace_id = :workspaceId AND m.embedding <-> :embedding < :distance LIMIT :limit", nativeQuery = true)
    List<Memory> findNearestNeighbors(
        @Param("workspaceId") Long workspaceId,
        @Param("embedding") String embedding,
        @Param("distance") Double distance,
        @Param("limit") Integer limit
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.trustLevel = :trustLevel")
    Page<Memory> findByWorkspaceAndTrustLevel(
        @Param("workspaceId") Long workspaceId,
        @Param("trustLevel") Memory.MemoryTrustLevel trustLevel,
        Pageable pageable
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.status = :status AND m.createdAt BETWEEN :startDate AND :endDate")
    List<Memory> findByWorkspaceStatusAndDateRange(
        @Param("workspaceId") Long workspaceId,
        @Param("status") Memory.MemoryStatus status,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.expiresAt IS NOT NULL AND m.expiresAt <= :now AND m.status NOT IN :excludedStatuses")
    List<Memory> findExpiredMemories(
        @Param("workspaceId") Long workspaceId,
        @Param("now") LocalDateTime now,
        @Param("excludedStatuses") Set<Memory.MemoryStatus> excludedStatuses
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.deletedAt IS NOT NULL AND m.deletedAt <= :cutoffDate")
    List<Memory> findPermanentlyDeletedMemories(
        @Param("workspaceId") Long workspaceId,
        @Param("cutoffDate") LocalDateTime cutoffDate
    );

    @Query("SELECT COUNT(m) FROM Memory m WHERE m.workspace.id = :workspaceId AND m.status = :status")
    Long countByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") Memory.MemoryStatus status
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND :tag MEMBER OF m.tags")
    Page<Memory> findByWorkspaceAndTag(
        @Param("workspaceId") Long workspaceId,
        @Param("tag") String tag,
        Pageable pageable
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.contentHash = :contentHash AND m.status IN :statuses")
    List<Memory> findByContentHash(
        @Param("workspaceId") Long workspaceId,
        @Param("contentHash") String contentHash,
        @Param("statuses") Set<Memory.MemoryStatus> statuses
    );

    List<Memory> findByWorkspaceId(Long workspaceId);

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.trustScore >= :minScore")
    Page<Memory> findHighTrustMemories(
        @Param("workspaceId") Long workspaceId,
        @Param("minScore") Float minScore,
        Pageable pageable
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.status = :status")
    List<Memory> findByWorkspaceIdAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") Memory.MemoryStatus status
    );

    @Query("SELECT m FROM Memory m WHERE m.workspace.id = :workspaceId AND m.status = :status AND m.createdAt >= :startTime")
    List<Memory> findRecentMemoriesByStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") Memory.MemoryStatus status,
        @Param("startTime") LocalDateTime startTime
    );
}
