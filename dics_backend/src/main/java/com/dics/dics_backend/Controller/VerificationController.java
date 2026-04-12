package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Dto.VerifyRequestDto;
import com.dics.dics_backend.Dto.VerifyResponseDto;
import com.dics.dics_backend.Dto.VideoMetadataDto;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import com.dics.dics_backend.Service.CanonicalHashService;
import com.dics.dics_backend.Service.BlockchainQueryService;
import com.dics.dics_backend.Service.VideoIntegrityService;
import com.dics.dics_backend.Service.VideoMetadataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST Controller for video integrity verification.
 */
@RestController
@RequestMapping("/api/video-integrity")
public class VerificationController {

    private static final Logger logger = LoggerFactory.getLogger(VerificationController.class);

    private final VideoIntegrityService videoIntegrityService;
    private final VideoMetadataService videoMetadataService;
    private final CanonicalHashService canonicalHashService;
    private final BlockchainQueryService blockchainQueryService;
    private final VideoHashLogRepository videoHashLogRepository;

    public VerificationController(
            VideoIntegrityService videoIntegrityService,
            VideoMetadataService videoMetadataService,
            CanonicalHashService canonicalHashService,
            BlockchainQueryService blockchainQueryService,
            VideoHashLogRepository videoHashLogRepository
    ) {
        this.videoIntegrityService = videoIntegrityService;
        this.videoMetadataService = videoMetadataService;
        this.canonicalHashService = canonicalHashService;
        this.blockchainQueryService = blockchainQueryService;
        this.videoHashLogRepository = videoHashLogRepository;
    }

