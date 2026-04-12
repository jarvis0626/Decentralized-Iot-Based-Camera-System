package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduled job that runs every 1 minute to process pending metadata submissions.
 * Scans for new metadata entries, computes hashes, and submits to blockchain.
 */
@Component
public class HashScheduler {

    private static final Logger logger = LoggerFactory.getLogger(HashScheduler.class);

    private final VideoHashLogRepository videoHashLogRepository;
    private final BlockchainSubmitService blockchainSubmitService;
    private final WebSocketEventService webSocketEventService;

    @Value("${dics.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Value("${dics.scheduler.cron:0 */1 * * * *}")
    private String scheduleCron;

    @Value("${dics.demo-mode:true}")
    private boolean demoMode;

    public HashScheduler(
            VideoHashLogRepository videoHashLogRepository,
            BlockchainSubmitService blockchainSubmitService,
            WebSocketEventService webSocketEventService
    ) {
        this.videoHashLogRepository = videoHashLogRepository;
        this.blockchainSubmitService = blockchainSubmitService;
        this.webSocketEventService = webSocketEventService;
    }

    /**
     * Run every 1 minute (configurable via cron expression).
     * Processes pending metadata entries that haven't been submitted to blockchain yet.
     * Cron format: second minute hour day month weekday (6 fields required in Spring Boot 3.x)
     */
    @Scheduled(cron = "${dics.scheduler.cron:0 */1 * * * *}")
    public void processPendingSubmissions() {
        if (!schedulerEnabled) {
            logger.debug("Hash scheduler is disabled");
            return;
        }

        try {
            logger.debug("Running hash scheduler job");

            // Find all pending submissions (no blockchain_tx_id)
            List<VideoHashLog> pendingLogs = videoHashLogRepository.findPendingBlockchainSubmission();

            if (pendingLogs.isEmpty()) {
                logger.debug("No pending submissions to process");
                return;
            }

            logger.info("Processing {} pending metadata submissions", pendingLogs.size());

            int successCount = 0;
            int failureCount = 0;

            for (VideoHashLog log : pendingLogs) {
                try {
                    // Skip if already has tx_id (idempotency check)
                    if (log.getBlockchainTxId() != null && !log.getBlockchainTxId().isEmpty()) {
                        continue;
                    }

                    // Submit to blockchain (or DB fallback)
                    String txId;
                    if (blockchainSubmitService.isBlockchainAvailable() && !demoMode) {
                        txId = blockchainSubmitService.submitHash(
                                log.getCameraId(),
                                log.getSegmentStart(),
                                log.getSegmentEnd(),
                                log.getCanonicalMetadataHash(),
                                log.getProducerId() != null ? log.getProducerId() : "DICS_Backend"
                        );
                        log.setBlockchainTxId(txId);
                        log.setBlockchainSubmittedAt(LocalDateTime.now());
                        videoHashLogRepository.save(log);
                        logger.info("Successfully submitted to blockchain: cameraId={}, txId={}", 
                                log.getCameraId(), txId);
                    } else {
                        // DB fallback mode
                        txId = "dbrow:" + log.getId();
                        log.setBlockchainTxId(txId);
                        videoHashLogRepository.save(log);
                        logger.debug("Using DB fallback: cameraId={}, txId={}", log.getCameraId(), txId);
                    }

                    // Broadcast event
                    java.util.Map<String, Object> eventData = new java.util.HashMap<>();
                    eventData.put("camera_id", log.getCameraId());
                    eventData.put("hash", log.getCanonicalMetadataHash());
                    eventData.put("tx_id", txId);
                    eventData.put("segment_start", log.getSegmentStart().toString());
                    eventData.put("segment_end", log.getSegmentEnd().toString());
                    webSocketEventService.broadcastMetadataAnchored(eventData);

                    successCount++;

                } catch (Exception e) {
                    logger.error("Failed to process submission for cameraId={}", log.getCameraId(), e);
                    failureCount++;
                }
            }

            logger.info("Hash scheduler completed: {} succeeded, {} failed", successCount, failureCount);

        } catch (Exception e) {
            logger.error("Error in hash scheduler job", e);
        }
    }

    /**
     * Manual trigger endpoint (can be called via admin API).
     */
    public void runNow() {
        logger.info("Manually triggering hash scheduler");
        processPendingSubmissions();
    }
}

