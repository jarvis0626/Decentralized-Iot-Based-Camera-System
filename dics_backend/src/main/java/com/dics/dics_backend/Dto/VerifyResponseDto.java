package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO for verification response.
 * Contains the verification result and details.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyResponseDto {

    @JsonProperty("is_valid")
    private Boolean isValid;

    @JsonProperty("is_tampered")
    private Boolean isTampered;

    @JsonProperty("stored_hash")
    private String storedHash;

    @JsonProperty("computed_hash")
    private String computedHash;

    @JsonProperty("camera_id")
    private String cameraId;

    @JsonProperty("segment_start")
    private LocalDateTime segmentStart;

    @JsonProperty("segment_end")
    private LocalDateTime segmentEnd;

    @JsonProperty("blockchain_tx_id")
    private String blockchainTxId;

    @JsonProperty("blockchain_block_number")
    private Long blockchainBlockNumber;

    @JsonProperty("verification_timestamp")
    private LocalDateTime verificationTimestamp;

    @JsonProperty("message")
    private String message;
}

