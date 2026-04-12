package com.dics.dics_backend.blockchain.fabric;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.Base64;

/**
 * Service for interacting with Hyperledger Fabric network.
 * 
 * This service is CONDITIONAL - it only loads if:
 * 1. fabric-gateway dependency is available in classpath
 * 2. dics.fabric.enabled=true in application.yml
 * 
 * If Fabric is not available, blockchain operations will use database fallback.
 * 
 * Uses Fabric Gateway Java SDK (modern, recommended approach):
 * - Submit transactions (store Merkle roots)
 * - Query world state (retrieve Merkle roots)
 * - Verify Merkle proofs
 */
@Service
@ConditionalOnProperty(name = "dics.fabric.enabled", havingValue = "true", matchIfMissing = false)
public class HyperledgerFabricService {

    private static final Logger logger = LoggerFactory.getLogger(HyperledgerFabricService.class);

    @Value("${dics.fabric.enabled:false}")
    private boolean fabricEnabled;

    @Value("${dics.fabric.wallet-path:./fabric-network/wallet}")
    private String walletPath;

    @Value("${dics.fabric.connection-profile:./fabric-network/connection-profile.json}")
    private String connectionProfilePath;

    @Value("${dics.fabric.user-id:appUser}")
    private String userId;

    @Value("${dics.fabric.channel-name:dics-video-integrity}")
    private String channelName;

    @Value("${dics.fabric.chaincode-name:merkle-integrity}")
    private String chaincodeName;

    // Using Object type to avoid compilation errors when Fabric SDK is not available
    private Object gateway;
    private Object network;
    private Object contract;

    @PostConstruct
    public void initialize() {
        if (!fabricEnabled) {
            logger.warn("Hyperledger Fabric is disabled. Set dics.fabric.enabled=true to enable.");
            return;
        }

        try {
            // Use reflection to avoid compile-time dependency on Fabric SDK
            Class<?> walletsClass = Class.forName("org.hyperledger.fabric.gateway.Wallets");
            Class<?> gatewayClass = Class.forName("org.hyperledger.fabric.gateway.Gateway");
            
            // Load wallet using reflection
            java.nio.file.Path wallet = java.nio.file.Paths.get(walletPath);
            Object walletInstance = walletsClass.getMethod("newFileSystemWallet", java.nio.file.Path.class)
                    .invoke(null, wallet);

            // Check if user exists
            Boolean exists = (Boolean) walletInstance.getClass()
                    .getMethod("exists", String.class)
                    .invoke(walletInstance, userId);
            
            if (!exists) {
                logger.error("User '{}' does not exist in wallet at: {}", userId, walletPath);
                logger.error("Please enroll the user first.");
                return;
            }

            // Load connection profile
            java.nio.file.Path networkConfigPath = java.nio.file.Paths.get(connectionProfilePath);
            if (!networkConfigPath.toFile().exists()) {
                logger.error("Connection profile not found at: {}", connectionProfilePath);
                return;
            }

            // Create gateway using reflection
            Object builder = gatewayClass.getMethod("createBuilder").invoke(null);
            builder.getClass().getMethod("identity", Object.class, String.class)
                    .invoke(builder, walletInstance, userId);
            builder.getClass().getMethod("networkConfig", java.nio.file.Path.class)
                    .invoke(builder, networkConfigPath);
            builder.getClass().getMethod("discovery", boolean.class).invoke(builder, true);
            
            // Get TimeUnit class for reflection
            Class<?> timeUnitClass = Class.forName("java.util.concurrent.TimeUnit");
            Object seconds = timeUnitClass.getField("SECONDS").get(null);
            builder.getClass().getMethod("commitTimeout", long.class, timeUnitClass)
                    .invoke(builder, 60L, seconds);

            // Connect
            gateway = builder.getClass().getMethod("connect").invoke(builder);
            network = gateway.getClass().getMethod("getNetwork", String.class)
                    .invoke(gateway, channelName);
            contract = network.getClass().getMethod("getContract", String.class)
                    .invoke(network, chaincodeName);

            logger.info("Successfully connected to Hyperledger Fabric network");
            logger.info("Channel: {}, Chaincode: {}", channelName, chaincodeName);

        } catch (ClassNotFoundException e) {
            logger.warn("Hyperledger Fabric SDK not found in classpath. Fabric features disabled.");
            logger.warn("To enable Fabric: Add fabric-gateway dependency to pom.xml and set dics.fabric.enabled=true");
        } catch (Exception e) {
            logger.error("Failed to initialize Hyperledger Fabric connection", e);
            logger.error("Fabric operations will be unavailable");
        }
    }

