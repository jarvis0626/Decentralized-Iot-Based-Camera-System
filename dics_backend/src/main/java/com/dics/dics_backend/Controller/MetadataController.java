package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Dto.MetadataSubmitRequest;
import com.dics.dics_backend.Dto.MetadataSubmitResponse;
import com.dics.dics_backend.Dto.MetadataVerifyRequest;
import com.dics.dics_backend.Dto.MetadataVerifyResponse;
import com.dics.dics_backend.Service.CanonicalHashService;
import com.dics.dics_backend.Service.BlockchainSubmitService;
import com.dics.dics_backend.Service.MetadataService;
import com.dics.dics_backend.Service.WebSocketEventService;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Controller for video metadata submission and verification.
 * Handles POST /api/metadata/submit and POST /api/metadata/verify endpoints.
 */
@RestController
@RequestMapping("/api/metadata")
public class MetadataController {

    private static final Logger logger = LoggerFactory.getLogger(MetadataController.class);

    private final MetadataService metadataService;
    private final CanonicalHashService canonicalHashService;
    private final BlockchainSubmitService blockchainSubmitService;
    private final WebSocketEventService webSocketEventService;
    private final VideoHashLogRepository videoHashLogRepository;

    @Value("${dics.blockchain.fallback-key:}")
    private String blockchainFallbackKey;

    @Value("${dics.demo-mode:true}")
    private boolean demoMode;

    public MetadataController(
            MetadataService metadataService,
            CanonicalHashService canonicalHashService,
            BlockchainSubmitService blockchainSubmitService,
            WebSocketEventService webSocketEventService,
            VideoHashLogRepository videoHashLogRepository
    ) {
        this.metadataService = metadataService;
        this.canonicalHashService = canonicalHashService;
        this.blockchainSubmitService = blockchainSubmitService;
        this.webSocketEventService = webSocketEventService;
        this.videoHashLogRepository = videoHashLogRepository;
    }

    /**
     * POST /api/metadata/submit
     * Submit video metadata for hashing and blockchain anchoring.
     */
    @PostMapping("/submit")
    public ResponseEntity<MetadataSubmitResponse> submitMetadata(
            @Valid @RequestBody MetadataSubmitRequest request
    ) {
        try {
            logger.info("Received metadata submission: cameraId={}, segment={} to {}", 
                    request.getCameraId(), request.getSegmentStart(), request.getSegmentEnd());

            // Validate request
            if (request.getCameraId() == null || request.getCameraId().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(MetadataSubmitResponse.error("camera_id is required"));
            }

            // Convert request to DTO for canonicalization
            Map<String, Object> metadataMap = new HashMap<>();
            metadataMap.put("camera_id", request.getCameraId());
            metadataMap.put("dvr_id", request.getDvrId() != null ? request.getDvrId() : "");
            metadataMap.put("segment_start", request.getSegmentStart());
            metadataMap.put("segment_end", request.getSegmentEnd());
            metadataMap.put("file_name", request.getFileName() != null ? request.getFileName() : "");
            metadataMap.put("file_size_bytes", request.getFileSizeBytes() != null ? request.getFileSizeBytes() : 0L);
            metadataMap.put("firmware_version", request.getFirmwareVersion() != null ? request.getFirmwareVersion() : "");
            metadataMap.put("edge_id", request.getEdgeId() != null ? request.getEdgeId() : "");

            // Add location if provided
            if (request.getLocation() != null) {
                Map<String, Object> locationMap = new HashMap<>();
                locationMap.put("lat", request.getLocation().get("lat"));
                locationMap.put("lon", request.getLocation().get("lon"));
                metadataMap.put("location", locationMap);
            }

            // Canonicalize and compute hash
            String canonicalJson = canonicalHashService.toCanonicalJson(metadataMap);
            String computedHash = canonicalHashService.sha256Hex(canonicalJson);

            logger.debug("Computed canonical hash: {}", computedHash);

            // Check for duplicates (idempotency)
            Optional<VideoHashLog> existing = videoHashLogRepository.findLatestByCameraAndSegment(
                    request.getCameraId(),
                    request.getSegmentStart(),
                    request.getSegmentEnd()
            );

            String txId;
            LocalDateTime storedAt = LocalDateTime.now();

            if (existing.isPresent() && existing.get().getCanonicalMetadataHash().equals(computedHash)) {
                // Duplicate submission - return existing record
                VideoHashLog existingLog = existing.get();
                txId = existingLog.getBlockchainTxId() != null ? existingLog.getBlockchainTxId() : "duplicate";
                storedAt = existingLog.getCreatedAt();
                logger.info("Duplicate submission detected, returning existing record");
            } else {
                // Store in database
                VideoHashLog hashLog = VideoHashLog.builder()
                        .cameraId(request.getCameraId())
                        .dvrId(request.getDvrId())
                        .segmentStart(request.getSegmentStart())
                        .segmentEnd(request.getSegmentEnd())
                        .fileSizeBytes(request.getFileSizeBytes())
                        .canonicalMetadataHash(computedHash)
                        .producerId(request.getEdgeId() != null ? request.getEdgeId() : "DICS_Backend")
                        .build();

                hashLog = videoHashLogRepository.save(hashLog);

                // Submit to blockchain (or DB fallback)
                try {
                    if (blockchainSubmitService.isBlockchainAvailable() && !demoMode) {
                        txId = blockchainSubmitService.submitHash(
                                request.getCameraId(),
                                request.getSegmentStart(),
                                request.getSegmentEnd(),
                                computedHash,
                                hashLog.getProducerId()
                        );
                        hashLog.setBlockchainTxId(txId);
                        hashLog.setBlockchainSubmittedAt(LocalDateTime.now());
                        videoHashLogRepository.save(hashLog);
                        logger.info("Successfully submitted to blockchain: txId={}", txId);
                    } else {
                        // DB fallback mode
                        txId = "dbrow:" + hashLog.getId();
                        if (blockchainFallbackKey != null && !blockchainFallbackKey.isEmpty()) {
                            // Compute HMAC for tamper detection
                            String hmac = computeHMAC(computedHash, blockchainFallbackKey);
                            logger.debug("Computed HMAC for DB fallback: {}", hmac);
                        }
                        logger.info("Using DB fallback mode: txId={}", txId);
                    }
                } catch (Exception e) {
                    logger.error("Failed to submit to blockchain, using DB fallback", e);
                    txId = "dbrow:" + hashLog.getId();
                }
            }

            // Broadcast WebSocket event
            Map<String, Object> event = new HashMap<>();
            event.put("type", "metadata_anchored");
            event.put("timestamp", OffsetDateTime.now().toString());
            event.put("camera_id", request.getCameraId());
            event.put("hash", computedHash);
            event.put("tx_id", txId);
            event.put("segment_start", request.getSegmentStart().toString());
            event.put("segment_end", request.getSegmentEnd().toString());
            webSocketEventService.broadcastMetadataAnchored(event);

            // Return response
            MetadataSubmitResponse response = MetadataSubmitResponse.builder()
                    .success(true)
                    .txId(txId)
                    .hash(computedHash)
                    .storedAt(storedAt.toString())
                    .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error submitting metadata", e);
            return ResponseEntity.status(500)
                    .body(MetadataSubmitResponse.error("Internal server error: " + e.getMessage()));
        }
    }

