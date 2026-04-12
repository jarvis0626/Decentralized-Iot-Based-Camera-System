package com.dics.dics_backend.blockchain.encryption;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Encrypted metadata with initialization vector and authentication tag.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EncryptedMetadata {
    private byte[] encryptedData;
    private byte[] iv; // Initialization Vector (12 bytes for GCM)
    private byte[] tag; // Authentication Tag (16 bytes for GCM)
    private String originalMetadataJson; // For reference (optional, can be null after encryption)
}

