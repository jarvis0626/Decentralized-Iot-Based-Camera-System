package com.dics.dics_backend.Service;

import java.time.LocalDateTime;

/**
 * Service for querying video hash from Hyperledger Fabric blockchain.
 */
public interface BlockchainQueryService {
    
    /**
     * Get the latest hash for a camera and segment from blockchain.
     * 
     * @param cameraId Camera identifier
     * @param segmentStart Segment start timestamp
     * @param segmentEnd Segment end timestamp
     * @return Hash value stored on blockchain, or null if not found
     * @throws Exception if query fails
     */
    String getLatestHash(
            String cameraId,
            LocalDateTime segmentStart,
            LocalDateTime segmentEnd
    ) throws Exception;
    
    /**
     * Get block number for a transaction.
     * 
     * @param txId Transaction ID
     * @return Block number, or null if not found
     * @throws Exception if query fails
     */
    Long getBlockNumber(String txId) throws Exception;
}

