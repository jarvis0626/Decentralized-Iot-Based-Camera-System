package com.dics.dics_backend.Controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * WebSocket controller for blockchain-related real-time events.
 * 
 * Endpoint: WS /ws/blockchain
 * 
 * Events broadcast:
 * - tx_submitted: Transaction submitted to blockchain
 * - tx_confirmed: Transaction confirmed by peers
 * - peer_mismatch: Peer chain mismatch detected
 * - new_block: New block added to chain
 */
@Controller
public class BlockchainWebSocketController {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainWebSocketController.class);
    private static final String TOPIC_BLOCKCHAIN = "/topic/blockchain";

    private final SimpMessagingTemplate messagingTemplate;

    public BlockchainWebSocketController(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Broadcast transaction submitted event.
     */
    public void broadcastTxSubmitted(String txId, String deviceId, String hash, String producer) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "tx_submitted");
        event.put("tx_id", txId);
        event.put("device_id", deviceId);
        event.put("hash", hash);
        event.put("submitted_at", OffsetDateTime.now().toString());
        event.put("producer", producer);
        event.put("blockchain_status", "pending");

        messagingTemplate.convertAndSend(TOPIC_BLOCKCHAIN, event);
        logger.debug("Broadcasted tx_submitted event: txId={}, deviceId={}", txId, deviceId);
    }

    /**
     * Broadcast transaction confirmed event.
     */
    public void broadcastTxConfirmed(String txId, java.util.List<String> confirmations) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "tx_confirmed");
        event.put("tx_id", txId);
        event.put("confirmations", confirmations);
        event.put("confirmed_at", OffsetDateTime.now().toString());

        messagingTemplate.convertAndSend(TOPIC_BLOCKCHAIN, event);
        logger.debug("Broadcasted tx_confirmed event: txId={}, confirmations={}", txId, confirmations);
    }

    /**
     * Broadcast peer mismatch event.
     */
    public void broadcastPeerMismatch(String peerId, String expectedHash, String actualHash) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "peer_mismatch");
        event.put("peer_id", peerId);
        event.put("expected_hash", expectedHash);
        event.put("actual_hash", actualHash);
        event.put("detected_at", OffsetDateTime.now().toString());

        messagingTemplate.convertAndSend(TOPIC_BLOCKCHAIN, event);
        logger.warn("Broadcasted peer_mismatch event: peerId={}", peerId);
    }

    /**
     * Broadcast new block event.
     */
    public void broadcastNewBlock(Long blockIndex, String blockHash, String txId, String prevHash) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "new_block");
        event.put("block_index", blockIndex);
        event.put("block_hash", blockHash);
        event.put("tx_id", txId);
        event.put("prev_hash", prevHash);
        event.put("timestamp", OffsetDateTime.now().toString());

        messagingTemplate.convertAndSend(TOPIC_BLOCKCHAIN, event);
        logger.debug("Broadcasted new_block event: blockIndex={}, txId={}", blockIndex, txId);
    }
}

