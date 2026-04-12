package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Request DTO for metadata verification.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetadataVerifyRequest {

    @JsonProperty("camera_id")
    private String cameraId;

    @JsonProperty("segment_start")
    private LocalDateTime segmentStart;

    @JsonProperty("segment_end")
    private LocalDateTime segmentEnd;

    @JsonProperty("metadata")
    private Map<String, Object> metadata; // Alternative: provide full metadata object
}

