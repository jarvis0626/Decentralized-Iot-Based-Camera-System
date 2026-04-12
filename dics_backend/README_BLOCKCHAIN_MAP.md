# Blockchain & Map Integration Guide

## Overview

This document describes the production-ready blockchain-based video metadata provenance system with real-time Mapbox map visualization.

## Architecture

### Data Flow

```
CCTV SD Card → Edge Agent → Backend → Canonicalizer → SHA-256 → Blockchain Submit → DB Record → Frontend Map & Provenance Beacon™
```

### Components

1. **Backend Services**
   - `CanonicalHashService`: RFC-8785 compliant canonical JSON hashing
   - `BlockchainSubmitService`: Hyperledger Fabric integration with DB fallback
   - `HashScheduler`: Runs every 1 minute to process pending submissions
   - `GeoEnrichmentService`: Enriches device records with geo coordinates
   - `MetadataService`: Handles metadata submission and verification

2. **Frontend Components**
   - `GlobalMap`: Mapbox map with device clustering and risk visualization
   - `ProvenanceBeacon`: Interactive timeline showing segment lineage
   - `BlockchainEnhanced`: Main dashboard integrating map and blockchain

3. **APIs**
   - `POST /api/metadata/submit`: Submit video metadata
   - `POST /api/metadata/verify`: Verify metadata integrity
   - `GET /api/map/devices`: Get devices as GeoJSON
   - `GET /api/map/device/{id}`: Get device with blockchain timeline
   - `GET /api/provenance/{camera_id}`: Get Merkle lineage
   - `POST /api/hash/schedule/run`: Trigger scheduler manually
   - `GET /api/config`: Get configuration (Mapbox key)

## Configuration

### Environment Variables

Create `.env` file or set environment variables:

```bash
# Mapbox (required for map visualization)
MAPBOX_API_KEY=pk.your_mapbox_token_here

# Blockchain (optional - uses DB fallback if not configured)
FABRIC_NETWORK_CONFIG_PATH=/path/to/connection.json
FABRIC_WALLET_PATH=/path/to/wallet
FABRIC_CHANNEL_NAME=dics-channel
FABRIC_CHAINCODE_NAME=video-integrity
BLOCKCHAIN_FALLBACK_KEY=your_hmac_key_for_db_fallback

# GeoIP (optional)
GEOIP_DB_PATH=/path/to/GeoLite2-City.mmdb

# Scheduler
SCHEDULE_CRON=*/1 * * * *  # Every 1 minute (default)

# Demo Mode
DEMO_MODE=true  # Set to false for production
```

### Application Properties

Add to `application.yml`:

```yaml
mapbox:
  token: ${MAPBOX_API_KEY:}

dics:
  blockchain:
    enabled: ${BLOCKCHAIN_ENABLED:false}
    mode: ${BLOCKCHAIN_MODE:simulated}  # fabric or simulated
    channel-name: ${FABRIC_CHANNEL_NAME:dics-channel}
    chaincode-name: ${FABRIC_CHAINCODE_NAME:video-integrity}
    gateway-peer-endpoint: ${FABRIC_GATEWAY_ENDPOINT:grpc://localhost:7051}
    msp-id: ${FABRIC_MSP_ID:Org1MSP}
    cert-path: ${FABRIC_CERT_PATH:}
    key-path: ${FABRIC_KEY_PATH:}
    fallback-key: ${BLOCKCHAIN_FALLBACK_KEY:}
  
  scheduler:
    enabled: true
    cron: ${SCHEDULE_CRON:*/1 * * * *}
  
  geoip:
    enabled: true
    db-path: ${GEOIP_DB_PATH:}
  
  demo-mode: ${DEMO_MODE:true}
```

## Database Schema

The system uses the `video_hash_log` table (created by migration `V2__create_video_hash_log.sql`):