    /**
     * POST /api/metadata/verify
     * Verify metadata integrity by recomputing hash and comparing with stored hash.
     */
    @PostMapping("/verify")
    public ResponseEntity<MetadataVerifyResponse> verifyMetadata(
            @Valid @RequestBody MetadataVerifyRequest request
    ) {
        try {
            logger.info("Verifying metadata: cameraId={}", request.getCameraId());

            // Recompute canonical hash from provided metadata
            Map<String, Object> metadataMap = new HashMap<>();
            if (request.getMetadata() != null) {
                metadataMap.putAll(request.getMetadata());
            } else if (request.getCameraId() != null && request.getSegmentStart() != null && request.getSegmentEnd() != null) {
                // Fetch from database
                Optional<VideoHashLog> logOpt = videoHashLogRepository.findLatestByCameraAndSegment(
                        request.getCameraId(),
                        request.getSegmentStart(),
                        request.getSegmentEnd()
                );
                if (logOpt.isEmpty()) {
                    return ResponseEntity.ok(MetadataVerifyResponse.builder()
                            .match(false)
                            .computedHash(null)
                            .storedHash(null)
                            .differences("No stored record found")
                            .build());
                }
                VideoHashLog log = logOpt.get();
                metadataMap.put("camera_id", log.getCameraId());
                metadataMap.put("dvr_id", log.getDvrId());
                metadataMap.put("segment_start", log.getSegmentStart());
                metadataMap.put("segment_end", log.getSegmentEnd());
                metadataMap.put("file_size_bytes", log.getFileSizeBytes());
            } else {
                return ResponseEntity.badRequest()
                        .body(MetadataVerifyResponse.builder()
                                .match(false)
                                .differences("Either metadata or camera_id+segment window must be provided")
                                .build());
            }

            // Compute hash
            String canonicalJson = canonicalHashService.toCanonicalJson(metadataMap);
            String computedHash = canonicalHashService.sha256Hex(canonicalJson);

            // Fetch stored hash
            Optional<VideoHashLog> logOpt = videoHashLogRepository.findLatestByCameraAndSegment(
                    (String) metadataMap.get("camera_id"),
                    (LocalDateTime) metadataMap.get("segment_start"),
                    (LocalDateTime) metadataMap.get("segment_end")
            );

            if (logOpt.isEmpty()) {
                return ResponseEntity.ok(MetadataVerifyResponse.builder()
                        .match(false)
                        .computedHash(computedHash)
                        .storedHash(null)
                        .differences("No stored record found")
                        .build());
            }

            VideoHashLog log = logOpt.get();
            String storedHash = log.getCanonicalMetadataHash();
            boolean match = computedHash.equals(storedHash);

            String differences = match ? null : 
                    String.format("Hash mismatch: computed=%s, stored=%s", computedHash, storedHash);

            MetadataVerifyResponse response = MetadataVerifyResponse.builder()
                    .match(match)
                    .computedHash(computedHash)
                    .storedHash(storedHash)
                    .txId(log.getBlockchainTxId())
                    .differences(differences)
                    .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error verifying metadata", e);
            return ResponseEntity.status(500)
                    .body(MetadataVerifyResponse.builder()
                            .match(false)
                            .differences("Verification error: " + e.getMessage())
                            .build());
        }
    }

    /**
     * Compute HMAC for DB fallback mode.
     */
    private String computeHMAC(String data, String key) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            javax.crypto.spec.SecretKeySpec secretKey = new javax.crypto.spec.SecretKeySpec(
                    key.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] hmacBytes = mac.doFinal(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hmacBytes) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            logger.error("Error computing HMAC", e);
            return "";
        }
    }
}