    /**
     * Verify video integrity by comparing recomputed hash with stored hash.
     * 
     * POST /api/video-integrity/verify
     */
    @PostMapping("/verify")
    public ResponseEntity<VerifyResponseDto> verifyIntegrity(@Valid @RequestBody VerifyRequestDto request) {
        try {
            logger.info("Verification request received: cameraId={}, segmentStart={}, segmentEnd={}", 
                    request.getCameraId(), request.getSegmentStart(), request.getSegmentEnd());

            // Automatically compute duration from timestamps if not provided
            Long durationSeconds = request.getDurationSeconds();
            if (durationSeconds == null || durationSeconds == 0) {
                durationSeconds = java.time.Duration.between(
                    request.getSegmentStart(), 
                    request.getSegmentEnd()
                ).getSeconds();
                logger.debug("Computed durationSeconds: {} from timestamps", durationSeconds);
            }

            // Automatically compute file size if not provided
            Long fileSizeBytes = request.getFileSizeBytes();
            if (fileSizeBytes == null || fileSizeBytes == 0) {
                // Estimate: ~1 MB per minute
                fileSizeBytes = (durationSeconds / 60L) * 1024L * 1024L;
                logger.debug("Estimated fileSizeBytes: {} from duration", fileSizeBytes);
            }

            // Automatically generate video checksum if not provided
            String videoChecksum = request.getVideoChecksum();
            if (videoChecksum == null || videoChecksum.isEmpty()) {
                // Generate simulated checksum from cameraId and timestamps
                String input = request.getCameraId() + "_" + request.getSegmentStart() + "_" + request.getSegmentEnd();
                try {
                    java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                    byte[] hashBytes = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    StringBuilder hexString = new StringBuilder();
                    for (byte b : hashBytes) {
                        hexString.append(String.format("%02x", b));
                    }
                    videoChecksum = hexString.toString();
                    logger.debug("Generated simulated videoChecksum automatically");
                } catch (Exception e) {
                    logger.warn("Could not generate video checksum, using empty string", e);
                    videoChecksum = "";
                }
            }

            // Convert request DTO to metadata DTO
            VideoMetadataDto metadata = VideoMetadataDto.builder()
                    .cameraId(request.getCameraId())
                    .dvrId(request.getDvrId() != null ? request.getDvrId() : "")
                    .segmentStart(request.getSegmentStart())
                    .segmentEnd(request.getSegmentEnd())
                    .durationSeconds(durationSeconds)
                    .fileSizeBytes(fileSizeBytes)
                    .videoChecksum(videoChecksum)
                    .firmwareVersion(request.getFirmwareVersion() != null ? request.getFirmwareVersion() : "")
                    .metadataVersion("1.0")
                    .build();

            // Recompute hash
            String computedHash = canonicalHashService.computeCanonicalHash(metadata);

            // Get stored hash from blockchain/database
            String storedHash = blockchainQueryService.getLatestHash(
                    request.getCameraId(),
                    request.getSegmentStart(),
                    request.getSegmentEnd()
            );

            // Perform verification
            boolean isValid = videoIntegrityService.verifyIntegrity(
                    request.getCameraId(),
                    request.getSegmentStart(),
                    request.getSegmentEnd(),
                    metadata
            );

            // Build response
            VerifyResponseDto response = VerifyResponseDto.builder()
                    .isValid(isValid)
                    .isTampered(!isValid)
                    .storedHash(storedHash)
                    .computedHash(computedHash)
                    .cameraId(request.getCameraId())
                    .segmentStart(request.getSegmentStart())
                    .segmentEnd(request.getSegmentEnd())
                    .verificationTimestamp(LocalDateTime.now())
                    .message(isValid 
                            ? "Video integrity verified successfully" 
                            : "Video integrity check failed - possible tampering detected")
                    .build();

            // Try to get blockchain transaction ID and block number
            try {
                // This would require additional query - for now, we'll leave it null
                // In production, you'd query the VideoHashLog repository
            } catch (Exception e) {
                logger.warn("Could not retrieve blockchain transaction details", e);
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error during verification", e);
            VerifyResponseDto errorResponse = VerifyResponseDto.builder()
                    .isValid(false)
                    .isTampered(false)
                    .message("Verification error: " + e.getMessage())
                    .verificationTimestamp(LocalDateTime.now())
                    .build();
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * Manual submission endpoint for testing.
     * 
     * POST /api/video-integrity/submit
     */
    @PostMapping("/submit")
    public ResponseEntity<?> submitVideoSegment(@Valid @RequestBody VerifyRequestDto request) {
        try {
            logger.info("Manual submission request: cameraId={}, segmentStart={}, segmentEnd={}", 
                    request.getCameraId(), request.getSegmentStart(), request.getSegmentEnd());

            // Automatically compute duration from timestamps
            Long durationSeconds = request.getDurationSeconds();
            if (durationSeconds == null || durationSeconds == 0) {
                durationSeconds = java.time.Duration.between(
                    request.getSegmentStart(), 
                    request.getSegmentEnd()
                ).getSeconds();
                logger.debug("Computed durationSeconds: {} from timestamps", durationSeconds);
            }

            // Automatically compute file size if not provided
            Long fileSizeBytes = request.getFileSizeBytes();
            if (fileSizeBytes == null || fileSizeBytes == 0) {
                // Estimate: ~1 MB per minute
                fileSizeBytes = (durationSeconds / 60L) * 1024L * 1024L;
                logger.debug("Estimated fileSizeBytes: {} from duration", fileSizeBytes);
            }

            // Automatically generate video checksum if not provided
            String videoChecksum = request.getVideoChecksum();
            if (videoChecksum == null || videoChecksum.isEmpty()) {
                // Generate simulated checksum from cameraId and timestamps
                String input = request.getCameraId() + "_" + request.getSegmentStart() + "_" + request.getSegmentEnd();
                try {
                    java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                    byte[] hashBytes = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    StringBuilder hexString = new StringBuilder();
                    for (byte b : hashBytes) {
                        hexString.append(String.format("%02x", b));
                    }
                    videoChecksum = hexString.toString();
                    logger.debug("Generated simulated videoChecksum automatically");
                } catch (Exception e) {
                    logger.warn("Could not generate video checksum, using empty string", e);
                    videoChecksum = "";
                }
            }

            var hashLog = videoIntegrityService.processVideoSegment(
                    request.getCameraId(),
                    request.getDvrId() != null ? request.getDvrId() : "",
                    request.getSegmentStart(),
                    request.getSegmentEnd(),
                    durationSeconds,
                    fileSizeBytes,
                    videoChecksum,
                    request.getFirmwareVersion() != null ? request.getFirmwareVersion() : ""
            );

            return ResponseEntity.ok(java.util.Map.of(
                    "status", "success",
                    "hashLogId", hashLog.getId(),
                    "canonicalHash", hashLog.getCanonicalMetadataHash(),
                    "blockchainTxId", hashLog.getBlockchainTxId() != null ? hashLog.getBlockchainTxId() : "not_submitted"
            ));

        } catch (Exception e) {
            logger.error("Error during submission", e);
            return ResponseEntity.internalServerError()
                    .body(java.util.Map.of("status", "error", "message", e.getMessage()));
        }
    }

    /**
     * Get all video hash logs.
     * 
     * GET /api/video-integrity/logs
     */
    @GetMapping("/logs")
    public ResponseEntity<List<VideoHashLog>> getAllLogs() {
        try {
            List<VideoHashLog> logs = videoHashLogRepository.findAll();
            logger.info("Returning {} video hash logs", logs.size());
            return ResponseEntity.ok(logs);
        } catch (Exception e) {
            logger.error("Error fetching video hash logs", e);
            return ResponseEntity.internalServerError().build();
        }
    }
}

