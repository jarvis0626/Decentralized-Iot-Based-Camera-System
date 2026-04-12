package com.dics.dics_backend.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for blockchain hash submission response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainSubmitResponseDto {
    private boolean success;
    private String txId;
    private String hash;
    private String canonicalJson;
    private String message;
}

