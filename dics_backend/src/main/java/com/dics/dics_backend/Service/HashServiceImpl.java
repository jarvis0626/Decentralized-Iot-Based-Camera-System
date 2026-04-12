package com.dics.dics_backend.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Service
public class HashServiceImpl implements HashService {

    private final ObjectMapper mapper;

    public HashServiceImpl() {
        mapper = new ObjectMapper();
        mapper.configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    /**
     * Convert map data into canonical (sorted) JSON string.
     */
    @Override
    public String toCanonicalJson(Map<String, Object> data) throws JsonProcessingException {
        TreeMap<String, Object> sorted = new TreeMap<>(data);
        return mapper.writeValueAsString(sorted);
    }

    /**
     * Compute SHA-256 hash in hex form.
     */
    @Override
    public String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] h = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Error computing SHA-256", e);
        }
    }

    /**
     * Create a blockchain-style block from a CCTV device record.
     */
    public Map<String, Object> createBlock(Map<String, Object> deviceRecord, String submitter) throws Exception {
        // 1️⃣ Add timestamp + nonce
        String timestamp = Instant.now().toString();
        deviceRecord.put("timestamp", timestamp);
        deviceRecord.put("nonce", UUID.randomUUID().toString());

        // 2️⃣ Canonicalize & hash the data
        String canonical = toCanonicalJson(deviceRecord);
        String dataHash = sha256Hex(canonical);

        // 3️⃣ Get previous hash (stubbed for now)
        String previousHash = getLatestBlockHashOrNull();

        // 4️⃣ Determine next block index (stubbed)
        int nextIndex = getNextBlockIndex();

        // 5️⃣ Compute block hash
        String blockString = String.format("%d|%s|%s|%s|%s",
                nextIndex,
                previousHash == null ? "" : previousHash,
                dataHash,
                timestamp,
                submitter
        );
        String blockHash = sha256Hex(blockString);

        // 6️⃣ Prepare response (later you’ll save this to DB)
        Map<String, Object> resp = new HashMap<>();
        resp.put("index", nextIndex);
        resp.put("canonical", canonical);
        resp.put("dataHash", dataHash);
        resp.put("previousHash", previousHash);
        resp.put("blockHash", blockHash);
        resp.put("timestamp", timestamp);
        return resp;
    }

    /**
     * Stub: Get last block hash (later replace with DB lookup)
     */
    private String getLatestBlockHashOrNull() {
        // TODO: replace with repository lookup for last saved block
        return null;
    }

    /**
     * Stub: Get next block index (later replace with DB query)
     */
    private int getNextBlockIndex() {
        // TODO: replace with repository query for max(block_index) + 1
        return 1;
    }
}
