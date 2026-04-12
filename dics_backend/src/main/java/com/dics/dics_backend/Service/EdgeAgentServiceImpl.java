package com.dics.dics_backend.Service;

import com.dics.dics_backend.Controller.BlockchainWebSocketController;
import com.dics.dics_backend.Dto.EdgeAgentSubmitRequestDto;
import com.dics.dics_backend.Dto.EdgeAgentSubmitResponseDto;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementation of EdgeAgentService.
 * Handles edge agent submissions with signature verification.
 */
@Service
public class EdgeAgentServiceImpl implements EdgeAgentService {

    private static final Logger logger = LoggerFactory.getLogger(EdgeAgentServiceImpl.class);

    private final CanonicalHashService canonicalHashService;
    private final BlockchainSubmitService blockchainSubmitService;
    private final VideoHashLogRepository videoHashLogRepository;
    private final BlockchainWebSocketController blockchainWebSocketController;
    private final WebSocketEventService webSocketEventService;

    @Value("${dics.blockchain.producer-id:DICS_Backend}")
    private String producerId;

    @Value("${dics.edge-agent.verify-signature:true}")
    private boolean verifySignature;

    public EdgeAgentServiceImpl(
            CanonicalHashService canonicalHashService,
            BlockchainSubmitService blockchainSubmitService,
            VideoHashLogRepository videoHashLogRepository,
            BlockchainWebSocketController blockchainWebSocketController,
            WebSocketEventService webSocketEventService
    ) {
        this.canonicalHashService = canonicalHashService;
        this.blockchainSubmitService = blockchainSubmitService;
        this.videoHashLogRepository = videoHashLogRepository;
        this.blockchainWebSocketController = blockchainWebSocketController;
        this.webSocketEventService = webSocketEventService;
    }

