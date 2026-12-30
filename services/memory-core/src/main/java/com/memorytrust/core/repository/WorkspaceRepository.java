package com.memorytrust.core.repository;

import com.memorytrust.core.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {

    Optional<Workspace> findBySlugAndOrganizationId(String slug, Long organizationId);

    @Query("SELECT w FROM Workspace w WHERE w.organization.id = :orgId AND w.status = :status")
    List<Workspace> findByOrganizationAndStatus(
        @Param("orgId") Long orgId,
        @Param("status") Workspace.WorkspaceStatus status
    );

    @Query("SELECT w FROM Workspace w WHERE w.organization.id = :orgId")
    List<Workspace> findByOrganizationId(@Param("orgId") Long orgId);

    @Query("SELECT DISTINCT w FROM Workspace w LEFT JOIN w.users u LEFT JOIN w.agentIds a WHERE w.id = :workspaceId AND (u.id = :userId OR a = CAST(:userId AS string))")
    Optional<Workspace> findWorkspaceForUser(
        @Param("workspaceId") Long workspaceId,
        @Param("userId") Long userId
    );
}
