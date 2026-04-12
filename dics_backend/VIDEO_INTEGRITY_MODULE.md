# Video Integrity Verification Module

## Overview

This module provides blockchain-based video integrity verification for the DICS (Decentralized IoT CCTV Security Framework) backend. It processes CCTV/DVR video segments twice per day (00:00-12:00 and 12:00-24:00), generates canonical metadata, computes SHA-256 hashes, and stores them immutably on a Hyperledger Fabric blockchain.

## Architecture

### Components

1. **VideoMetadataService**: Generates canonical metadata from video segment information
2. **CanonicalHashService**: Computes SHA-256 hashes of canonicalized metadata
3. **BlockchainSubmitService**: Submits hashes to Hyperledger Fabric blockchain
4. **BlockchainQueryService**: Queries hashes from blockchain
5. **VideoIntegrityService**: Orchestrates the complete workflow
6. **ScheduledHashJob**: Scheduled job that processes segments twice daily
7. **VerificationController**: REST API for manual submission and verification

### Data Flow

```
Video Segment → Metadata Generation → Canonicalization → SHA-256 Hash → Database Storage → Blockchain Submission
                                                                                              ↓
Verification Request → Metadata Generation → Canonicalization → SHA-256 Hash → Compare with Stored Hash
```

## Installation & Setup

### 1. Database Migration

The module includes a Flyway migration script that creates the `video_hash_log` table:

```sql
-- Located at: src/main/resources/db/migration/V2__create_video_hash_log.sql
```

Enable Flyway in `application.yml`:

```yaml
spring:
  flyway:
    enabled: true
```

### 2. Dependencies

The following dependencies are already added to `pom.xml`:

- Hyperledger Fabric Java SDK
- Fabric Gateway Java
- gRPC for Fabric communication
- Spring Scheduling

### 3. Configuration

Update `application.yml` or set environment variables:

```yaml
dics:
  video-integrity:
    enabled: ${DICS_VIDEO_INTEGRITY_ENABLED:true}
    simulate-video-checksum: ${DICS_VIDEO_INTEGRITY_SIMULATE_CHECKSUM:true}
    morning-cron: ${DICS_VIDEO_INTEGRITY_MORNING_CRON:0 5 0 * * ?}
    evening-cron: ${DICS_VIDEO_INTEGRITY_EVENING_CRON:0 5 0 * * ?}
  
  blockchain:
    enabled: ${DICS_BLOCKCHAIN_ENABLED:false}
    mode: ${DICS_BLOCKCHAIN_MODE:simulated}
    channel-name: ${DICS_BLOCKCHAIN_CHANNEL_NAME:dics-channel}
    chaincode-name: ${DICS_BLOCKCHAIN_CHAINCODE_NAME:video-integrity}
    gateway-peer-endpoint: ${DICS_BLOCKCHAIN_GATEWAY_PEER_ENDPOINT:grpc://localhost:7051}
    msp-id: ${DICS_BLOCKCHAIN_MSP_ID:Org1MSP}
    cert-path: ${DICS_BLOCKCHAIN_CERT_PATH:}
    key-path: ${DICS_BLOCKCHAIN_KEY_PATH:}
    producer-id: ${DICS_BLOCKCHAIN_PRODUCER_ID:DICS_Backend}
```

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `DICS_VIDEO_INTEGRITY_ENABLED` | `true` | Enable video integrity processing |
| `DICS_VIDEO_INTEGRITY_SIMULATE_CHECKSUM` | `true` | Use simulated checksums (for testing) |
| `DICS_BLOCKCHAIN_ENABLED` | `false` | Enable blockchain integration |
| `DICS_BLOCKCHAIN_MODE` | `simulated` | Blockchain mode: `fabric` or `simulated` |
| `DICS_BLOCKCHAIN_CHANNEL_NAME` | `dics-channel` | Fabric channel name |
| `DICS_BLOCKCHAIN_CHAINCODE_NAME` | `video-integrity` | Chaincode name |
| `DICS_BLOCKCHAIN_GATEWAY_PEER_ENDPOINT` | `grpc://localhost:7051` | Fabric peer endpoint |
| `DICS_BLOCKCHAIN_MSP_ID` | `Org1MSP` | Membership Service Provider ID |
| `DICS_BLOCKCHAIN_PRODUCER_ID` | `DICS_Backend` | Producer identifier |

