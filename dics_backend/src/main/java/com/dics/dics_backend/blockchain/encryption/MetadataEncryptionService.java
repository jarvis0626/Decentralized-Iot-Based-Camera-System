package com.dics.dics_backend.blockchain.encryption;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Service for encrypting and decrypting metadata using AES-256-GCM.
 * 
 * AES-256-GCM provides:
 * - Confidentiality (encryption)
 * - Integrity (authentication tag)
 * - Authenticated encryption
 */
@Service
public class MetadataEncryptionService {

    private static final Logger logger = LoggerFactory.getLogger(MetadataEncryptionService.class);
    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12; // 96 bits
    private static final int GCM_TAG_LENGTH = 16; // 128 bits
    private static final int KEY_LENGTH = 256; // bits

    private final SecretKey secretKey;

    public MetadataEncryptionService(@Value("${dics.encryption.key:}") String encryptionKeyBase64) {
        this.secretKey = initializeSecretKey(encryptionKeyBase64);
        logger.info("MetadataEncryptionService initialized with AES-256-GCM");
    }

    /**
     * Initialize secret key from configuration or generate a new one.
     * 
     * WARNING: In production, use a proper key management system (HashiCorp Vault, AWS KMS, etc.)
     */
    private SecretKey initializeSecretKey(String encryptionKeyBase64) {
        try {
            if (encryptionKeyBase64 != null && !encryptionKeyBase64.isEmpty()) {
                // Use provided key
                byte[] keyBytes = Base64.getDecoder().decode(encryptionKeyBase64);
                if (keyBytes.length != 32) { // 256 bits = 32 bytes
                    throw new IllegalArgumentException("Encryption key must be 32 bytes (256 bits)");
                }
                return new SecretKeySpec(keyBytes, ALGORITHM);
            } else {
                // Generate a new key (for development only)
                logger.warn("No encryption key provided. Generating a new key. " +
                           "WARNING: This key will be lost on restart. Use a proper key management system in production.");
                KeyGenerator keyGenerator = KeyGenerator.getInstance(ALGORITHM);
                keyGenerator.init(KEY_LENGTH);
                SecretKey generatedKey = keyGenerator.generateKey();
                
                // Log the key (for development - remove in production)
                String keyBase64 = Base64.getEncoder().encodeToString(generatedKey.getEncoded());
                logger.warn("Generated encryption key (Base64): {}", keyBase64);
                logger.warn("Add this to application.yml: dics.encryption.key={}", keyBase64);
                
                return generatedKey;
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize encryption key", e);
        }
    }

    /**
     * Encrypt metadata JSON string.
     * 
     * @param metadataJson JSON string to encrypt
     * @return EncryptedMetadata containing encrypted data, IV, and tag
     */
    public EncryptedMetadata encrypt(String metadataJson) {
        try {
            // Generate random IV
            byte[] iv = new byte[GCM_IV_LENGTH];
            SecureRandom random = new SecureRandom();
            random.nextBytes(iv);

            // Initialize cipher
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);

            // Encrypt
            byte[] plaintextBytes = metadataJson.getBytes(StandardCharsets.UTF_8);
            byte[] encryptedData = cipher.doFinal(plaintextBytes);

            // Extract tag (last 16 bytes)
            byte[] tag = new byte[GCM_TAG_LENGTH];
            System.arraycopy(encryptedData, encryptedData.length - GCM_TAG_LENGTH, tag, 0, GCM_TAG_LENGTH);

            // Extract ciphertext (all but last 16 bytes)
            byte[] ciphertext = new byte[encryptedData.length - GCM_TAG_LENGTH];
            System.arraycopy(encryptedData, 0, ciphertext, 0, ciphertext.length);

            logger.debug("Encrypted metadata: {} bytes -> {} bytes (ciphertext) + {} bytes (tag)",
                    plaintextBytes.length, ciphertext.length, tag.length);

            return EncryptedMetadata.builder()
                    .encryptedData(ciphertext)
                    .iv(iv)
                    .tag(tag)
                    .originalMetadataJson(metadataJson) // Keep for reference during development
                    .build();

        } catch (Exception e) {
            logger.error("Error encrypting metadata", e);
            throw new RuntimeException("Encryption failed", e);
        }
    }

    /**
     * Decrypt encrypted metadata.
     * 
     * @param encryptedMetadata EncryptedMetadata to decrypt
     * @return Original JSON string
     */
    public String decrypt(EncryptedMetadata encryptedMetadata) {
        try {
            // Reconstruct encrypted data (ciphertext + tag)
            byte[] ciphertext = encryptedMetadata.getEncryptedData();
            byte[] tag = encryptedMetadata.getTag();
            byte[] encryptedData = new byte[ciphertext.length + tag.length];
            System.arraycopy(ciphertext, 0, encryptedData, 0, ciphertext.length);
            System.arraycopy(tag, 0, encryptedData, ciphertext.length, tag.length);

            // Initialize cipher
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, encryptedMetadata.getIv());
            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

            // Decrypt
            byte[] plaintextBytes = cipher.doFinal(encryptedData);
            String decryptedJson = new String(plaintextBytes, StandardCharsets.UTF_8);

            logger.debug("Decrypted metadata: {} bytes -> {} characters",
                    encryptedData.length, decryptedJson.length());

            return decryptedJson;

        } catch (Exception e) {
            logger.error("Error decrypting metadata", e);
            throw new RuntimeException("Decryption failed", e);
        }
    }

    /**
     * Get the Base64-encoded encryption key (for configuration purposes).
     * WARNING: Only use in development. In production, keys should be managed by a KMS.
     */
    public String getEncryptionKeyBase64() {
        return Base64.getEncoder().encodeToString(secretKey.getEncoded());
    }
}

