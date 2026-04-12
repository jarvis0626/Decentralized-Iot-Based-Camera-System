package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * DTO for blockchain hash submission request.
 * Automatically computes canonical metadata and hash from provided parameters.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainSubmitRequestDto {

    @NotBlank(message = "cameraId is required")
    private String cameraId;

    @NotNull(message = "segmentStart is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime segmentStart;

    @NotNull(message = "segmentEnd is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime segmentEnd;

    // Optional fields - will be computed automatically if not provided
    private String dvrId;
    private Long fileSizeBytes; // Optional - will be estimated from duration if not provided
    private String firmwareVersion;
}

