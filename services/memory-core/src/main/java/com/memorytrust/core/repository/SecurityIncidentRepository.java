package com.memorytrust.core.repository;

import com.memorytrust.core.entity.SecurityIncident;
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
public interface SecurityIncidentRepository extends JpaRepository<SecurityIncident, Long> {

    Optional<SecurityIncident> findByIncidentId(String incidentId);

    @Query("SELECT si FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.status IN :statuses")
    Page<SecurityIncident> findByWorkspaceAndStatuses(
        @Param("workspaceId") Long workspaceId,
        @Param("statuses") java.util.Set<SecurityIncident.IncidentStatus> statuses,
        Pageable pageable
    );

    @Query("SELECT si FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.severity = :severity")
    Page<SecurityIncident> findByWorkspaceAndSeverity(
        @Param("workspaceId") Long workspaceId,
        @Param("severity") SecurityIncident.Severity severity,
        Pageable pageable
    );

    @Query("SELECT si FROM SecurityIncident si WHERE si.memory.id = :memoryId")
    List<SecurityIncident> findByMemoryId(@Param("memoryId") Long memoryId);

    @Query("SELECT si FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.type = :type AND si.createdAt BETWEEN :startDate AND :endDate")
    List<SecurityIncident> findByWorkspaceTypeAndDateRange(
        @Param("workspaceId") Long workspaceId,
        @Param("type") SecurityIncident.IncidentType type,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT si FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.severity = :severity AND si.status = :status")
    List<SecurityIncident> findCriticalOpenIncidents(
        @Param("workspaceId") Long workspaceId,
        @Param("severity") SecurityIncident.Severity severity,
        @Param("status") SecurityIncident.IncidentStatus status
    );

    @Query("SELECT COUNT(si) FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.status = :status")
    Long countOpenIncidents(
        @Param("workspaceId") Long workspaceId,
        @Param("status") SecurityIncident.IncidentStatus status
    );

    List<SecurityIncident> findByWorkspaceId(Long workspaceId);

    @Query("SELECT si FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.incidentType = :type")
    List<SecurityIncident> findByWorkspaceIdAndType(
        @Param("workspaceId") Long workspaceId,
        @Param("type") SecurityIncident.IncidentType type
    );

    @Query("SELECT si FROM SecurityIncident si WHERE si.workspace.id = :workspaceId AND si.severity = :severity")
    List<SecurityIncident> findByWorkspaceIdAndSeverity(
        @Param("workspaceId") Long workspaceId,
        @Param("severity") SecurityIncident.IncidentSeverity severity
    );
}
