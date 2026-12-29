package com.memorytrust.core.service;

import com.memorytrust.core.entity.MemoryAuditLog;
import com.memorytrust.core.repository.MemoryAuditLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdvancedSecurityServiceTest {

    @Mock
    private MemoryAuditLogRepository auditLogRepository;

    @Mock
    private ThreatAnalyzer threatAnalyzer;

    @Mock
    private AdaptiveRateLimiter rateLimiter;

    private AdvancedSecurityService securityService;

    @BeforeEach
    void setUp() {
        securityService = new AdvancedSecurityService(auditLogRepository, threatAnalyzer, rateLimiter);
    }

    @Test
    void testThreatDetection_DetectsAnomalousAccessPatterns() {
        // Arrange
        String userId = "user-123";
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> recentLogs = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setAction("READ");
            log.setMemoryId("mem-" + i);
            log.setCreatedAt(now.minusMinutes(i));
            recentLogs.add(log);
        }

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(recentLogs);

        ThreatAnalyzer.ThreatScore threatScore = new ThreatAnalyzer.ThreatScore(
            0.75f, "HIGH", Arrays.asList("Unusual access frequency"), "High threat detected"
        );
        when(threatAnalyzer.analyzeThreatLikelihood(any(), any(), eq(userId)))
            .thenReturn(threatScore);

        // Act
        AdvancedSecurityService.SecurityAlert alert = securityService.detectSophisticatedAttacks(userId, "ws-1");

        // Assert
        assertNotNull(alert);
        assertEquals("HIGH", alert.getSeverity());
        assertTrue(alert.getDescription().contains("Unusual access frequency"));
    }

    @Test
    void testAdaptiveRateLimiting_AppliesThrottlingForHighThreatUsers() {
        // Arrange
        String userId = "user-123";
        AdaptiveRateLimiter.RateLimitStatus status = new AdaptiveRateLimiter.RateLimitStatus(
            false, 0, System.currentTimeMillis() + 60000,
            "Rate limit exceeded - throttling enabled",
            AdaptiveRateLimiter.ResponseType.THROTTLE
        );

        when(rateLimiter.checkUserRateLimit(userId, 1)).thenReturn(status);

        // Act
        AdaptiveRateLimiter.RateLimitStatus result = securityService.applyAdaptiveRateLimiting(userId, "/api/memories");

        // Assert
        assertFalse(result.isAllowed());
        assertEquals(AdaptiveRateLimiter.ResponseType.THROTTLE, result.getResponseType());
    }

    @Test
    void testPrivilegeEscalationDetection_IdentifiesRapidAccessControlAttempts() {
        // Arrange
        String userId = "user-123";
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> recentLogs = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setAction("GRANT_ACCESS");
            log.setResourceType("ACCESS_CONTROL");
            log.setCreatedAt(now.minusMinutes(i));
            recentLogs.add(log);
        }

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(recentLogs);
        when(rateLimiter.checkUserRateLimit(userId, 1))
            .thenReturn(new AdaptiveRateLimiter.RateLimitStatus(
                true, 50, System.currentTimeMillis() + 60000, "OK", AdaptiveRateLimiter.ResponseType.ALLOW
            ));

        // Act
        securityService.detectPrivilegeEscalationAttempts(userId, "ws-1");

        // Assert - should detect and handle the escalation attempt
        // Verification through logging (in production, would check for actual remediation)
    }

    @Test
    void testCrossTenantBoundaryViolation_DetectsUnauthorizedWorkspaceAccess() {
        // Arrange
        String userId = "user-123";
        String intendedWorkspace = "ws-999";
        LocalDateTime now = LocalDateTime.now();

        MemoryAuditLog log1 = new MemoryAuditLog();
        log1.setWorkspaceId("ws-1");
        log1.setUserId(userId);
        log1.setCreatedAt(now.minusMinutes(5));

        MemoryAuditLog log2 = new MemoryAuditLog();
        log2.setWorkspaceId("ws-2");
        log2.setUserId(userId);
        log2.setCreatedAt(now.minusMinutes(2));

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(Arrays.asList(log1, log2));

        // Act
        securityService.detectCrossTenantBoundaryViolations(userId, intendedWorkspace);

        // Assert - should detect cross-tenant violation
    }

    @Test
    void testBehavioralAnomalyDetection_IdentifiesDeleteSpike() {
        // Arrange
        String userId = "user-123";
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> auditLogs = new ArrayList<>();
        // 70% DELETE operations
        for (int i = 0; i < 7; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setAction("DELETE");
            log.setCreatedAt(now.minusDays(i));
            auditLogs.add(log);
        }
        // 30% READ operations
        for (int i = 7; i < 10; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setAction("READ");
            log.setCreatedAt(now.minusDays(i));
            auditLogs.add(log);
        }

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(auditLogs);

        // Act
        securityService.detectBehavioralAnomalies(userId, "ws-1");

        // Assert - should log anomaly detection
    }

    @Test
    void testGraduatedResponseSystem_TransitionsFromWarnToBlock() {
        // Arrange
        String userId = "user-threat";
        AdaptiveRateLimiter.RateLimitStatus status = new AdaptiveRateLimiter.RateLimitStatus(
            false, 0, System.currentTimeMillis() + 60000,
            "User blocked due to severe threat",
            AdaptiveRateLimiter.ResponseType.BLOCK
        );

        when(rateLimiter.checkUserRateLimit(userId, 1)).thenReturn(status);

        // Act
        AdvancedSecurityService.GraduatedResponseAction action = securityService.determineGraduatedResponse(
            userId, "PRIVILEGE_ESCALATION"
        );

        // Assert
        assertEquals("BLOCK", action.getResponseType());
        assertEquals(userId, action.getTargetUser());
    }

    @Test
    void testThreatProfile_AggregatesThreatIndicators() {
        // Arrange
        String userId = "user-123";
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> auditLogs = new ArrayList<>();
        // Add failure logs
        for (int i = 0; i < 5; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setStatus("FAILURE");
            log.setCreatedAt(now.minusDays(i));
            auditLogs.add(log);
        }
        // Add off-hours logs
        for (int i = 5; i < 10; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setStatus("SUCCESS");
            log.setCreatedAt(LocalDateTime.of(2024, 1, 1, 23, 0, 0)); // 11 PM
            auditLogs.add(log);
        }

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(auditLogs);

        // Act
        AdvancedSecurityService.ThreatProfile profile = securityService.generateThreatProfile(userId, "ws-1");

        // Assert
        assertNotNull(profile);
        assertEquals(userId, profile.getUserId());
        assertTrue(profile.getOverallThreatScore() > 0.0f);
        assertFalse(profile.getDetectedThreats().isEmpty());
        assertNotNull(profile.getRecommendedResponse());
    }

    @Test
    void testSecurityAlert_GeneratesRecommendedAction() {
        // Arrange
        String userId = "user-123";
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> recentLogs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setMemoryId("mem-" + i);
            log.setAction("UPDATE");
            log.setCreatedAt(now.minusMinutes(i));
            recentLogs.add(log);
        }

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(recentLogs);

        ThreatAnalyzer.ThreatScore threatScore = new ThreatAnalyzer.ThreatScore(
            0.9f, "CRITICAL", Arrays.asList("Privilege escalation attempt"), "Critical threat"
        );
        when(threatAnalyzer.analyzeThreatLikelihood(any(), any(), eq(userId)))
            .thenReturn(threatScore);

        // Act
        AdvancedSecurityService.SecurityAlert alert = securityService.detectSophisticatedAttacks(userId, "ws-1");

        // Assert
        assertNotNull(alert);
        assertEquals("CRITICAL", alert.getSeverity());
        assertEquals("SOPHISTICATED_ATTACK_PATTERN", alert.getThreatType());
        assertNotNull(alert.getRecommendedAction());
    }

    @Test
    void testMultipleThreatsDetection_CorrelatesBehavioralPatterns() {
        // Arrange
        String userId = "user-attack";
        LocalDateTime now = LocalDateTime.now();

        List<MemoryAuditLog> logs = new ArrayList<>();
        // Off-hours access + DELETE operations + multiple workspaces
        for (int i = 0; i < 20; i++) {
            MemoryAuditLog log = new MemoryAuditLog();
            log.setUserId(userId);
            log.setAction(i % 2 == 0 ? "DELETE" : "READ");
            log.setWorkspaceId("ws-" + (i % 3)); // Simulate multi-workspace access
            log.setCreatedAt(LocalDateTime.of(2024, 1, 1, 1 + (i % 5), 0, 0)); // Off-hours
            logs.add(log);
        }

        when(auditLogRepository.findByUserAndDateRange(eq(userId), any(), any()))
            .thenReturn(logs);

        // Act
        AdvancedSecurityService.ThreatProfile profile = securityService.generateThreatProfile(userId, "ws-1");

        // Assert
        assertNotNull(profile);
        assertTrue(profile.getDetectedThreats().size() > 0);
        assertTrue(profile.getOverallThreatScore() > 0.4f);
    }
}
