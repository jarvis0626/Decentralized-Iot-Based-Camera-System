package com.dics.dics_backend.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for Edge Agent hash submission response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EdgeAgentSubmitResponseDto {
    private boolean success;
    private String txId;
    private String message;
    private String computedHash;
    private String submittedHash;
    private boolean hashMatch;
    private boolean signatureValid;
}

