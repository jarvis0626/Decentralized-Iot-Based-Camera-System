package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Request DTO for metadata submission.
 * Matches the API specification exactly.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetadataSubmitRequest {

    @NotBlank(message = "camera_id is required")
    @JsonProperty("camera_id")
    private String cameraId;

    @JsonProperty("dvr_id")
    private String dvrId;

    @NotNull(message = "segment_start is required")
    @JsonProperty("segment_start")
    private LocalDateTime segmentStart;

    @NotNull(message = "segment_end is required")
    @JsonProperty("segment_end")
    private LocalDateTime segmentEnd;

    @JsonProperty("file_name")
    private String fileName;

    @JsonProperty("file_size_bytes")
    private Long fileSizeBytes;

    @JsonProperty("firmware_version")
    private String firmwareVersion;

    @JsonProperty("edge_id")
    private String edgeId;

    @JsonProperty("location")
    private Map<String, Double> location; // {"lat": 12.9716, "lon": 77.5946}
}

