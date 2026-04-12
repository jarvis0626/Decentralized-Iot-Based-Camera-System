package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Implementation of VideoIntegrityService.
 * Orchestrates the complete video integrity workflow.
 */
@Service
public class VideoIntegrityServiceImpl implements VideoIntegrityService {

    private static final Logger logger = LoggerFactory.getLogger(VideoIntegrityServiceImpl.class);

    private final VideoMetadataService videoMetadataService;
    private final CanonicalHashService canonicalHashService;
    private final BlockchainSubmitService blockchainSubmitService;
    private final BlockchainQueryService blockchainQueryService;
    private final VideoHashLogRepository videoHashLogRepository;

    @Value("${dics.blockchain.producer-id:DICS_Backend}")
    private String producerId;

    public VideoIntegrityServiceImpl(
            VideoMetadataService videoMetadataService,
            CanonicalHashService canonicalHashService,
            BlockchainSubmitService blockchainSubmitService,
            BlockchainQueryService blockchainQueryService,
            VideoHashLogRepository videoHashLogRepository
    ) {
        this.videoMetadataService = videoMetadataService;
        this.canonicalHashService = canonicalHashService;
        this.blockchainSubmitService = blockchainSubmitService;
        this.blockchainQueryService = blockchainQueryService;
        this.videoHashLogRepository = videoHashLogRepository;
    }

    @Override
    @Transactional
    public VideoHashLog processVideoSegment(
            String cameraId,
            String dvrId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            Long durationSeconds,
            Long fileSizeBytes,
            String videoChecksum,
            String firmwareVersion
    ) throws Exception {
        logger.info("Processing video segment: cameraId={}, segmentStart={}, segmentEnd={}", 
                cameraId, segmentStart, segmentEnd);

        // Step 1: Generate canonical metadata
        VideoMetadataDto metadata = videoMetadataService.generateMetadata(
                cameraId, dvrId, segmentStart, segmentEnd,
                durationSeconds, fileSizeBytes, videoChecksum, firmwareVersion
        );

        // Step 2: Compute canonical hash
        String canonicalHash = canonicalHashService.computeCanonicalHash(metadata);

        // Step 3: Create VideoHashLog entity
        VideoHashLog hashLog = VideoHashLog.builder()
                .cameraId(cameraId)
                .dvrId(dvrId)
                .segmentStart(segmentStart)
                .segmentEnd(segmentEnd)
                .durationSeconds(durationSeconds)
                .fileSizeBytes(fileSizeBytes)
                .videoChecksum(videoChecksum)
                .firmwareVersion(firmwareVersion)
                .metadataVersion(metadata.getMetadataVersion())
                .canonicalMetadataHash(canonicalHash)
                .producerId(producerId)
                .build();

        // Step 4: Save to database
        hashLog = videoHashLogRepository.save(hashLog);
        logger.info("Saved hash log to database. ID: {}", hashLog.getId());

        // Step 5: Submit to blockchain (if enabled)
        if (blockchainSubmitService.isBlockchainAvailable()) {
            try {
                String txId = blockchainSubmitService.submitHash(
                        cameraId, segmentStart, segmentEnd, canonicalHash, producerId
                );
                hashLog.setBlockchainTxId(txId);
                hashLog.setBlockchainSubmittedAt(LocalDateTime.now());
                
                // Try to get block number (may not be available immediately)
                try {
                    Long blockNumber = blockchainQueryService.getBlockNumber(txId);
                    if (blockNumber != null) {
                        hashLog.setBlockchainBlockNumber(blockNumber);
                    }
                } catch (Exception e) {
                    logger.warn("Could not retrieve block number for TX: {}", txId, e);
                }
                
                hashLog = videoHashLogRepository.save(hashLog);
                logger.info("Submitted to blockchain. TX ID: {}", txId);
            } catch (Exception e) {
                logger.error("Failed to submit to blockchain, but continuing with database storage", e);
                // Continue even if blockchain submission fails
            }
        } else {
            logger.info("Blockchain not available, skipping blockchain submission");
        }

        return hashLog;
    }

    @Override
    public boolean verifyIntegrity(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            VideoMetadataDto metadata
    ) throws Exception {
        logger.info("Verifying integrity: cameraId={}, segmentStart={}, segmentEnd={}", 
                cameraId, segmentStart, segmentEnd);

        // Step 1: Recompute hash from provided metadata
        String computedHash = canonicalHashService.computeCanonicalHash(metadata);

        // Step 2: Get stored hash from blockchain (or database fallback)
        String storedHash = blockchainQueryService.getLatestHash(cameraId, segmentStart, segmentEnd);

        if (storedHash == null) {
            logger.warn("No stored hash found for cameraId={}, segmentStart={}, segmentEnd={}", 
                    cameraId, segmentStart, segmentEnd);
            return false;
        }

        // Step 3: Compare hashes
        boolean isValid = computedHash.equals(storedHash);
        
        if (isValid) {
            logger.info("Integrity verification PASSED for cameraId={}", cameraId);
        } else {
            logger.warn("Integrity verification FAILED for cameraId={}. Stored: {}, Computed: {}", 
                    cameraId, storedHash, computedHash);
        }

        return isValid;
    }
}

