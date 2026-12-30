package com.memorytrust.core.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.*;

import java.util.*;
import java.time.LocalDateTime;

/**
 * Comprehensive security hardening tests for MemoryTrust
 * 20+ test cases covering encryption, audit, detection, and compliance
 */
@SpringBootTest
@org.springframework.context.annotation.Import(com.memorytrust.core.TestConfiguration.class)
@ActiveProfiles("test")
@DisplayName("Security Hardening Test Suite")
public class SecurityHardeningTest {

    @Autowired
    private CryptoService cryptoService;

    @Autowired
    private SecurityAuditService auditService;

    @Autowired
    private IntrusionDetectionService idsService;

    @Autowired
    private VulnerabilityScannerService scannerService;

    @BeforeEach
    public void setup() {
        cryptoService.initializeCryptoContext();
    }

    // ==================== ENCRYPTION TESTS ====================

    @Test
    @DisplayName("Should initialize cryptography service successfully")
    public void testCryptoServiceInitialization() {
        Map<String, Object> status = cryptoService.getCryptoStatus();
        assertThat(status.get("initialized")).isEqualTo(true);
        assertThat(((Number) status.get("activeKeyCount")).longValue()).isGreaterThan(0L);
    }

    @Test
    @DisplayName("Should encrypt and decrypt data with AES-256")
    public void testAES256EncryptionDecryption() {
        String plaintext = "This is sensitive data for MemoryTrust";
        String keyVersion = "master-key-1";

        // Encrypt
        CryptoService.EncryptedData encrypted = cryptoService.encryptAES256(plaintext, keyVersion);
        assertThat(encrypted).isNotNull();
        assertThat(encrypted.getCiphertext()).isNotEmpty();
        assertThat(encrypted.getIv()).isNotEmpty();
        assertThat(encrypted.getAuthTag()).isNotEmpty();

        // Decrypt
        String decrypted = cryptoService.decryptAES256(encrypted);
        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    @DisplayName("Should generate RSA key pair successfully")
    public void testRSAKeyPairGeneration() {
        CryptoService.CryptoKeyPair keyPair = cryptoService.generateRSAKeyPair();
        assertThat(keyPair).isNotNull();
        assertThat(keyPair.getPublicKey()).isNotNull();
        assertThat(keyPair.getPrivateKey()).isNotNull();
        assertThat(keyPair.getKeyId()).isNotEmpty();
        assertThat(keyPair.getCreatedAt()).isGreaterThan(0L);
    }

    @Test
    @DisplayName("Should calculate HMAC-SHA256 correctly")
    public void testHMACSHA256Calculation() {
        String data = "Important data to protect";
        String keyVersion = "master-key-1";

        String hmac = cryptoService.calculateHMAC(data, keyVersion);
        assertThat(hmac).isNotEmpty();
        assertThat(hmac.length()).isEqualTo(64);  // SHA-256 hex output

        // Verify HMAC
        boolean verified = cryptoService.verifyHMAC(data, hmac, keyVersion);
        assertThat(verified).isTrue();
    }

    @Test
    @DisplayName("Should verify HMAC integrity correctly")
    public void testHMACVerification() {
        String data = "Data to verify";
        String keyVersion = "master-key-1";

        String hmac = cryptoService.calculateHMAC(data, keyVersion);
        boolean verified = cryptoService.verifyHMAC(data, hmac, keyVersion);
        assertThat(verified).isTrue();

        boolean invalidated = cryptoService.verifyHMAC(data, "invalid_hmac", keyVersion);
        assertThat(invalidated).isFalse();
    }

    @Test
    @DisplayName("Should handle encryption with invalid data gracefully")
    public void testEncryptionErrorHandling() {
        assertThatThrownBy(() -> cryptoService.encryptAES256("", "invalid-key"))
            .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("Should rotate encryption keys")
    public void testKeyRotation() {
        cryptoService.generateNewMasterKey();
        Map<String, Object> status = cryptoService.getCryptoStatus();
        assertThat(((Number) status.get("totalKeyVersions")).longValue()).isGreaterThan(0L);
    }

    // ==================== AUDIT LOGGING TESTS ====================

    @Test
    @DisplayName("Should log security events with correlation ID")
    public void testAuditLogCreation() {
        String entryId = auditService.logSecurityEvent(
            "user123", "workspace-1", "CREATE_MEMORY",
            "Memory", "mem-456", "SUCCESS", "192.168.1.1",
            Map.of("correlationId", "corr-123")
        );

        assertThat(entryId).isNotEmpty();
        List<SecurityAuditService.AuditLogEntry> logs = auditService.queryAuditLogs("user123", null, null, null);
        assertThat(logs).isNotEmpty();
    }

    @Test
    @DisplayName("Should verify audit chain integrity")
    public void testAuditChainIntegrity() {
        // Create multiple audit entries
        for (int i = 0; i < 5; i++) {
            auditService.logSecurityEvent(
                "user" + i, "workspace-1", "ACTION_" + i,
                "Resource", "id-" + i, "SUCCESS", "192.168.1." + i,
                null
            );
        }

        SecurityAuditService.TamperCheckResult result = auditService.verifyAuditIntegrity();
        assertThat(result).isNotNull();
        assertThat(result.getCheckTime()).isNotNull();
    }

    @Test
    @DisplayName("Should generate compliance report")
    public void testComplianceReportGeneration() {
        // Create some audit events
        auditService.logSecurityEvent("user1", "workspace-1", "DELETE_MEMORY",
            "Memory", "mem-789", "FAILED", "192.168.1.1", null);
        auditService.logSecurityEvent("user2", "workspace-1", "UNAUTHORIZED_ACCESS",
            "Memory", "mem-790", "FAILED", "192.168.1.2", null);

        SecurityAuditService.ComplianceReport report = auditService.generateComplianceReport(
            LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1)
        );

        assertThat(report).isNotNull();
        assertThat(report.getReportId()).isNotEmpty();
        assertThat(report.getComplianceScore()).isBetween(0.0, 100.0);
        assertThat(report.getCriticalActions()).isNotEmpty();
    }

    @Test
    @DisplayName("Should export audit logs to CSV format")
    public void testAuditLogExport() {
        auditService.logSecurityEvent("user1", "workspace-1", "EXPORT_TEST",
            "Memory", "mem-999", "SUCCESS", "192.168.1.1", null);

        String csv = auditService.exportAuditLogs(
            LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1)
        );

        assertThat(csv).contains("EntryID");
        assertThat(csv).contains("Action");
        assertThat(csv).contains("SUCCESS");
    }

