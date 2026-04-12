package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;

import java.time.LocalDateTime;

/**
 * Service for orchestrating video integrity verification workflow.
 */
public interface VideoIntegrityService {
    
    /**
     * Process a video segment: generate metadata, compute hash, store, and submit to blockchain.
     * 
     * @param cameraId Camera identifier
     * @param dvrId DVR identifier
     * @param segmentStart Segment start timestamp
     * @param segmentEnd Segment end timestamp
     * @param durationSeconds Duration in seconds
     * @param fileSizeBytes File size in bytes
     * @param videoChecksum SHA-256 checksum of video file
     * @param firmwareVersion Firmware version
     * @return VideoHashLog entity
     * @throws Exception if processing fails
     */
    VideoHashLog processVideoSegment(
            String cameraId,
            String dvrId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            Long durationSeconds,
            Long fileSizeBytes,
            String videoChecksum,
            String firmwareVersion
    ) throws Exception;
    
    /**
     * Verify video integrity by recomputing hash and comparing with stored hash.
     * 
     * @param cameraId Camera identifier
     * @param segmentStart Segment start timestamp
     * @param segmentEnd Segment end timestamp
     * @param metadata Metadata to verify
     * @return true if hash matches, false if tampered
     * @throws Exception if verification fails
     */
    boolean verifyIntegrity(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            VideoMetadataDto metadata
    ) throws Exception;
}