## Hyperledger Fabric Setup

### 1. Chaincode Deployment

The chaincode is located at: `chaincode/video-integrity/`

#### Prerequisites

- Hyperledger Fabric network running (v2.2+)
- Node.js 12+ installed
- Fabric peer CLI tools

#### Deploy Chaincode

```bash
# Navigate to chaincode directory
cd chaincode/video-integrity

# Install dependencies
npm install

# Package chaincode (using peer CLI)
peer lifecycle chaincode package video-integrity.tar.gz \
  --path . \
  --lang node \
  --label video-integrity_1.0

# Install chaincode on peer
peer lifecycle chaincode install video-integrity.tar.gz

# Approve chaincode definition
peer lifecycle chaincode approveformyorg \
  -o orderer.example.com:7050 \
  --channelID dics-channel \
  --name video-integrity \
  --version 1.0 \
  --package-id <PACKAGE_ID> \
  --sequence 1 \
  --signature-policy "OR('Org1MSP.member')"

# Commit chaincode definition
peer lifecycle chaincode commit \
  -o orderer.example.com:7050 \
  --channelID dics-channel \
  --name video-integrity \
  --version 1.0 \
  --sequence 1 \
  --signature-policy "OR('Org1MSP.member')"
```

### 2. Configure Backend Connection

For production Fabric integration, uncomment and configure the Fabric Gateway code in:
- `BlockchainSubmitServiceImpl.java`
- `BlockchainQueryServiceImpl.java`

You'll need:
- Wallet directory with user identity
- Connection profile JSON file
- Proper certificates and keys

## API Endpoints

### 1. Submit Video Segment

**POST** `/api/video-integrity/submit`

Submit a video segment for processing and blockchain storage.

**Request Body:**
```json
{
  "camera_id": "192.168.1.100",
  "dvr_id": "DVR-001",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "duration_seconds": 43200,
  "file_size_bytes": 1073741824,
  "video_checksum": "a1b2c3d4e5f6...",
  "firmware_version": "v2.1.0"
}
```

**Response:**
```json
{
  "status": "success",
  "hashLogId": 1,
  "canonicalHash": "abc123...",
  "blockchainTxId": "TX_1234567890ABCDEF"
}
```

### 2. Verify Integrity

**POST** `/api/video-integrity/verify`

Verify video integrity by comparing recomputed hash with stored hash.

**Request Body:**
```json
{
  "camera_id": "192.168.1.100",
  "dvr_id": "DVR-001",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "duration_seconds": 43200,
  "file_size_bytes": 1073741824,
  "video_checksum": "a1b2c3d4e5f6...",
  "firmware_version": "v2.1.0"
}
```

**Response:**
```json
{
  "is_valid": true,
  "is_tampered": false,
  "stored_hash": "abc123...",
  "computed_hash": "abc123...",
  "camera_id": "192.168.1.100",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "verification_timestamp": "2024-01-16T10:30:00",
  "message": "Video integrity verified successfully"
}
```

## Scheduled Jobs

The system includes two scheduled jobs that run twice daily:

1. **Morning Segment** (00:00-12:00): Runs at 12:05 AM daily
2. **Evening Segment** (12:00-24:00): Runs at 12:05 AM daily

These jobs:
- Query all discovered cameras from the database
- Process each camera's video segment
- Generate metadata and compute hashes
- Store in database and submit to blockchain

Cron expressions can be customized via environment variables.

## Demo Instructions

### Prerequisites

1. PostgreSQL database running
2. Spring Boot application compiled and ready
3. (Optional) Hyperledger Fabric network running

### Step 1: Start Backend

```bash
# Set environment variables
export DICS_VIDEO_INTEGRITY_ENABLED=true
export DICS_VIDEO_INTEGRITY_SIMULATE_CHECKSUM=true
export DICS_BLOCKCHAIN_ENABLED=true
export DICS_BLOCKCHAIN_MODE=simulated

# Start Spring Boot application
mvn spring-boot:run
```