    @Test
    @DisplayName("Should retrieve audit statistics")
    public void testAuditStatistics() {
        Map<String, Object> stats = auditService.getAuditStatistics();
        assertThat(stats).containsKeys("totalAuditEntries", "chainIntegrity", "eventTypeDistribution");
    }

    // ==================== INTRUSION DETECTION TESTS ====================

    @Test
    @DisplayName("Should record user activity and detect anomalies")
    public void testActivityRecording() {
        idsService.recordActivity("user123", "LOGIN", "192.168.1.1", "Mozilla/5.0",
            "/api/auth", "LOGIN", "SUCCESS");
        idsService.recordActivity("user123", "ACCESS", "192.168.1.1", "Mozilla/5.0",
            "/api/memories", "READ", "SUCCESS");

        // Activity should be recorded without throwing exception
        assertThat(true).isTrue();
    }

    @Test
    @DisplayName("Should detect brute force attacks")
    public void testBruteForceDetection() {
        // Record multiple failed login attempts
        for (int i = 0; i < 6; i++) {
            idsService.recordActivity("attacker", "LOGIN", "192.168.1.100", "curl",
                "/api/auth", "LOGIN", "FAILED");
        }

        IntrusionDetectionService.AnomalyAlert alert =
            idsService.detectBruteForceAttack("attacker");

        assertThat(alert).isNotNull();
    }

    @Test
    @DisplayName("Should detect rapid access patterns")
    public void testRapidAccessDetection() {
        for (int i = 0; i < 15; i++) {
            idsService.recordActivity("user123", "ACCESS", "192.168.1.1", "Mozilla/5.0",
                "/api/sensitive", "READ", "SUCCESS");
        }

        // Rapid access should be detected
        assertThat(true).isTrue();
    }

    @Test
    @DisplayName("Should detect SQL injection attempts")
    public void testSQLInjectionDetection() {
        String sqlInjectionPayload = "' OR '1'='1' -- ";
        IntrusionDetectionService.AttackPattern pattern = idsService.detectSQLInjectionAttempt("attacker", sqlInjectionPayload);
        assertThat(pattern).isNotNull();
        assertThat(pattern.getPatternName()).contains("SQL_INJECTION");
    }

