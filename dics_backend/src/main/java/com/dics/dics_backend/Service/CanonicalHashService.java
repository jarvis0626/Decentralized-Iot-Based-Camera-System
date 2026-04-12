package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;

/**
 * Service for computing canonical hashes of video metadata.
 */
public interface CanonicalHashService {
    
    /**
     * Convert VideoMetadataDto to canonical JSON string.
     * Canonicalization includes:
     * - Sorting keys alphabetically
     * - Removing whitespace
     * - UTF-8 encoding
     * 
     * @param metadata VideoMetadataDto to canonicalize
     * @return Canonical JSON string
     * @throws Exception if canonicalization fails
     */
    String toCanonicalJson(VideoMetadataDto metadata) throws Exception;
    
    /**
     * Convert any Map/Object to canonical JSON string.
     * Recursively sorts all keys alphabetically for deterministic output.
     * 
     * @param data Any object or Map to canonicalize
     * @return Canonical JSON string
     * @throws Exception if canonicalization fails
     */
    String toCanonicalJson(Object data) throws Exception;
    
    /**
     * Compute SHA-256 hash of canonical JSON metadata.
     * 
     * @param metadata VideoMetadataDto to hash
     * @return SHA-256 hash in hexadecimal format
     * @throws Exception if hashing fails
     */
    String computeCanonicalHash(VideoMetadataDto metadata) throws Exception;
    
    /**
     * Compute SHA-256 hash of any object by first canonicalizing it.
     * 
     * @param data Any object to hash
     * @return SHA-256 hash in hexadecimal format
     * @throws Exception if hashing fails
     */
    String computeCanonicalHash(Object data) throws Exception;
    
    /**
     * Compute SHA-256 hash of a string.
     * 
     * @param input Input string
     * @return SHA-256 hash in hexadecimal format
     */
    String sha256Hex(String input);
}

