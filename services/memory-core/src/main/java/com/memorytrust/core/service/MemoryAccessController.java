package com.memorytrust.core.service;

import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryAuditLog;
import com.memorytrust.core.entity.User;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.repository.MemoryAuditLogRepository;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class MemoryAccessController {

    private final MemoryAuditLogRepository auditLogRepository;
    private final MemoryRepository memoryRepository;
    private final UserRepository userRepository;
    private final RedisTemplate<String, String> redisTemplate;

    private static final String PERMISSION_CACHE_PREFIX = "permissions:";
    private static final String ACCESS_LOG_PREFIX = "access_log:";
    private static final int PERMISSION_CACHE_TTL_MINUTES = 30;

    @Data
    @AllArgsConstructor
    public static class PermissionCheckResult {
        private boolean allowed;
        private String reason;
        private String denialReason;
    }

    @Data
    @AllArgsConstructor
    public static class AccessPermission {
        private String userId;
        private String resourceId;
        private String action;
        private boolean inherit;
        private LocalDateTime expiresAt;
    }

    public MemoryAccessController(MemoryAuditLogRepository auditLogRepository,
                                  MemoryRepository memoryRepository,
                                  UserRepository userRepository,
                                  RedisTemplate<String, String> redisTemplate) {
        this.auditLogRepository = auditLogRepository;
        this.memoryRepository = memoryRepository;
        this.userRepository = userRepository;
        this.redisTemplate = redisTemplate;
    }

    public PermissionCheckResult checkMemoryAccess(String userId, Long memoryId, String action,
                                                    String workspaceId, String ipAddress, String userAgent) {
        try {
            // Check if user has permission for this action
            if (!hasPermission(userId, memoryId, action, workspaceId)) {
                logAccessAttempt(memoryId, userId, action, workspaceId, false, "Permission denied", ipAddress, userAgent);
                return new PermissionCheckResult(false, "ACCESS_DENIED",
                    "User does not have permission to " + action + " this memory");
            }

            // Check for cross-tenant boundary violations
            if (!isWithinTenantBoundary(userId, workspaceId)) {
                logAccessAttempt(memoryId, userId, action, workspaceId, false,
                    "Cross-tenant boundary violation", ipAddress, userAgent);
                return new PermissionCheckResult(false, "CROSS_TENANT_VIOLATION",
                    "Access denied - cross-tenant boundary violation");
            }

            // Check for time-based access restrictions
            if (!isAccessTimeValid(userId, action)) {
                logAccessAttempt(memoryId, userId, action, workspaceId, false,
                    "Access time restriction violation", ipAddress, userAgent);
                return new PermissionCheckResult(false, "TIME_RESTRICTION",
                    "Access not allowed at this time");
            }

            logAccessAttempt(memoryId, userId, action, workspaceId, true, "Access granted", ipAddress, userAgent);
            return new PermissionCheckResult(true, "ACCESS_GRANTED", null);

        } catch (Exception e) {
            log.error("Error checking memory access for user {} on memory {}", userId, memoryId, e);
            return new PermissionCheckResult(false, "ERROR", "Access check failed");
        }
    }

    public PermissionCheckResult checkWorkspaceAccess(String userId, String workspaceId, String action,
                                                      String ipAddress, String userAgent) {
        try {
            if (!hasWorkspacePermission(userId, workspaceId, action)) {
                logWorkspaceAccessAttempt(userId, workspaceId, action, false, "Permission denied", ipAddress, userAgent);
                return new PermissionCheckResult(false, "PERMISSION_DENIED",
                    "User does not have " + action + " permission on workspace");
            }

            logWorkspaceAccessAttempt(userId, workspaceId, action, true, "Access granted", ipAddress, userAgent);
            return new PermissionCheckResult(true, "ACCESS_GRANTED", null);

        } catch (Exception e) {
            log.error("Error checking workspace access", e);
            return new PermissionCheckResult(false, "ERROR", "Workspace access check failed");
        }
    }

    private boolean hasPermission(String userId, Long memoryId, String action, String workspaceId) {
        Memory memory = memoryRepository.findById(memoryId).orElse(null);
        if (memory == null || !Long.valueOf(parseWorkspaceId(workspaceId)).equals(memory.getWorkspace().getId())) {
            return false;
        }
        if (!isWithinTenantBoundary(userId, workspaceId)) {
            return false;
        }
        String cacheKey = PERMISSION_CACHE_PREFIX + userId + ":" + memoryId + ":" + action;

        try {
            String cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return cached.equals("ALLOW");
            }
        } catch (Exception e) {
            log.debug("Cache lookup failed", e);
        }

        // Check RBAC-based permissions
        boolean hasPermission = hasWorkspacePermission(userId, workspaceId, action);

        // Cache the result
        try {
            redisTemplate.opsForValue().set(cacheKey, hasPermission ? "ALLOW" : "DENY",
                PERMISSION_CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.debug("Cache write failed", e);
        }

        return hasPermission;
    }

    private boolean hasWorkspacePermission(String userId, String workspaceId, String action) {
        return isWithinTenantBoundary(userId, workspaceId) && switch (action.toUpperCase()) {
            case "READ", "CREATE", "UPDATE" -> true;
            case "DELETE", "SHARE" -> getUser(userId)
                .map(user -> user.getRole() == User.UserRole.ADMIN
                    || user.getRole() == User.UserRole.WORKSPACE_ADMIN)
                .orElse(false);
            default -> false;
        };
    }

    private long parseWorkspaceId(String workspaceId) {
        try {
            return Long.parseLong(workspaceId);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid workspace identifier", exception);
        }
    }

    private Optional<User> getUser(String userId) {
        try {
            return userRepository.findById(Long.parseLong(userId))
                .filter(User::isAccountActive);
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private boolean isWithinTenantBoundary(String userId, String workspaceId) {
        // Verify user belongs to the workspace's tenant
        String cacheKey = "tenant_check:" + userId + ":" + workspaceId;

        try {
            String cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return cached.equals("VALID");
            }
        } catch (Exception e) {
            log.debug("Tenant cache lookup failed", e);
        }

        long numericWorkspaceId = parseWorkspaceId(workspaceId);
        boolean isValid = getUser(userId)
            .map(user -> user.getWorkspaces().stream()
                .anyMatch(workspace -> workspace.getId().equals(numericWorkspaceId) && workspace.isActive()))
            .orElse(false);

        try {
            redisTemplate.opsForValue().set(cacheKey, isValid ? "VALID" : "INVALID",
                PERMISSION_CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.debug("Tenant cache write failed", e);
        }

        return isValid;
    }

    private boolean isAccessTimeValid(String userId, String action) {
        // Check if there are time-based restrictions for this user/action
        // For sensitive actions like DELETE, might restrict to business hours
        if ("DELETE".equalsIgnoreCase(action)) {
            LocalDateTime now = LocalDateTime.now();
            int hour = now.getHour();
            // Only allow DELETE during business hours (8 AM - 6 PM)
            return hour >= 8 && hour < 18;
        }
        return true;
    }

    private void logAccessAttempt(Long memoryId, String userId, String action, String workspaceId,
                                  boolean success, String description, String ipAddress, String userAgent) {
        try {
            MemoryAuditLog log = MemoryAuditLog.ofMemoryAccess(
                memoryId.toString(), workspaceId, userId, action, description, ipAddress, userAgent
            );
            log.setStatus(success ? "SUCCESS" : "FAILURE");
            auditLogRepository.save(log);
        } catch (Exception e) {
            log.warn("Failed to log access attempt", e);
        }
    }

    private void logWorkspaceAccessAttempt(String userId, String workspaceId, String action,
                                          boolean success, String description, String ipAddress, String userAgent) {
        try {
            MemoryAuditLog auditLog = MemoryAuditLog.ofAccessControl(
                workspaceId, userId, action, description, ipAddress, userAgent
            );
            auditLog.setStatus(success ? "SUCCESS" : "FAILURE");
            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            log.warn("Failed to log workspace access attempt", e);
        }
    }

    public void grantPermission(String userId, Long memoryId, String action, LocalDateTime expiresAt) {
        log.info("Granting {} permission to user {} for memory {}", action, userId, memoryId);

        String permissionKey = "granted_permission:" + userId + ":" + memoryId + ":" + action;
        try {
            if (expiresAt != null) {
                long expirySeconds = java.time.temporal.ChronoUnit.SECONDS.between(LocalDateTime.now(), expiresAt);
                redisTemplate.opsForValue().set(permissionKey, "GRANTED", expirySeconds, TimeUnit.SECONDS);
            } else {
                redisTemplate.opsForValue().set(permissionKey, "GRANTED");
            }

            // Invalidate permission cache
            invalidatePermissionCache(userId, memoryId, action);
        } catch (Exception e) {
            log.error("Failed to grant permission", e);
        }
    }

    public void revokePermission(String userId, Long memoryId, String action) {
        log.info("Revoking {} permission from user {} for memory {}", action, userId, memoryId);

        String permissionKey = "granted_permission:" + userId + ":" + memoryId + ":" + action;
        try {
            redisTemplate.delete(permissionKey);
            invalidatePermissionCache(userId, memoryId, action);
        } catch (Exception e) {
            log.error("Failed to revoke permission", e);
        }
    }

    private void invalidatePermissionCache(String userId, Long memoryId, String action) {
        try {
            String cacheKey = PERMISSION_CACHE_PREFIX + userId + ":" + memoryId + ":" + action;
            redisTemplate.delete(cacheKey);
        } catch (Exception e) {
            log.debug("Failed to invalidate permission cache", e);
        }
    }

    public List<MemoryAuditLog> getAccessLog(String memoryId, int limitDays) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(limitDays);
        LocalDateTime endDate = LocalDateTime.now();

        return auditLogRepository.findByMemoryId(memoryId).stream()
            .filter(log -> log.getCreatedAt().isAfter(startDate) && log.getCreatedAt().isBefore(endDate))
            .limit(1000)
            .collect(Collectors.toList());
    }

    public long countAccessAttempts(String userId, String action, int withinMinutes) {
        LocalDateTime startTime = LocalDateTime.now().minusMinutes(withinMinutes);
        return auditLogRepository.findByUserAndAction(userId, action).stream()
            .filter(log -> log.getCreatedAt().isAfter(startTime))
            .count();
    }
}
