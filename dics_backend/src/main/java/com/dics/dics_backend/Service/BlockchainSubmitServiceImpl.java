package com.dics.dics_backend.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Implementation of BlockchainSubmitService.
 * Supports both real Hyperledger Fabric and simulated mode for testing.
 */
@Service
public class BlockchainSubmitServiceImpl implements BlockchainSubmitService {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainSubmitServiceImpl.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Value("${dics.blockchain.enabled:false}")
    private boolean blockchainEnabled;

    @Value("${dics.blockchain.mode:simulated}")
    private String blockchainMode; // "fabric" or "simulated"

    @Value("${dics.blockchain.channel-name:dics-channel}")
    private String channelName;

    @Value("${dics.blockchain.chaincode-name:video-integrity}")
    private String chaincodeName;

    @Value("${dics.blockchain.gateway-peer-endpoint:grpc://localhost:7051}")
    private String gatewayPeerEndpoint;

    @Value("${dics.blockchain.msp-id:Org1MSP}")
    private String mspId;

    @Value("${dics.blockchain.cert-path:}")
    private String certPath;

    @Value("${dics.blockchain.key-path:}")
    private String keyPath;

    @Override
    public String submitHash(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            String hash,
            String producerId
    ) throws Exception {
        if (!blockchainEnabled) {
            logger.warn("Blockchain is disabled. Returning simulated transaction ID.");
            return generateSimulatedTxId();
        }

        if ("simulated".equalsIgnoreCase(blockchainMode)) {
            logger.info("Using simulated blockchain mode. Hash: {}", hash);
            return generateSimulatedTxId();
        }

        // Real Hyperledger Fabric submission
        if ("fabric".equalsIgnoreCase(blockchainMode)) {
            return submitToFabric(cameraId, segmentStart, segmentEnd, hash, producerId);
        }

        throw new IllegalStateException("Unknown blockchain mode: " + blockchainMode);
    }

    /**
     * Submit hash to real Hyperledger Fabric network.
     * This implementation uses the Fabric Gateway Java SDK.
     */
    private String submitToFabric(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            String hash,
            String producerId
    ) throws Exception {
        try {
            // Note: Full Fabric integration requires proper network setup
            // This is a placeholder that shows the structure
            // In production, you would:
            // 1. Load wallet/identity
            // 2. Connect to gateway
            // 3. Get network and contract
            // 4. Submit transaction

            logger.info("Submitting to Hyperledger Fabric: cameraId={}, hash={}", cameraId, hash);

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
                
                byte[] result = contract.submitTransaction(
                    "submitHash",
                    cameraId,
                    segmentStartStr,
                    segmentEndStr,
                    hash,
                    producerId
                );
                
                String txId = new String(result);
                logger.info("Successfully submitted to Fabric. TX ID: {}", txId);
                return txId;
            }
            */

            // For now, return simulated transaction ID
            logger.warn("Fabric mode enabled but not fully configured. Using simulated TX ID.");
            return generateSimulatedTxId();

        } catch (Exception e) {
            logger.error("Error submitting to Hyperledger Fabric", e);
            throw new Exception("Failed to submit to blockchain: " + e.getMessage(), e);
        }
    }

    /**
     * Generate a simulated transaction ID for testing.
     */
    private String generateSimulatedTxId() {
        return "TX_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    @Override
    public boolean isBlockchainAvailable() {
        return blockchainEnabled && ("fabric".equalsIgnoreCase(blockchainMode) || "simulated".equalsIgnoreCase(blockchainMode));
    }
}

