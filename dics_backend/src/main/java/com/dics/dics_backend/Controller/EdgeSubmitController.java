package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Dto.EdgeAgentSubmitRequestDto;
import com.dics.dics_backend.Dto.EdgeAgentSubmitResponseDto;
import com.dics.dics_backend.Service.EdgeAgentService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Controller for Edge Agent submissions.
 * Endpoint: POST /api/edge/submit
 * 
 * Accepts metadata submissions from edge agents with signature verification.
 */
@RestController
@RequestMapping("/api/edge")
public class EdgeSubmitController {

    private static final Logger logger = LoggerFactory.getLogger(EdgeSubmitController.class);

    private final EdgeAgentService edgeAgentService;

    public EdgeSubmitController(EdgeAgentService edgeAgentService) {
        this.edgeAgentService = edgeAgentService;
    }

    /**
     * POST /api/edge/submit
     * 
     * Accepts edge agent submission with metadata, hash, and signature.
     * 
     * Request body:
     * {
     *   "edge_id": "EDGE-001",
     *   "public_key_id": "edge-001-pub",
     *   "metadata": { ... },
     *   "metadata_hash": "<sha256-hex>",
     *   "signature": "<base64-ecdsa-signature>",
     *   "file_checksums": { "full_sha256": "...", "merkle_root": "..." },
     *   "timestamp": "ISO8601"
     * }
     * 
     * Response:
     * {
     *   "success": true,
     *   "received_at": "ISO8601",
     *   "computed_hash": "<sha256-hex>",
     *   "tx_id": null,
     *   "queued_for_blockchain": true
     * }
     */
    @PostMapping("/submit")
    public ResponseEntity<Map<String, Object>> submit(@Valid @RequestBody EdgeAgentSubmitRequestDto request) {
        try {
            logger.info("Received edge agent submission: edgeId={}, publicKeyId={}", 
                    request.getEdgeId(), request.getPublicKeyId());

            // Process submission through EdgeAgentService
            EdgeAgentSubmitResponseDto response = edgeAgentService.processSubmission(request);

            // Build response in the exact format specified
            Map<String, Object> responseMap = new HashMap<>();
            responseMap.put("success", response.isSuccess());
            responseMap.put("received_at", OffsetDateTime.now().toString());
            responseMap.put("computed_hash", response.getComputedHash());
            responseMap.put("tx_id", response.getTxId());
            responseMap.put("queued_for_blockchain", response.getTxId() != null || response.isSuccess());

            logger.info("Edge agent submission processed: success={}, txId={}", 
                    response.isSuccess(), response.getTxId());

            return ResponseEntity.ok(responseMap);

        } catch (Exception e) {
            logger.error("Error processing edge agent submission", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("received_at", OffsetDateTime.now().toString());
            errorResponse.put("computed_hash", null);
            errorResponse.put("tx_id", null);
            errorResponse.put("queued_for_blockchain", false);
            errorResponse.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
}