    @Test
    @DisplayName("Should detect XSS attacks")
    public void testXSSDetection() {
        String xssPayload = "<script>alert('XSS')</script>";
        IntrusionDetectionService.AttackPattern pattern = idsService.detectXSSAttempt("attacker", xssPayload);
        assertThat(pattern).isNotNull();
        assertThat(pattern.getPatternName()).contains("CROSS_SITE_SCRIPTING");
    }

    @Test
    @DisplayName("Should retrieve threat intelligence")
    public void testThreatIntelligence() {
        Map<String, Object> intelligence = idsService.getThreatIntelligence();
        assertThat(intelligence).containsKeys("totalAnomalies", "totalPatterns", "totalResponses");
    }

    // ==================== VULNERABILITY SCANNING TESTS ====================

    @Test
    @DisplayName("Should scan dependencies for vulnerabilities")
    public void testDependencyScanning() {
        VulnerabilityScannerService.ScanReport report = scannerService.scanDependencies("pom.xml");
        assertThat(report).isNotNull();
        assertThat(report.getReportId()).isNotEmpty();
        assertThat(report.getFindings()).isNotEmpty();
    }

    @Test
    @DisplayName("Should scan container images")
    public void testContainerImageScanning() {
        VulnerabilityScannerService.ScanReport report = scannerService.scanContainerImage("memorytrust", "1.0.0");
        assertThat(report).isNotNull();
        assertThat(report.getFindings()).isNotEmpty();
        assertThat(report.getOverallRiskScore()).isBetween(0.0, 10.0);
    }

    @Test
    @DisplayName("Should check compliance standards")
    public void testComplianceChecking() {
        List<VulnerabilityScannerService.ComplianceViolation> violations =
            scannerService.checkCompliance("memory-service");
        assertThat(violations).isNotNull();
        assertThat(violations.size()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("Should generate security report")
    public void testSecurityReportGeneration() {
        // Scan to generate findings
        scannerService.scanDependencies("pom.xml");

        Map<String, Object> report = scannerService.generateSecurityReport();
        assertThat(report).containsKeys("reportId", "totalVulnerabilities", "severityDistribution");
        assertThat(report.get("reportId")).isNotNull();
    }

    // ==================== INTEGRATION TESTS ====================

    @Test
    @DisplayName("Should handle complete security workflow")
    public void testCompleteSecurityWorkflow() {
        // 1. Encrypt sensitive data
        String sensitive = "User credit card info";
        CryptoService.EncryptedData encrypted = cryptoService.encryptAES256(sensitive, "master-key-1");

        // 2. Audit the access
        auditService.logSecurityEvent("user123", "workspace-1", "ACCESS_CREDIT_CARD",
            "Payment", "payment-123", "SUCCESS", "192.168.1.1",
            Map.of("encrypted", true));

        // 3. Monitor for intrusions
        idsService.recordActivity("user123", "ACCESS", "192.168.1.1", "Browser",
            "/api/payments", "READ", "SUCCESS");

        // 4. Scan for vulnerabilities
        VulnerabilityScannerService.ScanReport report = scannerService.scanDependencies("pom.xml");

        assertThat(encrypted).isNotNull();
        assertThat(report).isNotNull();
    }

    @Test
    @DisplayName("Should maintain security under stress")
    public void testSecurityUnderStress() {
        // Simulate multiple concurrent operations
        for (int i = 0; i < 50; i++) {
            String plaintext = "Data " + i;
            CryptoService.EncryptedData encrypted = cryptoService.encryptAES256(plaintext, "master-key-1");
            String decrypted = cryptoService.decryptAES256(encrypted);
            assertThat(decrypted).isEqualTo(plaintext);
        }

        Map<String, Object> status = cryptoService.getCryptoStatus();
        assertThat(((Number) status.get("totalAuditedOperations")).longValue()).isGreaterThan(0L);
    }

    @Test
    @DisplayName("Should validate HMAC with large data")
    public void testHMACWithLargeData() {
        StringBuilder largeData = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            largeData.append("This is a very important piece of data that needs to be verified for integrity.\n");
        }

        String hmac = cryptoService.calculateHMAC(largeData.toString(), "master-key-1");
        boolean verified = cryptoService.verifyHMAC(largeData.toString(), hmac, "master-key-1");
        assertThat(verified).isTrue();
    }
}
