package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;
import org.springframework.stereotype.Service;

/**
 * Implementation of VideoMetadataService.cd
 * Generates canonical metadata for video segments.
 */
@Service
public class VideoMetadataServiceImpl implements VideoMetadataService {

    private static final String METADATA_VERSION = "1.0";

    @Override
    public VideoMetadataDto generateMetadata(
            String cameraId,
            String dvrId,
            java.time.LocalDateTime segmentStart,
            java.time.LocalDateTime segmentEnd,
            Long durationSeconds,
            Long fileSizeBytes,
            String videoChecksum,
            String firmwareVersion
    ) {
        return VideoMetadataDto.builder()
                .cameraId(cameraId)
                .dvrId(dvrId != null ? dvrId : "")
                .segmentStart(segmentStart)
                .segmentEnd(segmentEnd)
                .durationSeconds(durationSeconds != null ? durationSeconds : 0L)
                .fileSizeBytes(fileSizeBytes != null ? fileSizeBytes : 0L)
                .videoChecksum(videoChecksum != null ? videoChecksum : "")
                .firmwareVersion(firmwareVersion != null ? firmwareVersion : "")
                .metadataVersion(METADATA_VERSION)
                .build();
    }
}

