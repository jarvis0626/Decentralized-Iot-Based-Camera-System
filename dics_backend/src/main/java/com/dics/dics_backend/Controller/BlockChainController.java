package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Dto.*;
import com.dics.dics_backend.Model.BlockchainBlock;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.BlockchainBlockRepository;
import com.dics.dics_backend.Service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/blockchain")
public class BlockChainController {

    private static final Logger logger = LoggerFactory.getLogger(BlockChainController.class);

    private final HashService hashService;
    private final VideoIntegrityService videoIntegrityService;
    private final CanonicalHashService canonicalHashService;
    private final VideoMetadataService videoMetadataService;
    private final EdgeAgentService edgeAgentService;
    private final BlockchainBlockRepository blockchainBlockRepository;
    private final BlockchainQueryService blockchainQueryService;
    private final ObjectMapper objectMapper;

    @Value("${dics.video-integrity.simulate-video-checksum:true}")
    private boolean simulateVideoChecksum;

    public BlockChainController(
            HashService hashService,
            VideoIntegrityService videoIntegrityService,
            CanonicalHashService canonicalHashService,
            VideoMetadataService videoMetadataService,
            EdgeAgentService edgeAgentService,
            BlockchainBlockRepository blockchainBlockRepository,
            BlockchainQueryService blockchainQueryService,
            ObjectMapper objectMapper
    ) {
        this.hashService = hashService;
        this.videoIntegrityService = videoIntegrityService;
        this.canonicalHashService = canonicalHashService;
        this.videoMetadataService = videoMetadataService;
        this.edgeAgentService = edgeAgentService;
        this.blockchainBlockRepository = blockchainBlockRepository;
        this.blockchainQueryService = blockchainQueryService;
        this.objectMapper = objectMapper;
    }

    // ✅ 1️⃣ Test endpoint — verify hashing works
    @GetMapping("/test")
    public String test() {
        return "SHA256 of DICS = " + hashService.sha256Hex("DICS");
    }

