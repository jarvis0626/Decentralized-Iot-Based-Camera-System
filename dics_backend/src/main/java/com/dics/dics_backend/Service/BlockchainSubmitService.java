package com.dics.dics_backend.Service;

import java.time.LocalDateTime;

/**
 * Service for submitting video hash metadata to Hyperledger Fabric blockchain.
 */
public interface BlockchainSubmitService {
    
    /**
     * Submit a video hash to the blockchain.
     * 
     * @param cameraId Camera identifier
     * @param segmentStart Segment start timestamp
     * @param segmentEnd Segment end timestamp
     * @param hash Canonical metadata hash (SHA-256)
     * @param producerId Producer identifier (e.g., "DICS_Backend")
     * @return Transaction ID from blockchain
     * @throws Exception if submission fails
     */
    String submitHash(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd,
            String hash,
            String producerId
    ) throws Exception;
    
    /**
     * Check if blockchain is available and configured.
     * 
     * @return true if blockchain is available
     */
    boolean isBlockchainAvailable();
}

