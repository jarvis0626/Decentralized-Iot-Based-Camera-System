package com.dics.dics_backend.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for metadata submission.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetadataSubmitResponse {

    private Boolean success;
    private String txId;
    private String hash;
    private String storedAt;
    private String error;

    public static MetadataSubmitResponse error(String errorMessage) {
        return MetadataSubmitResponse.builder()
                .success(false)
                .error(errorMessage)
                .build();
    }
}

