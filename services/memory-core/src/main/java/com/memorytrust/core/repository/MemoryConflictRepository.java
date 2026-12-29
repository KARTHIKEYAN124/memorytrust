package com.memorytrust.core.repository;

import com.memorytrust.core.entity.MemoryConflict;
import com.memorytrust.core.entity.Memory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MemoryConflictRepository extends JpaRepository<MemoryConflict, Long> {

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.primaryMemory.id = :memoryId OR mc.conflictingMemory.id = :memoryId")
    List<MemoryConflict> findConflictsByMemoryId(@Param("memoryId") Long memoryId);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.primaryMemory = :memory")
    List<MemoryConflict> findByMemory(@Param("memory") Memory memory);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.conflictingMemory = :memory")
    List<MemoryConflict> findByRelatedMemory(@Param("memory") Memory memory);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.primaryMemory = :memory AND mc.conflictingMemory = :relatedMemory")
    List<MemoryConflict> findByMemoryAndRelatedMemory(@Param("memory") Memory memory, @Param("relatedMemory") Memory relatedMemory);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.primaryMemory.workspace.id = :workspaceId")
    List<MemoryConflict> findByMemory_Workspace_Id(@Param("workspaceId") Long workspaceId);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId AND mc.status = :status")
    Page<MemoryConflict> findByWorkspaceAndStatus(
        @Param("workspaceId") Long workspaceId,
        @Param("status") MemoryConflict.ConflictStatus status,
        Pageable pageable
    );

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId AND mc.status = 'UNRESOLVED'")
    List<MemoryConflict> findUnresolvedConflictsByWorkspace(@Param("workspaceId") Long workspaceId);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId AND mc.conflictType = :conflictType")
    Page<MemoryConflict> findByWorkspaceAndConflictType(
        @Param("workspaceId") Long workspaceId,
        @Param("conflictType") MemoryConflict.ConflictType conflictType,
        Pageable pageable
    );

    @Query("SELECT COUNT(mc) FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId AND mc.status = 'UNRESOLVED'")
    Long countUnresolvedByWorkspace(@Param("workspaceId") Long workspaceId);

    @Query("SELECT COUNT(mc) FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId")
    Long countByWorkspace(@Param("workspaceId") Long workspaceId);

    @Query("SELECT AVG(mc.similarityScore) FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId")
    Optional<Float> getAverageSimilarityByWorkspace(@Param("workspaceId") Long workspaceId);

    @Query("SELECT new map(mc.conflictType as type, COUNT(mc) as count) FROM MemoryConflict mc WHERE mc.workspaceId = :workspaceId GROUP BY mc.conflictType")
    List<Object> getConflictTypeDistribution(@Param("workspaceId") Long workspaceId);

    @Query("SELECT mc FROM MemoryConflict mc WHERE mc.primaryMemory.id = :primaryMemoryId AND mc.conflictingMemory.id = :conflictingMemoryId")
    Optional<MemoryConflict> findByMemoryPair(
        @Param("primaryMemoryId") Long primaryMemoryId,
        @Param("conflictingMemoryId") Long conflictingMemoryId
    );

    List<MemoryConflict> findByWorkspaceIdAndStatus(Long workspaceId, MemoryConflict.ConflictStatus status);
}