    @Override
    public EdgeAgentSubmitResponseDto processSubmission(EdgeAgentSubmitRequestDto request) throws Exception {
        logger.info("Processing edge agent submission: edgeId={}, publicKeyId={}", 
                request.getEdgeId(), request.getPublicKeyId());

        // Step 1: Recompute canonical JSON from metadata
        String canonicalJson = canonicalHashService.toCanonicalJson(request.getMetadata());
        logger.debug("Recomputed canonical JSON from metadata");

        // Step 2: Recompute hash
        String computedHash = canonicalHashService.computeCanonicalHash(request.getMetadata());
        logger.info("Computed hash: {}", computedHash);

        // Step 3: Verify hash matches
        boolean hashMatch = computedHash.equals(request.getMetadataHash());
        if (!hashMatch) {
            logger.warn("Hash mismatch! Edge submitted: {}, Computed: {}", 
                    request.getMetadataHash(), computedHash);
        }

        // Step 4: Verify signature (if enabled)
        boolean signatureValid = true;
        if (verifySignature) {
            signatureValid = verifySignature(
                    canonicalJson,
                    request.getSignature(),
                    request.getPublicKeyId()
            );
            if (!signatureValid) {
                logger.warn("Signature verification failed for edgeId={}, publicKeyId={}", 
                        request.getEdgeId(), request.getPublicKeyId());
            }
        }

        // Step 5: Extract metadata fields for storage
        Map<String, Object> metadata = request.getMetadata();
        String cameraId = extractString(metadata, "camera_id");
        String dvrId = extractString(metadata, "dvr_id");
        LocalDateTime segmentStart = extractDateTime(metadata, "segment_start");
        LocalDateTime segmentEnd = extractDateTime(metadata, "segment_end");
        Long durationSeconds = extractLong(metadata, "duration_seconds");
        Long fileSizeBytes = extractLong(metadata, "file_size_bytes");
        String videoChecksum = extractString(metadata, "video_checksum");
        String firmwareVersion = extractString(metadata, "firmware_version");

        // Step 6: Store hash log
        VideoHashLog hashLog = VideoHashLog.builder()
                .cameraId(cameraId != null ? cameraId : request.getEdgeId())
                .dvrId(dvrId)
                .segmentStart(segmentStart != null ? segmentStart : LocalDateTime.now())
                .segmentEnd(segmentEnd != null ? segmentEnd : LocalDateTime.now())
                .durationSeconds(durationSeconds)
                .fileSizeBytes(fileSizeBytes)
                .videoChecksum(videoChecksum != null ? videoChecksum : "")
                .firmwareVersion(firmwareVersion)
                .metadataVersion(extractString(metadata, "metadata_version"))
                .canonicalMetadataHash(computedHash)
                .producerId(request.getEdgeId())
                .build();

        hashLog = videoHashLogRepository.save(hashLog);
        logger.info("Saved hash log to database. ID: {}", hashLog.getId());

        // Step 7: Broadcast metadata_submitted event (before blockchain)
        Map<String, Object> submittedEvent = new HashMap<>();
        submittedEvent.put("camera_id", cameraId != null ? cameraId : request.getEdgeId());
        submittedEvent.put("hash", computedHash);
        submittedEvent.put("segment_start", segmentStart != null ? segmentStart.toString() : null);
        submittedEvent.put("segment_end", segmentEnd != null ? segmentEnd.toString() : null);
        webSocketEventService.broadcastMetadataSubmitted(submittedEvent);
        logger.debug("Broadcasted metadata_submitted event");

        // Step 8: Submit to blockchain
        String txId = null;
        if (blockchainSubmitService.isBlockchainAvailable() && hashMatch && signatureValid) {
            try {
                txId = blockchainSubmitService.submitHash(
                        cameraId != null ? cameraId : request.getEdgeId(),
                        segmentStart != null ? segmentStart : LocalDateTime.now(),
                        segmentEnd != null ? segmentEnd : LocalDateTime.now(),
                        computedHash,
                        request.getEdgeId()
                );
                hashLog.setBlockchainTxId(txId);
                hashLog.setBlockchainSubmittedAt(LocalDateTime.now());
                hashLog = videoHashLogRepository.save(hashLog);
                logger.info("Submitted to blockchain. TX ID: {}", txId);
                
                // Broadcast metadata_anchored event (for frontend /topic/stream)
                Map<String, Object> anchoredEvent = new HashMap<>();
                anchoredEvent.put("camera_id", cameraId != null ? cameraId : request.getEdgeId());
                anchoredEvent.put("hash", computedHash);
                anchoredEvent.put("tx_id", txId);
                anchoredEvent.put("segment_start", segmentStart != null ? segmentStart.toString() : null);
                anchoredEvent.put("segment_end", segmentEnd != null ? segmentEnd.toString() : null);
                webSocketEventService.broadcastMetadataAnchored(anchoredEvent);
                logger.debug("Broadcasted metadata_anchored event to /topic/stream");
                
                // Also broadcast blockchain-specific events (for blockchain dashboard)
                blockchainWebSocketController.broadcastTxSubmitted(
                    txId,
                    cameraId != null ? cameraId : request.getEdgeId(),
                    computedHash,
                    request.getEdgeId()
                );
                
                // Simulate peer confirmations (in real implementation, wait for actual peer confirmations)
                List<String> confirmations = new ArrayList<>();
                confirmations.add("PeerA");
                confirmations.add("PeerB");
                confirmations.add("PeerC");
                blockchainWebSocketController.broadcastTxConfirmed(txId, confirmations);
                
            } catch (Exception e) {
                logger.error("Failed to submit to blockchain", e);
            }
        } else {
            // Even if blockchain submission fails, broadcast metadata_anchored with null tx_id
            // This allows frontend to show the metadata was received
            Map<String, Object> anchoredEvent = new HashMap<>();
            anchoredEvent.put("camera_id", cameraId != null ? cameraId : request.getEdgeId());
            anchoredEvent.put("hash", computedHash);
            anchoredEvent.put("tx_id", null); // No blockchain tx yet
            anchoredEvent.put("segment_start", segmentStart != null ? segmentStart.toString() : null);
            anchoredEvent.put("segment_end", segmentEnd != null ? segmentEnd.toString() : null);
            webSocketEventService.broadcastMetadataAnchored(anchoredEvent);
            logger.debug("Broadcasted metadata_anchored event (no blockchain tx)");
        }

        // Step 8: Build response
        return EdgeAgentSubmitResponseDto.builder()
                .success(hashMatch && signatureValid)
                .txId(txId)
                .computedHash(computedHash)
                .submittedHash(request.getMetadataHash())
                .hashMatch(hashMatch)
                .signatureValid(signatureValid)
                .message(hashMatch && signatureValid 
                        ? "Submission processed successfully" 
                        : "Submission processed but hash or signature verification failed")
                .build();
    }

    /**
     * Verify signature using public key.
     * In production, this would load the public key from a key store.
     * For now, we'll implement a basic structure.
     */
    private boolean verifySignature(String data, String signatureBase64, String publicKeyId) {
        try {
            // Decode signature
            byte[] signatureBytes = Base64.getDecoder().decode(signatureBase64);

            // In production, you would:
            // 1. Load public key from key store using publicKeyId
            // 2. Initialize Signature object with the public key
            // 3. Verify the signature

            // For now, we'll do a basic check
            // In a real implementation, you would use:
            /*
            PublicKey publicKey = loadPublicKey(publicKeyId);
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(publicKey);
            signature.update(data.getBytes(StandardCharsets.UTF_8));
            return signature.verify(signatureBytes);
            */

            // Placeholder: accept all signatures if signature is not empty
            // In production, implement proper signature verification
            logger.debug("Signature verification placeholder - accepting signature for publicKeyId={}", publicKeyId);
            return signatureBytes.length > 0;

        } catch (Exception e) {
            logger.error("Error verifying signature", e);
            return false;
        }
    }

    private String extractString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private LocalDateTime extractDateTime(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof String) {
            try {
                return LocalDateTime.parse((String) value);
            } catch (Exception e) {
                logger.warn("Could not parse datetime: {}", value);
                return null;
            }
        }
        return null;
    }

    private Long extractLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (Exception e) {
                logger.warn("Could not parse long: {}", value);
                return null;
            }
        }
        return null;
    }
}

