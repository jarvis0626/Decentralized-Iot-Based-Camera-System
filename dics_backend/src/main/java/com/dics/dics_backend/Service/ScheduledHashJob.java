package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.DeviceRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Scheduled job that processes video segments twice per day (00:00-12:00 and 12:00-24:00).
 * This is a placeholder that demonstrates the scheduling structure.
 * In production, you would integrate with actual video storage/DVR systems.
 */
@Component
public class ScheduledHashJob {

    private static final Logger logger = LoggerFactory.getLogger(ScheduledHashJob.class);

    private final VideoIntegrityService videoIntegrityService;
    private final DeviceRepo deviceRepo;

    @Value("${dics.video-integrity.enabled:true}")
    private boolean videoIntegrityEnabled;

    @Value("${dics.video-integrity.simulate-video-checksum:true}")
    private boolean simulateVideoChecksum;

    public ScheduledHashJob(
            VideoIntegrityService videoIntegrityService,
            DeviceRepo deviceRepo
    ) {
        this.videoIntegrityService = videoIntegrityService;
        this.deviceRepo = deviceRepo;
    }

    /**
     * Process morning segment (00:00-12:00).
     * Runs daily at 12:05 AM to process the previous day's morning segment.
     */
    @Scheduled(cron = "${dics.video-integrity.morning-cron:0 5 0 * * ?}")
    public void processMorningSegment() {
        if (!videoIntegrityEnabled) {
            logger.debug("Video integrity processing is disabled");
            return;
        }

        logger.info("Starting morning segment processing (00:00-12:00)");

        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDateTime segmentStart = yesterday.atTime(LocalTime.MIDNIGHT);
        LocalDateTime segmentEnd = yesterday.atTime(12, 0);

        processSegmentForAllCameras(segmentStart, segmentEnd, "morning");
    }

    /**
     * Process evening segment (12:00-24:00).
     * Runs daily at 12:05 AM to process the previous day's evening segment.
     */
    @Scheduled(cron = "${dics.video-integrity.evening-cron:0 5 0 * * ?}")
    public void processEveningSegment() {
        if (!videoIntegrityEnabled) {
            logger.debug("Video integrity processing is disabled");
            return;
        }

        logger.info("Starting evening segment processing (12:00-24:00)");

        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDateTime segmentStart = yesterday.atTime(12, 0);
        LocalDateTime segmentEnd = yesterday.atTime(LocalTime.MAX).withNano(0);

        processSegmentForAllCameras(segmentStart, segmentEnd, "evening");
    }

    /**
     * Process video segment for all discovered cameras.
     * In production, this would:
     * 1. Query actual video storage/DVR systems
     * 2. Compute actual video file checksums
     * 3. Get actual file sizes and durations
     * 
     * For now, this is a demonstration that shows the structure.
     */
    private void processSegmentForAllCameras(
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            String segmentType
    ) {
        try {
            List<Device> cameras = deviceRepo.findAll();
            logger.info("Processing {} segment for {} cameras", segmentType, cameras.size());

            for (Device camera : cameras) {
                try {
                    processSegmentForCamera(camera, segmentStart, segmentEnd, segmentType);
                } catch (Exception e) {
                    logger.error("Failed to process segment for camera: {}", camera.getIp(), e);
                }
            }

            logger.info("Completed {} segment processing", segmentType);
        } catch (Exception e) {
            logger.error("Error during {} segment processing", segmentType, e);
        }
    }

    /**
     * Process video segment for a single camera.
     */
    private void processSegmentForCamera(
            Device camera,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            String segmentType
    ) throws Exception {
        String cameraId = camera.getIp(); // Using IP as camera ID
        String dvrId = camera.getModel(); // Using model as DVR ID (adjust as needed)
        String firmwareVersion = camera.getFirmwareVersion();

        // In production, you would:
        // 1. Query video storage system for the segment
        // 2. Compute actual SHA-256 of video file
        // 3. Get actual file size and duration
        // For demonstration, we use simulated values

        Long durationSeconds = computeDurationSeconds(segmentStart, segmentEnd);
        Long fileSizeBytes = simulateVideoChecksum ? generateSimulatedFileSize(durationSeconds) : null;
        String videoChecksum = simulateVideoChecksum ? generateSimulatedChecksum(cameraId, segmentStart, segmentEnd) : null;

        if (videoChecksum == null || fileSizeBytes == null) {
            logger.warn("Skipping camera {} - video checksum or file size not available", cameraId);
            return;
        }

        videoIntegrityService.processVideoSegment(
                cameraId,
                dvrId,
                segmentStart,
                segmentEnd,
                durationSeconds,
                fileSizeBytes,
                videoChecksum,
                firmwareVersion
        );

        logger.info("Processed {} segment for camera: {}", segmentType, cameraId);
    }

    /**
     * Compute duration in seconds between two timestamps.
     */
    private Long computeDurationSeconds(LocalDateTime start, LocalDateTime end) {
        return java.time.Duration.between(start, end).getSeconds();
    }

    /**
     * Generate simulated file size based on duration (for testing).
     * Assumes ~1 MB per minute of video.
     */
    private Long generateSimulatedFileSize(Long durationSeconds) {
        return (durationSeconds / 60L) * 1024L * 1024L; // ~1 MB per minute
    }

    /**
     * Generate simulated checksum (for testing).
     * In production, this would be the actual SHA-256 of the video file.
     */
    private String generateSimulatedChecksum(String cameraId, LocalDateTime start, LocalDateTime end) {
        String input = cameraId + "_" + start.toString() + "_" + end.toString();
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Error generating simulated checksum", e);
        }
    }
}

