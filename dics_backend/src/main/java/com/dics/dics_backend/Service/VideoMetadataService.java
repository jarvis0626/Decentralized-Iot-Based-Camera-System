package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;

/**
 * Service for generating canonical video metadata.
 */
public interface VideoMetadataService {
    
    /**
     * Generate canonical metadata from video segment information.
     * 
     * @param cameraId Camera identifier
     * @param dvrId DVR identifier (optional)
     * @param segmentStart Segment start timestamp
     * @param segmentEnd Segment end timestamp
     * @param durationSeconds Duration in seconds
     * @param fileSizeBytes File size in bytes
     * @param videoChecksum SHA-256 checksum of video file
     * @param firmwareVersion Firmware version
     * @return VideoMetadataDto with canonical metadata
     */
    VideoMetadataDto generateMetadata(
            String cameraId,
            String dvrId,
            java.time.LocalDateTime segmentStart,
            java.time.LocalDateTime segmentEnd,
            Long durationSeconds,
            Long fileSizeBytes,
            String videoChecksum,
            String firmwareVersion
    );
}

