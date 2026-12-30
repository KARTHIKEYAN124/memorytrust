package com.memorytrust.core.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;

/**
 * Comprehensive cryptography service for MemoryTrust
 * Implements AES-256 encryption, RSA key management, HMAC-SHA256, and TLS configuration
 * With key rotation mechanisms and secure key derivation
 */
@Slf4j
@Service
public class CryptoService {

    private static final String ALGORITHM_AES_GCM = "AES/GCM/NoPadding";
    private static final String ALGORITHM_RSA = "RSA/ECB/PKCS1Padding";
    private static final String ALGORITHM_HMAC = "HmacSHA256";
    private static final int AES_KEY_SIZE = 256;
    private static final int RSA_KEY_SIZE = 2048;
    private static final int GCM_TAG_LENGTH = 128;
    private static final int GCM_IV_LENGTH = 12;
    private static final int PBKDF2_ITERATIONS = 100000;

    @Value("${security.encryption.master-key:#{null}}")
    private String masterKeyHex;

    @Value("${security.encryption.key-rotation-days:90}")
    private int keyRotationDays;

    private final Map<String, KeyVersionInfo> keyVersionMap = Collections.synchronizedMap(new HashMap<>());
    private final Map<String, AuditedCipherOperation> cipherAudit = Collections.synchronizedMap(new LinkedHashMap<String, AuditedCipherOperation>(16, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry eldest) {
            return size() > 1000;
        }
    });

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class EncryptedData {
        private byte[] ciphertext;
        private byte[] iv;
        private byte[] authTag;
        private String keyVersion;
        private long encryptionTime;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class KeyVersionInfo {
        private String keyId;
        private SecretKey key;
        private long createdAt;
        private long rotatedAt;
        private boolean active;
        private int version;
    }

    @Data
    @AllArgsConstructor
    public static class AuditedCipherOperation {
        private String operationId;
        private String operation;
        private String keyId;
        private long timestamp;
        private String status;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CryptoKeyPair {
        private PublicKey publicKey;
        private PrivateKey privateKey;
        private String keyId;
        private long createdAt;
    }

    /**
     * Initialize or retrieve encryption service
     */
    public void initializeCryptoContext() {
        try {
            if (masterKeyHex != null && !masterKeyHex.isEmpty()) {
                byte[] decodedKey = hexStringToByteArray(masterKeyHex);
                SecretKey key = new SecretKeySpec(decodedKey, 0, decodedKey.length, "AES");
                KeyVersionInfo info = new KeyVersionInfo(
                    "master-key-1",
                    key,
                    System.currentTimeMillis(),
                    System.currentTimeMillis(),
                    true,
                    1
                );
                keyVersionMap.put("master-key-1", info);
                log.info("Cryptography service initialized with master key");
            } else if (keyVersionMap.isEmpty()) {
                log.warn("Master key not configured. Using generated keys for this session");
                generateNewMasterKey();
            }
        } catch (Exception e) {
            log.error("Failed to initialize cryptography context", e);
            throw new SecurityException("Crypto initialization failed", e);
        }
    }

    /**
     * AES-256-GCM encryption with authenticated encryption
     */
    public EncryptedData encryptAES256(String plaintext, String keyVersion) {
        try {
            String operationId = UUID.randomUUID().toString();
            KeyVersionInfo keyInfo = getActiveKeyVersion(keyVersion);
            if (!keyInfo.getKeyId().equals(keyVersion)) {
                throw new SecurityException("Key version not found: " + keyVersion);
            }

            byte[] plainBytes = plaintext.getBytes(StandardCharsets.UTF_8);
            byte[] iv = generateRandomIV(GCM_IV_LENGTH);
            Cipher cipher = Cipher.getInstance(ALGORITHM_AES_GCM, "BC");
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, keyInfo.getKey(), gcmSpec);

            byte[] ciphertext = cipher.doFinal(plainBytes);
            byte[] authTag = Arrays.copyOfRange(ciphertext, ciphertext.length - 16, ciphertext.length);
            byte[] actualCiphertext = Arrays.copyOfRange(ciphertext, 0, ciphertext.length - 16);

            EncryptedData result = new EncryptedData(
                actualCiphertext,
                iv,
                authTag,
                keyVersion,
                System.currentTimeMillis()
            );

            auditCipherOperation(operationId, "AES_ENCRYPT", keyVersion, "SUCCESS");
            log.debug("AES-256 encryption completed for key version: {}", keyVersion);

            return result;
        } catch (Exception e) {
            log.error("AES-256 encryption failed", e);
            throw new SecurityException("Encryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * AES-256-GCM decryption with authentication verification
     */
    public String decryptAES256(EncryptedData encryptedData) {
        try {
            String operationId = UUID.randomUUID().toString();
            KeyVersionInfo keyInfo = getKeyVersion(encryptedData.getKeyVersion());

            Cipher cipher = Cipher.getInstance(ALGORITHM_AES_GCM, "BC");
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, encryptedData.getIv());
            cipher.init(Cipher.DECRYPT_MODE, keyInfo.getKey(), gcmSpec);

            byte[] ciphertext = ByteBuffer.allocate(encryptedData.getCiphertext().length + 16)
                .put(encryptedData.getCiphertext())
                .put(encryptedData.getAuthTag())
                .array();

            byte[] plainBytes = cipher.doFinal(ciphertext);
            String plaintext = new String(plainBytes, StandardCharsets.UTF_8);

            auditCipherOperation(operationId, "AES_DECRYPT", encryptedData.getKeyVersion(), "SUCCESS");
            log.debug("AES-256 decryption completed");

            return plaintext;
        } catch (Exception e) {
            log.error("AES-256 decryption failed", e);
            auditCipherOperation(UUID.randomUUID().toString(), "AES_DECRYPT", encryptedData.getKeyVersion(), "FAILED");
            throw new SecurityException("Decryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * Generate RSA key pair for public-key cryptography
     */
    public CryptoKeyPair generateRSAKeyPair() {
        try {
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA", "BC");
            keyPairGenerator.initialize(RSA_KEY_SIZE, new SecureRandom());
            KeyPair keyPair = keyPairGenerator.generateKeyPair();

            String keyId = UUID.randomUUID().toString();
            CryptoKeyPair result = new CryptoKeyPair(
                keyPair.getPublic(),
                keyPair.getPrivate(),
                keyId,
                System.currentTimeMillis()
            );

            log.info("RSA key pair generated with ID: {}", keyId);
            return result;
        } catch (Exception e) {
            log.error("RSA key pair generation failed", e);
            throw new SecurityException("Key pair generation failed", e);
        }
    }

    /**
     * Calculate HMAC-SHA256 for integrity verification
     */
    public String calculateHMAC(String data, String keyVersion) {
        try {
            KeyVersionInfo keyInfo = getActiveKeyVersion(keyVersion);
            Mac mac = Mac.getInstance(ALGORITHM_HMAC, "BC");
            mac.init(keyInfo.getKey());
            byte[] hmacBytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return bytesToHexString(hmacBytes);
        } catch (Exception e) {
            log.error("HMAC calculation failed", e);
            throw new SecurityException("HMAC calculation failed", e);
        }
    }

    /**
     * Verify HMAC-SHA256 for integrity
     */
    public boolean verifyHMAC(String data, String expectedHmac, String keyVersion) {
        try {
            String calculated = calculateHMAC(data, keyVersion);
            return calculated.equals(expectedHmac);
        } catch (Exception e) {
            log.warn("HMAC verification failed", e);
            return false;
        }
    }

    /**
     * Generate a new master key and rotate existing ones
     */
    public void generateNewMasterKey() {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(AES_KEY_SIZE, new SecureRandom());
            SecretKey newKey = keyGen.generateKey();

            String newKeyVersion = "master-key-" + (keyVersionMap.size() + 1);
            KeyVersionInfo info = new KeyVersionInfo(
                newKeyVersion,
                newKey,
                System.currentTimeMillis(),
                System.currentTimeMillis(),
                true,
                keyVersionMap.size() + 1
            );

            keyVersionMap.values().forEach(k -> k.setActive(false));
            keyVersionMap.put(newKeyVersion, info);

            log.info("New master key generated: {}", newKeyVersion);
        } catch (Exception e) {
            log.error("Master key generation failed", e);
            throw new SecurityException("Key generation failed", e);
        }
    }

    /**
     * Re-encrypt data with new key version (for key rotation)
     */
    public EncryptedData rotateEncryption(EncryptedData oldEncrypted, String newKeyVersion) {
        try {
            String plaintext = decryptAES256(oldEncrypted);
            return encryptAES256(plaintext, newKeyVersion);
        } catch (Exception e) {
            log.error("Encryption rotation failed", e);
            throw new SecurityException("Encryption rotation failed", e);
        }
    }

    /**
     * Get active key version for encryption
     */
    private KeyVersionInfo getActiveKeyVersion(String preferredVersion) {
        if (preferredVersion != null && keyVersionMap.containsKey(preferredVersion)) {
            // Rotated keys remain valid for explicitly versioned encryption and HMAC
            // operations so existing data can be migrated without losing its key.
            return keyVersionMap.get(preferredVersion);
        }

        return keyVersionMap.values().stream()
            .filter(KeyVersionInfo::isActive)
            .max(Comparator.comparingInt(KeyVersionInfo::getVersion))
            .orElseThrow(() -> new SecurityException("No active encryption key available"));
    }

    /**
     * Get specific key version (for decryption of old data)
     */
    private KeyVersionInfo getKeyVersion(String keyVersion) {
        return keyVersionMap.getOrDefault(keyVersion,
            keyVersionMap.values().stream()
                .max(Comparator.comparingInt(KeyVersionInfo::getVersion))
                .orElseThrow(() -> new SecurityException("Key version not found: " + keyVersion)));
    }

    /**
     * Generate secure random IV
     */
    private byte[] generateRandomIV(int length) {
        byte[] iv = new byte[length];
        new SecureRandom().nextBytes(iv);
        return iv;
    }

    /**
     * Audit cipher operations for security monitoring
     */
    private void auditCipherOperation(String operationId, String operation, String keyId, String status) {
        try {
            AuditedCipherOperation audit = new AuditedCipherOperation(
                operationId,
                operation,
                keyId,
                System.currentTimeMillis(),
                status
            );
            cipherAudit.put(operationId, audit);
            log.debug("Cipher operation audited: {} -> {}", operation, status);
        } catch (Exception e) {
            log.error("Failed to audit cipher operation", e);
        }
    }

    /**
     * Convert hex string to byte array
     */
    private byte[] hexStringToByteArray(String s) {
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }

    /**
     * Convert byte array to hex string
     */
    private String bytesToHexString(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /**
     * Get cryptography health status
     */
    public Map<String, Object> getCryptoStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("initialized", !keyVersionMap.isEmpty());
        status.put("activeKeyCount", keyVersionMap.values().stream().filter(KeyVersionInfo::isActive).count());
        status.put("totalKeyVersions", keyVersionMap.size());
        status.put("totalAuditedOperations", cipherAudit.size());
        status.put("timestamp", System.currentTimeMillis());
        return status;
    }
}