```sql
CREATE TABLE video_hash_log (
    id BIGSERIAL PRIMARY KEY,
    camera_id VARCHAR(128) NOT NULL,
    dvr_id VARCHAR(128),
    segment_start TIMESTAMP NOT NULL,
    segment_end TIMESTAMP NOT NULL,
    canonical_metadata_hash VARCHAR(64) NOT NULL,
    blockchain_tx_id VARCHAR(256),
    blockchain_submitted_at TIMESTAMP,
    producer_id VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

## Canonical Hashing

### Rules (RFC-8785 style)

1. **Objects**: Keys sorted lexicographically (Unicode codepoint order) recursively
2. **Arrays**: Preserve order, canonicalize each element
3. **Primitives**: Use JSON.stringify semantics
4. **Timestamps**: Normalize to UTC ISO8601 `YYYY-MM-DDTHH:mm:ssZ`
5. **Output**: No extra whitespace, UTF-8 bytes
6. **Hash**: SHA-256 over canonical bytes, hex lowercase (64 chars)

### Test Vectors

See `dics_backend/src/test/resources/hash_vectors.json` for 10 test vectors.

### Frontend/Backend Parity

The frontend `canonicalHash.ts` utility must produce identical hashes to the backend `CanonicalJsonUtil`. Both implementations follow the same rules.

## Blockchain Integration

### Hyperledger Fabric

1. **Setup Fabric Network** (if not using demo mode):
   ```bash
   # Follow Hyperledger Fabric documentation to set up network
   # Configure connection.json and wallet
   ```

2. **Chaincode Function**:
   ```javascript
   async submitHash(cameraId, segmentStart, segmentEnd, hash, producerId) {
     // Store hash in world state
     await ctx.stub.putState(
       `${cameraId}:${segmentStart}:${segmentEnd}`,
       Buffer.from(JSON.stringify({ hash, producerId, timestamp: new Date() }))
     );
     return ctx.stub.getTxID();
   }
   ```

3. **Enable Fabric Mode**:
   ```yaml
   dics:
     blockchain:
       enabled: true
       mode: fabric
   ```

### DB Fallback Mode

When Fabric is not available, the system uses database storage with HMAC:

- Transaction IDs are formatted as `dbrow:{id}`
- HMAC is computed using `BLOCKCHAIN_FALLBACK_KEY` (if provided)
- All functionality works identically, just without blockchain immutability

## Geo-Enrichment

### Historical Records

To enrich existing device records:

```bash
POST /api/scan/history/geo-enrich
```

This endpoint:
1. Finds devices without geo coordinates
2. Performs GeoIP lookup (MaxMind DB or external service)
3. Updates `device.geo_lat` and `device.geo_lon`
4. Broadcasts `device_updated` WebSocket events

### MaxMind Setup

1. Download GeoLite2-City database from MaxMind
2. Set `GEOIP_DB_PATH` environment variable
3. Enable geo-enrichment: `dics.geoip.enabled=true`

## WebSocket Events

The system broadcasts real-time events via WebSocket (`/ws/stream`):

- `metadata_submitted`: New metadata received
- `metadata_anchored`: Metadata anchored on blockchain (includes `tx_id`)
- `device_scanned`: New device discovered
- `device_updated`: Device information updated
- `provenance_update`: Provenance chain updated

## Frontend Integration

### Mapbox Setup

1. Get Mapbox token from https://mapbox.com
2. Set `MAPBOX_API_KEY` environment variable
3. Frontend automatically fetches token from `/api/config`

### Map Features

- **Clustering**: Devices are clustered at low zoom levels
- **Risk Colors**: Green (low), Yellow (medium), Red (high)
- **Pulsing Markers**: For tampered devices or high risk
- **Click Handler**: Opens device details with Provenance Beacon™

### Provenance Beacon™

The Provenance Beacon shows:
- Horizontal timeline of video segments
- Per-segment hash, prevHash, anchor tx_id
- Trust score and tamper indicator
- Download Merkle proof per segment

## Testing

### Canonical Hashing Tests

```bash
# Backend
mvn test -Dtest=CanonicalHashServiceTest

# Frontend
npm test -- canonicalHash.test.ts
```

### Integration Tests

```bash
# Test metadata submission
curl -X POST http://localhost:9090/api/metadata/submit \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "CAM-001",
    "segment_start": "2025-12-01T10:00:00Z",
    "segment_end": "2025-12-01T10:01:00Z",
    "file_size_bytes": 12345678
  }'

# Test verification
curl -X POST http://localhost:9090/api/metadata/verify \
  -H "Content-Type: application/json" \
  -d '{
    "camera_id": "CAM-001",
    "segment_start": "2025-12-01T10:00:00Z",
    "segment_end": "2025-12-01T10:01:00Z"
  }'
```

## Demo Mode

Demo mode (default) provides:
- Seeded sample data for devices
- Simulated blockchain transactions
- No external service dependencies
- Safe for development/testing

To enable production mode:
```yaml
dics:
  demo-mode: false
  blockchain:
    enabled: true
    mode: fabric
```

## Security Checklist

- [ ] Mapbox token stored securely (not in code)
- [ ] Blockchain certificates stored securely
- [ ] HMAC key for DB fallback is strong and secret
- [ ] TLS enabled for all API endpoints
- [ ] WebSocket connections use WSS (not WS) in production
- [ ] Database credentials secured
- [ ] Rate limiting enabled on public endpoints

## Troubleshooting

### Map Not Loading

1. Check Mapbox token: `GET /api/config`
2. Check browser console for errors
3. Verify `mapbox-gl` is installed: `npm list mapbox-gl`
4. Check CORS settings if API is on different domain

### Blockchain Not Submitting

1. Check `dics.blockchain.enabled` and `dics.blockchain.mode`
2. Verify Fabric network is running (if using Fabric)
3. Check logs for blockchain errors
4. Verify DB fallback is working (check for `dbrow:` tx_ids)

### Geo-Enrichment Not Working

1. Verify `GEOIP_DB_PATH` is set correctly
2. Check MaxMind database file exists and is readable
3. Verify `dics.geoip.enabled=true`
4. Check logs for GeoIP lookup errors

## Migration to Production Fabric

1. Set up Hyperledger Fabric network
2. Deploy chaincode with `submitHash` function
3. Configure connection.json and wallet
4. Set environment variables:
   ```bash
   BLOCKCHAIN_ENABLED=true
   BLOCKCHAIN_MODE=fabric
   FABRIC_NETWORK_CONFIG_PATH=/path/to/connection.json
   FABRIC_WALLET_PATH=/path/to/wallet
   ```
5. Restart backend
6. Verify transactions are being submitted: Check logs for Fabric tx_ids

## Support

For issues or questions:
1. Check logs: `logs/application.log`
2. Review WebSocket connection status in frontend
3. Verify all environment variables are set
4. Check database connectivity

