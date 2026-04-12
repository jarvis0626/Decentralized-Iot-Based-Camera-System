package com.dics.dics_backend.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for metadata verification.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetadataVerifyResponse {

    private Boolean match;
    private String computedHash;
    private String storedHash;
    private String txId;
    private String differences;
}