    @PreDestroy
    public void shutdown() {
        if (gateway != null) {
            try {
                gateway.getClass().getMethod("close").invoke(gateway);
                logger.info("Hyperledger Fabric gateway closed");
            } catch (Exception e) {
                logger.error("Error closing Fabric gateway", e);
            }
        }
    }

    public boolean isAvailable() {
        return gateway != null && network != null && contract != null;
    }

    public String storeMerkleRoot(String batchId, String merkleRoot, String metadataHash) {
        if (!isAvailable()) {
            logger.warn("Fabric not available - cannot store Merkle root");
            return null;
        }

        try {
            String functionName = "StoreMerkleRoot";
            String[] args = {batchId, merkleRoot, metadataHash};
            
            Object result = contract.getClass()
                    .getMethod("submitTransaction", String.class, String[].class)
                    .invoke(contract, functionName, args);
            
            String txId = new String((byte[]) result);
            logger.info("Stored Merkle root in Fabric. TX ID: {}", txId);
            return txId;
        } catch (Exception e) {
            logger.error("Failed to store Merkle root in Fabric", e);
            return null;
        }
    }

    public String getMerkleRoot(String batchId) {
        if (!isAvailable()) {
            logger.warn("Fabric not available - cannot get Merkle root");
            return null;
        }

        try {
            String functionName = "GetMerkleRoot";
            String[] args = {batchId};
            
            Object result = contract.getClass()
                    .getMethod("evaluateTransaction", String.class, String[].class)
                    .invoke(contract, functionName, args);
            
            return new String((byte[]) result);
        } catch (Exception e) {
            logger.error("Failed to get Merkle root from Fabric", e);
            return null;
        }
    }

    public boolean verifyMerkleProof(String batchId, String leafHash, String[] proof, int index) {
        if (!isAvailable()) {
            logger.warn("Fabric not available - cannot verify Merkle proof");
            return false;
        }

        try {
            String functionName = "VerifyMerkleProof";
            String proofJson = String.join(",", proof);
            String[] args = {batchId, leafHash, proofJson, String.valueOf(index)};
            
            Object result = contract.getClass()
                    .getMethod("evaluateTransaction", String.class, String[].class)
                    .invoke(contract, functionName, args);
            
            String resultStr = new String((byte[]) result);
            return Boolean.parseBoolean(resultStr);
        } catch (Exception e) {
            logger.error("Failed to verify Merkle proof in Fabric", e);
            return false;
        }
    }

    public String storeMetadata(String metadataId, String encryptedMetadata, String metadataHash) {
        if (!isAvailable()) {
            logger.warn("Fabric not available - cannot store metadata");
            return null;
        }

        try {
            String functionName = "StoreMetadata";
            String[] args = {metadataId, encryptedMetadata, metadataHash};
            
            Object result = contract.getClass()
                    .getMethod("submitTransaction", String.class, String[].class)
                    .invoke(contract, functionName, args);
            
            String txId = new String((byte[]) result);
            logger.info("Stored metadata in Fabric. TX ID: {}", txId);
            return txId;
        } catch (Exception e) {
            logger.error("Failed to store metadata in Fabric", e);
            return null;
        }
    }

    public String getMetadata(String metadataId) {
        if (!isAvailable()) {
            logger.warn("Fabric not available - cannot get metadata");
            return null;
        }

        try {
            String functionName = "GetMetadata";
            String[] args = {metadataId};
            
            Object result = contract.getClass()
                    .getMethod("evaluateTransaction", String.class, String[].class)
                    .invoke(contract, functionName, args);
            
            return new String((byte[]) result);
        } catch (Exception e) {
            logger.error("Failed to get metadata from Fabric", e);
            return null;
        }
    }

    public String getMetadataHash(String metadataId) {
        if (!isAvailable()) {
            logger.warn("Fabric not available - cannot get metadata hash");
            return null;
        }

        try {
            String functionName = "GetMetadataHash";
            String[] args = {metadataId};
            
            Object result = contract.getClass()
                    .getMethod("evaluateTransaction", String.class, String[].class)
                    .invoke(contract, functionName, args);
            
            return new String((byte[]) result);
        } catch (Exception e) {
            logger.error("Failed to get metadata hash from Fabric", e);
            return null;
        }
    }
}

