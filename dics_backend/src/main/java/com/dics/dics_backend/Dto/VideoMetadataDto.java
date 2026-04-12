package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO for video segment metadata.
 * This represents the canonical metadata structure for a video segment.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VideoMetadataDto {

    @JsonProperty("camera_id")
    private String cameraId;

    @JsonProperty("dvr_id")
    private String dvrId;

    @JsonProperty("segment_start")
    private LocalDateTime segmentStart;

    @JsonProperty("segment_end")
    private LocalDateTime segmentEnd;

    @JsonProperty("duration_seconds")
    private Long durationSeconds;

    @JsonProperty("file_size_bytes")
    private Long fileSizeBytes;

    @JsonProperty("video_checksum")
    private String videoChecksum; // SHA-256 of video file or byte-range

    @JsonProperty("firmware_version")
    private String firmwareVersion;

    @JsonProperty("metadata_version")
    private String metadataVersion;
}