### Step 2: Submit Test Video Segment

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

**Expected Response:**
```json
{
  "status": "success",
  "hashLogId": 1,
  "canonicalHash": "abc123...",
  "blockchainTxId": "TX_1234567890ABCDEF"
}
```

**Save the `canonicalHash` value for verification.**

### Step 3: Verify Integrity (Valid Case)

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

**Expected Response:**
```json
{
  "is_valid": true,
  "is_tampered": false,
  "stored_hash": "abc123...",
  "computed_hash": "abc123...",
  "message": "Video integrity verified successfully"
}
```

### Step 4: Simulate Tampering (Invalid Case)

Modify the request to simulate tampering:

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

**Expected Response:**
```json
{
  "is_valid": false,
  "is_tampered": true,
  "stored_hash": "abc123...",
  "computed_hash": "different_hash...",
  "message": "Video integrity check failed - possible tampering detected"
}
```

### Step 5: Check Database

Query the `video_hash_log` table:

```sql
SELECT 
    id,
    camera_id,
    segment_start,
    segment_end,
    canonical_metadata_hash,
    blockchain_tx_id,
    created_at
FROM video_hash_log
ORDER BY created_at DESC;
```

### Step 6: What to Show Judges

1. **Submission Log**: Show the successful submission with transaction ID
2. **Verification Success**: Show valid verification response
3. **Tampering Detection**: Show failed verification when data is modified
4. **Database Records**: Show immutable hash storage
5. **Blockchain Transaction** (if Fabric is running): Show transaction on blockchain

## Testing

### Unit Tests

Create test classes for:
- `VideoMetadataServiceTest`
- `CanonicalHashServiceTest`
- `VideoIntegrityServiceTest`
- `VerificationControllerTest`

### Integration Tests

Test the complete workflow:
1. Submit video segment
2. Verify integrity (valid)
3. Verify integrity (tampered)
4. Check database records
5. Check blockchain submission (if enabled)

## Troubleshooting

### Issue: Scheduled jobs not running

**Solution**: Ensure `@EnableScheduling` is present in `DicsBackendApplication.java` and cron expressions are valid.

### Issue: Blockchain submission fails

**Solution**: 
- Check if `DICS_BLOCKCHAIN_ENABLED=true`
- For simulated mode, ensure `DICS_BLOCKCHAIN_MODE=simulated`
- For Fabric mode, ensure network is running and credentials are configured

### Issue: Hash mismatch during verification

**Solution**: 
- Ensure metadata is canonicalized identically (sorted keys, no whitespace)
- Check that all fields match exactly (including null/empty handling)

## Production Considerations

1. **Real Video Checksums**: Replace simulated checksums with actual SHA-256 of video files
2. **Fabric Network**: Set up production Hyperledger Fabric network
3. **Error Handling**: Implement retry logic for blockchain submissions
4. **Monitoring**: Add logging and metrics for production monitoring
5. **Security**: Secure blockchain credentials and keys
6. **Performance**: Optimize database queries and blockchain interactions

## File Structure

```
src/main/java/com/dics/dics_backend/
├── Controller/
│   └── VerificationController.java
├── Dto/
│   ├── VideoMetadataDto.java
│   ├── VerifyRequestDto.java
│   └── VerifyResponseDto.java
├── Model/
│   └── VideoHashLog.java
├── Repo/
│   └── VideoHashLogRepository.java
└── Service/
    ├── VideoMetadataService.java
    ├── VideoMetadataServiceImpl.java
    ├── CanonicalHashService.java
    ├── CanonicalHashServiceImpl.java
    ├── BlockchainSubmitService.java
    ├── BlockchainSubmitServiceImpl.java
    ├── BlockchainQueryService.java
    ├── BlockchainQueryServiceImpl.java
    ├── VideoIntegrityService.java
    ├── VideoIntegrityServiceImpl.java
    └── ScheduledHashJob.java

src/main/resources/
└── db/migration/
    └── V2__create_video_hash_log.sql

chaincode/video-integrity/
├── index.js
└── package.json
```

## License

Apache 2.0

