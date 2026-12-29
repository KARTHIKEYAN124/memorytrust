package com.memorytrust.core.repository;

import com.memorytrust.core.entity.ProvenanceEvent;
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
public interface ProvenanceEventRepository extends JpaRepository<ProvenanceEvent, Long> {

    Optional<ProvenanceEvent> findByEventId(String eventId);

    @Query("SELECT pe FROM ProvenanceEvent pe WHERE pe.memory.id = :memoryId ORDER BY pe.createdAt DESC")
    List<ProvenanceEvent> findByMemoryIdOrderByCreatedDesc(@Param("memoryId") Long memoryId);

    @Query("SELECT pe FROM ProvenanceEvent pe WHERE pe.workspace.id = :workspaceId AND pe.eventType = :eventType")
    Page<ProvenanceEvent> findByWorkspaceAndEventType(
        @Param("workspaceId") Long workspaceId,
        @Param("eventType") ProvenanceEvent.EventType eventType,
        Pageable pageable
    );

    @Query("SELECT pe FROM ProvenanceEvent pe WHERE pe.workspace.id = :workspaceId AND pe.actor = :actor AND pe.createdAt BETWEEN :startDate AND :endDate")
    List<ProvenanceEvent> findAuditTrail(
        @Param("workspaceId") Long workspaceId,
        @Param("actor") String actor,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT pe FROM ProvenanceEvent pe WHERE pe.workspace.id = :workspaceId AND pe.isVerified = false")
    List<ProvenanceEvent> findUnverifiedEvents(@Param("workspaceId") Long workspaceId);

    @Query("SELECT COUNT(pe) FROM ProvenanceEvent pe WHERE pe.workspace.id = :workspaceId AND pe.eventType = :eventType")
    Long countEventsByType(
        @Param("workspaceId") Long workspaceId,
        @Param("eventType") ProvenanceEvent.EventType eventType
    );
}
