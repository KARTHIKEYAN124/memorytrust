package com.memorytrust.core.repository;

import com.memorytrust.core.entity.MemoryAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.*;

@Repository
public interface MemoryAuditLogRepository extends JpaRepository<MemoryAuditLog, Long> {

    Optional<MemoryAuditLog> findByAuditId(String auditId);

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.memoryId = :memoryId ORDER BY a.createdAt DESC")
    List<MemoryAuditLog> findByMemoryId(@Param("memoryId") String memoryId);

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.workspaceId = :workspaceId AND a.createdAt BETWEEN :startDate AND :endDate ORDER BY a.createdAt DESC")
    List<MemoryAuditLog> findByWorkspaceAndDateRange(
        @Param("workspaceId") String workspaceId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.userId = :userId AND a.createdAt BETWEEN :startDate AND :endDate ORDER BY a.createdAt DESC")
    List<MemoryAuditLog> findByUserAndDateRange(
        @Param("userId") String userId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.workspaceId = :workspaceId AND a.action = :action AND a.createdAt BETWEEN :startDate AND :endDate")
    List<MemoryAuditLog> findByWorkspaceActionAndDateRange(
        @Param("workspaceId") String workspaceId,
        @Param("action") String action,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.userId = :userId AND a.action = :action ORDER BY a.createdAt DESC")
    List<MemoryAuditLog> findByUserAndAction(@Param("userId") String userId, @Param("action") String action);

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.status = 'FAILURE' AND a.createdAt BETWEEN :startDate AND :endDate ORDER BY a.createdAt DESC")
    List<MemoryAuditLog> findFailedAuditLogs(
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.ipAddress = :ipAddress AND a.createdAt > :startTime ORDER BY a.createdAt DESC")
    List<MemoryAuditLog> findByIpAddressAfter(@Param("ipAddress") String ipAddress, @Param("startTime") LocalDateTime startTime);

    @Query("SELECT COUNT(a) FROM MemoryAuditLog a WHERE a.workspaceId = :workspaceId AND a.createdAt >= :startDate")
    long countRecentAuditLogs(@Param("workspaceId") String workspaceId, @Param("startDate") LocalDateTime startDate);

    @Query("SELECT a FROM MemoryAuditLog a WHERE a.resourceType = :resourceType AND a.createdAt BETWEEN :startDate AND :endDate")
    List<MemoryAuditLog> findByResourceTypeAndDateRange(
        @Param("resourceType") String resourceType,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );
}
