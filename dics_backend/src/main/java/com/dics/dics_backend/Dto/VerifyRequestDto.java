package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO for verification request.
 * Contains the metadata to verify against stored blockchain hash.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyRequestDto {

    @JsonProperty("camera_id")
    @NotBlank(message = "Camera ID is required")
    @Size(max = 128, message = "Camera ID must be less than 128 characters")
    private String cameraId;

    @JsonProperty("dvr_id")
    @Size(max = 128, message = "DVR ID must be less than 128 characters")
    private String dvrId;

    @JsonProperty("segment_start")
    @NotNull(message = "Segment start time is required")
    private LocalDateTime segmentStart;

    @JsonProperty("segment_end")
    @NotNull(message = "Segment end time is required")
    private LocalDateTime segmentEnd;

    @JsonProperty("duration_seconds")
    private Long durationSeconds; // Optional - will be computed from timestamps if not provided

    @JsonProperty("file_size_bytes")
    private Long fileSizeBytes; // Optional - will be estimated if not provided

    @JsonProperty("video_checksum")
    private String videoChecksum; // Optional - will be automatically generated if not provided

    @JsonProperty("firmware_version")
    @Size(max = 128, message = "Firmware version must be less than 128 characters")
    private String firmwareVersion;

    @JsonProperty("metadata_version")
    @Size(max = 32, message = "Metadata version must be less than 32 characters")
    private String metadataVersion;
}

