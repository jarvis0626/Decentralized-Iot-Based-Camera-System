# Video Integrity Verification - Demo Script

## Quick Start Demo

This script demonstrates the complete video integrity verification workflow.

### Prerequisites

1. PostgreSQL running on `localhost:5432`
2. Spring Boot application running on `http://localhost:9090`
3. Environment variables set (or use defaults)

### Step-by-Step Demo

#### 1. Start the Application

```bash
# Set environment variables (optional - defaults work for simulated mode)
export DICS_VIDEO_INTEGRITY_ENABLED=true
export DICS_VIDEO_INTEGRITY_SIMULATE_CHECKSUM=true
export DICS_BLOCKCHAIN_ENABLED=true
export DICS_BLOCKCHAIN_MODE=simulated

# Start Spring Boot
mvn spring-boot:run
```

#### 2. Submit Morning Segment (00:00-12:00)

```bash
curl -X POST http://localhost:9090/api/video-integrity/submit \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "192.168.1.100",
    "dvr_id": "DVR-001",
    "segment_start": "2024-01-15T00:00:00",
    "segment_end": "2024-01-15T12:00:00",
    "duration_seconds": 43200,
    "file_size_bytes": 1073741824,
    "video_checksum": "a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890",
    "firmware_version": "v2.1.0"
  }'
```

**Expected Output:**
```json
{
  "status": "success",
  "hashLogId": 1,
  "canonicalHash": "abc123def456...",
  "blockchainTxId": "TX_1234567890ABCDEF"
}
```

**Note the `canonicalHash` value - you'll need it for verification.**

#### 3. Verify Integrity (Valid Case)

Use the **exact same** request body as submission:

```bash
curl -X POST http://localhost:9090/api/video-integrity/verify \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "192.168.1.100",
    "dvr_id": "DVR-001",
    "segment_start": "2024-01-15T00:00:00",
    "segment_end": "2024-01-15T12:00:00",
    "duration_seconds": 43200,
    "file_size_bytes": 1073741824,
    "video_checksum": "a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890",
    "firmware_version": "v2.1.0"
  }'
```

**Expected Output:**
```json
{
  "is_valid": true,
  "is_tampered": false,
  "stored_hash": "abc123def456...",
  "computed_hash": "abc123def456...",
  "camera_id": "192.168.1.100",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "verification_timestamp": "2024-01-16T10:30:00",
  "message": "Video integrity verified successfully"
}
```

**✅ Key Point:** `stored_hash` and `computed_hash` match → Integrity confirmed!

#### 4. Simulate Tampering (Invalid Case)

Modify the `video_checksum` to simulate tampering:

```bash
curl -X POST http://localhost:9090/api/video-integrity/verify \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "192.168.1.100",
    "dvr_id": "DVR-001",
    "segment_start": "2024-01-15T00:00:00",
    "segment_end": "2024-01-15T12:00:00",
    "duration_seconds": 43200,
    "file_size_bytes": 1073741824,
    "video_checksum": "TAMPERED_CHECKSUM_12345678901234567890123456789012345678901234567890",
    "firmware_version": "v2.1.0"
  }'
```

**Expected Output:**
```json
{
  "is_valid": false,
  "is_tampered": true,
  "stored_hash": "abc123def456...",
  "computed_hash": "xyz789different...",
  "camera_id": "192.168.1.100",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "verification_timestamp": "2024-01-16T10:30:00",
  "message": "Video integrity check failed - possible tampering detected"
}
```

**🚨 Key Point:** `stored_hash` ≠ `computed_hash` → Tampering detected!

#### 5. Submit Evening Segment (12:00-24:00)

```bash
curl -X POST http://localhost:9090/api/video-integrity/submit \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "192.168.1.100",
    "dvr_id": "DVR-001",
    "segment_start": "2024-01-15T12:00:00",
    "segment_end": "2024-01-15T23:59:59",
    "duration_seconds": 43199,
    "file_size_bytes": 1073709056,
    "video_checksum": "b2c3d4e5f6a7890123456789012345678901234567890123456789012345678901",
    "firmware_version": "v2.1.0"
  }'
```

#### 6. Check Database Records

Connect to PostgreSQL and query:

```sql
SELECT 
    id,
    camera_id,
    segment_start,
    segment_end,
    canonical_metadata_hash,
    blockchain_tx_id,
    blockchain_submitted_at,
    created_at
FROM video_hash_log
ORDER BY created_at DESC;
```

#### 7. Verify Multiple Segments

Verify both segments:

```bash
# Verify morning segment
curl -X POST http://localhost:9090/api/video-integrity/verify \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "192.168.1.100",
    "dvr_id": "DVR-001",
    "segment_start": "2024-01-15T00:00:00",
    "segment_end": "2024-01-15T12:00:00",
    "duration_seconds": 43200,
    "file_size_bytes": 1073741824,
    "video_checksum": "a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890",
    "firmware_version": "v2.1.0"
  }'

# Verify evening segment
curl -X POST http://localhost:9090/api/video-integrity/verify \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "192.168.1.100",
    "dvr_id": "DVR-001",
    "segment_start": "2024-01-15T12:00:00",
    "segment_end": "2024-01-15T23:59:59",
    "duration_seconds": 43199,
    "file_size_bytes": 1073709056,
    "video_checksum": "b2c3d4e5f6a7890123456789012345678901234567890123456789012345678901",
    "firmware_version": "v2.1.0"
  }'
```

## What to Show Judges

### 1. Submission Success
- Show successful submission response with transaction ID
- Explain that hash is stored in database and blockchain

### 2. Integrity Verification (Valid)
- Show successful verification with matching hashes
- Explain that recomputed hash matches stored hash → no tampering

### 3. Tampering Detection (Invalid)
- Show failed verification with mismatched hashes
- Explain that recomputed hash differs from stored hash → tampering detected

### 4. Database Records
- Show immutable hash storage in database
- Show transaction IDs and timestamps

### 5. Blockchain Integration (if enabled)
- Show blockchain transaction IDs
- Explain immutable storage on distributed ledger

## Troubleshooting

### Issue: "No stored hash found"
**Solution:** Ensure you've submitted the segment before verifying.

### Issue: Hash mismatch even with same data
**Solution:** Check that all fields match exactly, including:
- Timestamp format (ISO format)
- Null vs empty string handling
- Field order (shouldn't matter due to canonicalization)

### Issue: Blockchain submission fails
**Solution:** 
- For simulated mode: This is expected, TX ID will be simulated
- For Fabric mode: Ensure network is running and configured

## Advanced: Testing with Real Hyperledger Fabric

If you have a Fabric network running:

1. Deploy chaincode (see `VIDEO_INTEGRITY_MODULE.md`)
2. Set environment variables:
   ```bash
   export DICS_BLOCKCHAIN_ENABLED=true
   export DICS_BLOCKCHAIN_MODE=fabric
   export DICS_BLOCKCHAIN_GATEWAY_PEER_ENDPOINT=grpc://localhost:7051
   ```
3. Configure wallet and connection profile in code
4. Run the same demo - transactions will be on real blockchain

## Summary

This demo shows:
- ✅ Video segment submission with hash generation
- ✅ Integrity verification (valid case)
- ✅ Tampering detection (invalid case)
- ✅ Database storage
- ✅ Blockchain integration (simulated or real)

The system ensures video integrity by:
1. Generating canonical metadata
2. Computing SHA-256 hash
3. Storing hash immutably (database + blockchain)
4. Verifying by recomputing and comparing

