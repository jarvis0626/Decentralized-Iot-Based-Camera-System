package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Implementation of BlockchainQueryService.
 * Supports both real Hyperledger Fabric queries and database fallback.
 */
@Service
public class BlockchainQueryServiceImpl implements BlockchainQueryService {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainQueryServiceImpl.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final VideoHashLogRepository videoHashLogRepository;

    @Value("${dics.blockchain.enabled:false}")
    private boolean blockchainEnabled;

    @Value("${dics.blockchain.mode:simulated}")
    private String blockchainMode; // "fabric" or "simulated"

    @Value("${dics.blockchain.channel-name:dics-channel}")
    private String channelName;

    @Value("${dics.blockchain.chaincode-name:video-integrity}")
    private String chaincodeName;

    public BlockchainQueryServiceImpl(VideoHashLogRepository videoHashLogRepository) {
        this.videoHashLogRepository = videoHashLogRepository;
    }

    @Override
    public String getLatestHash(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd
    ) throws Exception {
        if (!blockchainEnabled || "simulated".equalsIgnoreCase(blockchainMode)) {
            // Fallback to database
            logger.debug("Using database fallback for hash query");
            return getHashFromDatabase(cameraId, segmentStart, segmentEnd);
        }

        // Real Hyperledger Fabric query
        if ("fabric".equalsIgnoreCase(blockchainMode)) {
            return queryFromFabric(cameraId, segmentStart, segmentEnd);
        }

        // Default to database
        return getHashFromDatabase(cameraId, segmentStart, segmentEnd);
    }

    /**
     * Query hash from Hyperledger Fabric network.
     */
    private String queryFromFabric(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd
    ) throws Exception {
        try {
            logger.info("Querying from Hyperledger Fabric: cameraId={}", cameraId);

            // Placeholder for actual Fabric Gateway code
            // Uncomment and configure when Fabric network is available:
            /*
            Path walletPath = Paths.get("wallet");
            Wallet wallet = Wallets.newFileSystemWallet(walletPath);
            
            Path networkConfigPath = Paths.get("connection.json");
            Gateway.Builder builder = Gateway.createBuilder()
                    .identity(wallet, "appUser")
                    .networkConfig(networkConfigPath)
                    .discovery(true);
            
            try (Gateway gateway = builder.connect()) {
                Network network = gateway.getNetwork(channelName);
                Contract contract = network.getContract(chaincodeName);
                
                String segmentStartStr = segmentStart.format(DATE_FORMATTER);
                String segmentEndStr = segmentEnd.format(DATE_FORMATTER);
                
                byte[] result = contract.evaluateTransaction(
                    "getLatestHash",
                    cameraId,
                    segmentStartStr,
                    segmentEndStr
                );
                
                String hash = new String(result);
                logger.info("Successfully queried from Fabric. Hash: {}", hash);
                return hash;
            }
            */

            // For now, fallback to database
            logger.warn("Fabric mode enabled but not fully configured. Using database fallback.");
            return getHashFromDatabase(cameraId, segmentStart, segmentEnd);

        } catch (Exception e) {
            logger.error("Error querying from Hyperledger Fabric", e);
            // Fallback to database on error
            return getHashFromDatabase(cameraId, segmentStart, segmentEnd);
        }
    }

    /**
     * Get hash from database (fallback when blockchain is not available).
     */
    private String getHashFromDatabase(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd
    ) {
        return videoHashLogRepository
                .findLatestByCameraAndSegment(cameraId, segmentStart, segmentEnd)
                .map(VideoHashLog::getCanonicalMetadataHash)
                .orElse(null);
    }

    @Override
    public Long getBlockNumber(String txId) throws Exception {
        if (!blockchainEnabled || "simulated".equalsIgnoreCase(blockchainMode)) {
            // Fallback to database
            return videoHashLogRepository
                    .findAll()
                    .stream()
                    .filter(log -> txId.equals(log.getBlockchainTxId()))
                    .map(VideoHashLog::getBlockchainBlockNumber)
                    .findFirst()
                    .orElse(null);
        }

        // Real Fabric query would go here
        // For now, use database fallback
        return getBlockNumberFromDatabase(txId);
    }

    private Long getBlockNumberFromDatabase(String txId) {
        return videoHashLogRepository
                .findAll()
                .stream()
                .filter(log -> txId.equals(log.getBlockchainTxId()))
                .map(VideoHashLog::getBlockchainBlockNumber)
                .findFirst()
                .orElse(null);
    }
}