    /**
     * ✅ 2️⃣ Automatic hash calculator and blockchain submission endpoint.
     * Automatically computes canonical metadata, hash, and submits to blockchain.
     * 
     * POST /api/blockchain/submit
     */
    @PostMapping("/submit")
    public ResponseEntity<BlockchainSubmitResponseDto> submit(
            @Valid @RequestBody BlockchainSubmitRequestDto request
    ) {
        try {
            logger.info("Processing automatic hash submission for cameraId={}, segmentStart={}, segmentEnd={}",
                    request.getCameraId(), request.getSegmentStart(), request.getSegmentEnd());

            // Step 1: Automatically compute all required fields from timestamps
            Long durationSeconds = Duration.between(request.getSegmentStart(), request.getSegmentEnd()).getSeconds();
            logger.debug("Computed durationSeconds: {} from timestamps", durationSeconds);

            // File size is estimated from duration (~1 MB per minute) if not provided
            Long fileSizeBytes = request.getFileSizeBytes();
            if (fileSizeBytes == null) {
                fileSizeBytes = (durationSeconds / 60L) * 1024L * 1024L;
                logger.debug("Estimated fileSizeBytes: {} from duration", fileSizeBytes);
            }

            // Video checksum is automatically generated from cameraId and timestamps
            String videoChecksum;
            if (simulateVideoChecksum) {
                String input = request.getCameraId() + "_" + request.getSegmentStart() + "_" + request.getSegmentEnd();
                videoChecksum = computeSHA256(input);
                logger.debug("Generated simulated videoChecksum automatically");
            } else {
                videoChecksum = "";
                logger.warn("Video checksum simulation is disabled. Using empty string.");
            }

            String dvrId = request.getDvrId() != null ? request.getDvrId() : "";
            String firmwareVersion = request.getFirmwareVersion() != null ? request.getFirmwareVersion() : "";

            // Step 2: Generate canonical metadata
            VideoMetadataDto metadata = videoMetadataService.generateMetadata(
                    request.getCameraId(),
                    dvrId,
                    request.getSegmentStart(),
                    request.getSegmentEnd(),
                    durationSeconds,
                    fileSizeBytes,
                    videoChecksum,
                    firmwareVersion
            );

            // Step 3: Compute canonical hash
            String canonicalHash = canonicalHashService.computeCanonicalHash(metadata);
            String canonicalJson = canonicalHashService.toCanonicalJson(metadata);
            logger.info("Computed canonical hash: {}", canonicalHash);

            // Step 4: Process video segment (automatically submits to blockchain)
            VideoHashLog hashLog = videoIntegrityService.processVideoSegment(
                    request.getCameraId(),
                    dvrId,
                    request.getSegmentStart(),
                    request.getSegmentEnd(),
                    durationSeconds,
                    fileSizeBytes,
                    videoChecksum,
                    firmwareVersion
            );

            // Step 5: Build response
            BlockchainSubmitResponseDto response = BlockchainSubmitResponseDto.builder()
                    .success(true)
                    .txId(hashLog.getBlockchainTxId() != null ? hashLog.getBlockchainTxId() : "N/A")
                    .hash(canonicalHash)
                    .canonicalJson(canonicalJson)
                    .message("Hash computed and submitted to blockchain successfully")
                    .build();

            logger.info("Successfully submitted hash to blockchain. TX ID: {}", response.getTxId());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error processing automatic hash submission", e);
            BlockchainSubmitResponseDto errorResponse = BlockchainSubmitResponseDto.builder()
                    .success(false)
                    .txId(null)
                    .hash(null)
                    .canonicalJson(null)
                    .message("Error: " + e.getMessage())
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * ✅ Edge Agent submission endpoint.
     * Accepts payloads from Edge agents with signature verification.
     * 
     * POST /api/blockchain/submit-edge
     */
    @PostMapping("/submit-edge")
    public ResponseEntity<EdgeAgentSubmitResponseDto> submitEdge(
            @Valid @RequestBody EdgeAgentSubmitRequestDto request
    ) {
        try {
            logger.info("Processing edge agent submission: edgeId={}", request.getEdgeId());
            EdgeAgentSubmitResponseDto response = edgeAgentService.processSubmission(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Error processing edge agent submission", e);
            EdgeAgentSubmitResponseDto errorResponse = EdgeAgentSubmitResponseDto.builder()
                    .success(false)
                    .txId(null)
                    .message("Error: " + e.getMessage())
                    .hashMatch(false)
                    .signatureValid(false)
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * ✅ Blockchain verification API.
     * Recomputes metadata hash from original video/metadata and compares with stored blockchain hash.
     * 
     * POST /api/blockchain/verify
     */
    @PostMapping("/verify")
    public ResponseEntity<BlockchainVerifyResponseDto> verify(
            @Valid @RequestBody VerifyRequestDto request
    ) {
        try {
            logger.info("Verification request: cameraId={}, segmentStart={}, segmentEnd={}",
                    request.getCameraId(), request.getSegmentStart(), request.getSegmentEnd());

            // Automatically compute duration from timestamps if not provided
            Long durationSeconds = request.getDurationSeconds();
            if (durationSeconds == null || durationSeconds == 0) {
                durationSeconds = Duration.between(request.getSegmentStart(), request.getSegmentEnd()).getSeconds();
            }

            // Automatically compute file size if not provided
            Long fileSizeBytes = request.getFileSizeBytes();
            if (fileSizeBytes == null || fileSizeBytes == 0) {
                fileSizeBytes = (durationSeconds / 60L) * 1024L * 1024L;
            }

            // Automatically generate video checksum if not provided
            String videoChecksum = request.getVideoChecksum();
            if (videoChecksum == null || videoChecksum.isEmpty()) {
                String input = request.getCameraId() + "_" + request.getSegmentStart() + "_" + request.getSegmentEnd();
                videoChecksum = computeSHA256(input);
            }

            // Generate metadata
            VideoMetadataDto metadata = VideoMetadataDto.builder()
                    .cameraId(request.getCameraId())
                    .dvrId(request.getDvrId() != null ? request.getDvrId() : "")
                    .segmentStart(request.getSegmentStart())
                    .segmentEnd(request.getSegmentEnd())
                    .durationSeconds(durationSeconds)
                    .fileSizeBytes(fileSizeBytes)
                    .videoChecksum(videoChecksum)
                    .firmwareVersion(request.getFirmwareVersion() != null ? request.getFirmwareVersion() : "")
                    .metadataVersion(request.getMetadataVersion() != null ? request.getMetadataVersion() : "1.0")
                    .build();

            // Recompute hash
            String computedHash = canonicalHashService.computeCanonicalHash(metadata);

            // Get stored hash from blockchain
            String storedHash = blockchainQueryService.getLatestHash(
                    request.getCameraId(),
                    request.getSegmentStart(),
                    request.getSegmentEnd()
            );

            // Get transaction ID
            String txId = null;
            if (storedHash != null) {
                Optional<BlockchainBlock> block = blockchainBlockRepository.findByBlockHash(
                        canonicalHashService.sha256Hex(storedHash)
                );
                if (block.isPresent()) {
                    txId = block.get().getTxId();
                }
            }

            // Compare hashes
            boolean match = computedHash.equals(storedHash);
            String evidence = match ? "MATCH" : "TAMPERED";

            BlockchainVerifyResponseDto response = BlockchainVerifyResponseDto.builder()
                    .match(match)
                    .computedHash(computedHash)
                    .storedHash(storedHash != null ? storedHash : "NOT_FOUND")
                    .txId(txId)
                    .evidence(evidence)
                    .build();

            logger.info("Verification result: match={}, evidence={}", match, evidence);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error during verification", e);
            BlockchainVerifyResponseDto errorResponse = BlockchainVerifyResponseDto.builder()
                    .match(false)
                    .computedHash(null)
                    .storedHash(null)
                    .txId(null)
                    .evidence("ERROR")
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * ✅ Blockchain chain visualization API.
     * Returns all blocks for a specific peer.
     * 
     * GET /api/blockchain/chain?peer=A
     */
    @GetMapping("/chain")
    public ResponseEntity<BlockchainChainResponseDto> getChain(
            @RequestParam(value = "peer", defaultValue = "A") String peer
    ) {
        try {
            logger.info("Fetching blockchain chain for peer: {}", peer);

            List<BlockchainBlock> blocks = blockchainBlockRepository.findByPeerIdOrderByBlockIndex(peer);

            List<BlockchainChainResponseDto.BlockDto> blockDtos = blocks.stream()
                    .map(block -> {
                        Map<String, Object> dataSummary = new HashMap<>();
                        try {
                            if (block.getDataSummary() != null) {
                                dataSummary = objectMapper.readValue(block.getDataSummary(), Map.class);
                            }
                        } catch (Exception e) {
                            logger.warn("Could not parse data summary for block {}", block.getId());
                        }

                        return BlockchainChainResponseDto.BlockDto.builder()
                                .index(block.getBlockIndex())
                                .hash(block.getBlockHash())
                                .prevHash(block.getPreviousHash())
                                .timestamp(block.getCreatedAt().toString())
                                .dataSummary(dataSummary)
                                .tampered(block.getTampered())
                                .txId(block.getTxId())
                                .cameraId(block.getCameraId())
                                .build();
                    })
                    .collect(Collectors.toList());

            BlockchainChainResponseDto response = BlockchainChainResponseDto.builder()
                    .peer(peer)
                    .blocks(blockDtos)
                    .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error fetching blockchain chain", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * ✅ Blockchain network status API.
     * Returns status of all peers in the network.
     * 
     * GET /api/blockchain/network
     */
    @GetMapping("/network")
    public ResponseEntity<BlockchainNetworkResponseDto> getNetwork() {
        try {
            logger.info("Fetching blockchain network status");

            List<String> peerIds = blockchainBlockRepository.findAllPeerIds();
            if (peerIds.isEmpty()) {
                peerIds = Collections.singletonList("A"); // Default peer
            }

            List<BlockchainNetworkResponseDto.PeerDto> peers = peerIds.stream()
                    .map(peerId -> {
                        Optional<BlockchainBlock> latestBlock = blockchainBlockRepository.findLatestByPeerId(peerId);
                        long blockCount = blockchainBlockRepository.findByPeerIdOrderByBlockIndex(peerId).size();

                        return BlockchainNetworkResponseDto.PeerDto.builder()
                                .peer(peerId)
                                .head(latestBlock.map(BlockchainBlock::getBlockHash).orElse(null))
                                .blockCount(blockCount)
                                .latestIndex(latestBlock.map(BlockchainBlock::getBlockIndex).orElse(0L))
                                .build();
                    })
                    .collect(Collectors.toList());

            BlockchainNetworkResponseDto response = BlockchainNetworkResponseDto.builder()
                    .peers(peers)
                    .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error fetching blockchain network status", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Recompute blockchain chain for a peer.
     * POST /api/blockchain/recompute
     */
    @PostMapping("/recompute")
    public ResponseEntity<Map<String, Object>> recompute(@RequestBody Map<String, String> request) {
        try {
            String peer = request.get("peer");
            logger.info("Recomputing chain for peer: {}", peer);

            List<BlockchainBlock> blocks = blockchainBlockRepository.findByPeerIdOrderByBlockIndex(peer);
            int updated = 0;

            String previousHash = null;
            for (BlockchainBlock block : blocks) {
                // Recompute block hash
                String blockHashInput = String.format("%d|%s|%s|%s|%s",
                        block.getBlockIndex(),
                        previousHash != null ? previousHash : "",
                        block.getDataHash(),
                        block.getCreatedAt().toString(),
                        block.getProducerId() != null ? block.getProducerId() : ""
                );
                String newBlockHash = canonicalHashService.sha256Hex(blockHashInput);

                if (!newBlockHash.equals(block.getBlockHash())) {
                    block.setBlockHash(newBlockHash);
                    block.setPreviousHash(previousHash);
                    blockchainBlockRepository.save(block);
                    updated++;
                }

                previousHash = newBlockHash;
            }

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "peer", peer,
                    "updated_blocks", updated
            ));

        } catch (Exception e) {
            logger.error("Error recomputing chain", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "error", e.getMessage()));
        }
    }

    /**
     * Sync blockchain from one peer to others.
     * POST /api/blockchain/sync
     */
    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> sync(@RequestBody Map<String, Object> request) {
        try {
            String fromPeer = (String) request.get("from");
            @SuppressWarnings("unchecked")
            List<String> toPeers = (List<String>) request.getOrDefault("to", Collections.emptyList());

            logger.info("Syncing from peer {} to peers: {}", fromPeer, toPeers);

            List<BlockchainBlock> sourceBlocks = blockchainBlockRepository.findByPeerIdOrderByBlockIndex(fromPeer);
            List<String> syncedPeers = new ArrayList<>();

            for (String toPeer : toPeers) {
                // Copy blocks to target peer
                for (BlockchainBlock sourceBlock : sourceBlocks) {
                    BlockchainBlock targetBlock = BlockchainBlock.builder()
                            .blockIndex(sourceBlock.getBlockIndex())
                            .blockHash(sourceBlock.getBlockHash())
                            .previousHash(sourceBlock.getPreviousHash())
                            .dataHash(sourceBlock.getDataHash())
                            .peerId(toPeer)
                            .txId(sourceBlock.getTxId())
                            .cameraId(sourceBlock.getCameraId())
                            .segmentStart(sourceBlock.getSegmentStart())
                            .segmentEnd(sourceBlock.getSegmentEnd())
                            .producerId(sourceBlock.getProducerId())
                            .tampered(false)
                            .dataSummary(sourceBlock.getDataSummary())
                            .build();

                    blockchainBlockRepository.save(targetBlock);
                }
                syncedPeers.add(toPeer);
            }

            return ResponseEntity.ok(Map.of(
                    "synced", true,
                    "from", fromPeer,
                    "synced_to", syncedPeers
            ));

        } catch (Exception e) {
            logger.error("Error syncing peers", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("synced", false, "error", e.getMessage()));
        }
    }

    /**
     * Helper method to compute SHA-256 hash.
     */
    private String computeSHA256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Error computing SHA-256 hash", e);
        }
    }
}
