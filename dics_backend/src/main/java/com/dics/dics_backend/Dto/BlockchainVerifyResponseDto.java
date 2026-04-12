package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for blockchain verification response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainVerifyResponseDto {

    @JsonProperty("match")
    private Boolean match;

    @JsonProperty("computed_hash")
    private String computedHash;

    @JsonProperty("stored_hash")
    private String storedHash;

    @JsonProperty("tx_id")
    private String txId;

    @JsonProperty("evidence")
    private String evidence; // "MATCH" or "TAMPERED"
}

