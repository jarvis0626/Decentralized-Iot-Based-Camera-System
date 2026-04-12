package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Controller for provenance/lineage queries.
 * GET /api/provenance/{camera_id} - Get Merkle lineage for a camera
 */
@RestController
@RequestMapping("/api/provenance")
public class ProvenanceController {

    private static final Logger logger = LoggerFactory.getLogger(ProvenanceController.class);

    private final VideoHashLogRepository videoHashLogRepository;

    public ProvenanceController(VideoHashLogRepository videoHashLogRepository) {
        this.videoHashLogRepository = videoHashLogRepository;
    }

    /**
     * GET /api/provenance/{camera_id}
     * Get Merkle lineage for a camera's segments.
     * Optional query param: ?segment=... to filter by specific segment
     */
    @GetMapping("/{camera_id}")
    public ResponseEntity<Map<String, Object>> getProvenance(
            @PathVariable("camera_id") String cameraId,
            @RequestParam(required = false) String segment
    ) {
        try {
            logger.debug("Fetching provenance for camera: {}", cameraId);

            // Fetch all segments for this camera
            List<VideoHashLog> logs = videoHashLogRepository.findByCameraId(cameraId);

            if (logs.isEmpty()) {
                return ResponseEntity.ok(Map.of(
                        "camera_id", cameraId,
                        "segments", Collections.emptyList(),
                        "merkle_root", null
                ));
            }

            // Sort by segment start time
            logs.sort(Comparator.comparing(VideoHashLog::getSegmentStart));

            // Build lineage chain
            List<Map<String, Object>> segments = new ArrayList<>();
            String prevHash = null;

            for (VideoHashLog log : logs) {
                Map<String, Object> segmentData = new HashMap<>();
                segmentData.put("segment_start", log.getSegmentStart().toString());
                segmentData.put("segment_end", log.getSegmentEnd().toString());
                segmentData.put("hash", log.getCanonicalMetadataHash());
                segmentData.put("prev_hash", prevHash);
                segmentData.put("tx_id", log.getBlockchainTxId());
                segmentData.put("anchor_timestamp", log.getBlockchainSubmittedAt() != null ? 
                        log.getBlockchainSubmittedAt().toString() : null);
                segmentData.put("producer_id", log.getProducerId());
                segmentData.put("trust_score", computeTrustScore(log));
                segmentData.put("tampered", false); // In production, check if hash matches recomputed value

                segments.add(segmentData);
                prevHash = log.getCanonicalMetadataHash();
            }

            // Compute Merkle root (simplified - in production, use proper Merkle tree)
            String merkleRoot = computeMerkleRoot(logs);

            Map<String, Object> response = new HashMap<>();
            response.put("camera_id", cameraId);
            response.put("segments", segments);
            response.put("merkle_root", merkleRoot);
            response.put("total_segments", segments.size());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error fetching provenance", e);
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Compute trust score for a segment (0.0 to 1.0).
     */
    private double computeTrustScore(VideoHashLog log) {
        double score = 0.5; // Base score

        // +0.3 if anchored on blockchain
        if (log.getBlockchainTxId() != null && !log.getBlockchainTxId().startsWith("dbrow:")) {
            score += 0.3;
        }

        // +0.2 if confirmed (has blockchain_submitted_at)
        if (log.getBlockchainSubmittedAt() != null) {
            score += 0.2;
        }

        return Math.min(1.0, score);
    }

    /**
     * Compute Merkle root for all segments (simplified implementation).
     * In production, use proper Merkle tree algorithm.
     */
    private String computeMerkleRoot(List<VideoHashLog> logs) {
        if (logs.isEmpty()) {
            return null;
        }

        // Simple implementation: hash all segment hashes together
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            for (VideoHashLog log : logs) {
                digest.update(log.getCanonicalMetadataHash().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            byte[] rootBytes = digest.digest();
            StringBuilder hexString = new StringBuilder();
            for (byte b : rootBytes) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            logger.error("Error computing Merkle root", e);
            return null;
        }
    }
}

