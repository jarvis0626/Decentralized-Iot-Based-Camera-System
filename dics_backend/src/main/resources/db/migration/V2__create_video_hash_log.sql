-- V2__create_video_hash_log.sql
-- Migration for video integrity verification module

CREATE TABLE IF NOT EXISTS video_hash_log (
    id BIGSERIAL PRIMARY KEY,
    camera_id VARCHAR(128) NOT NULL,
    dvr_id VARCHAR(128),
    segment_start TIMESTAMP NOT NULL,
    segment_end TIMESTAMP NOT NULL,
    duration_seconds BIGINT,
    file_size_bytes BIGINT,
    video_checksum VARCHAR(64) NOT NULL,
    firmware_version VARCHAR(128),
    metadata_version VARCHAR(32),
    canonical_metadata_hash VARCHAR(64) NOT NULL,
    blockchain_tx_id VARCHAR(256),
    blockchain_block_number BIGINT,
    blockchain_submitted_at TIMESTAMP,
    producer_id VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for efficient queries
CREATE INDEX IF NOT EXISTS idx_camera_segment ON video_hash_log(camera_id, segment_start, segment_end);
CREATE INDEX IF NOT EXISTS idx_created_at ON video_hash_log(created_at);
CREATE INDEX IF NOT EXISTS idx_blockchain_tx_id ON video_hash_log(blockchain_tx_id);
CREATE INDEX IF NOT EXISTS idx_camera_id ON video_hash_log(camera_id);

-- Add comment
COMMENT ON TABLE video_hash_log IS 'Stores video segment hash logs for integrity verification';
COMMENT ON COLUMN video_hash_log.canonical_metadata_hash IS 'SHA-256 hash of canonicalized metadata JSON';
COMMENT ON COLUMN video_hash_log.blockchain_tx_id IS 'Hyperledger Fabric transaction ID';
COMMENT ON COLUMN video_hash_log.blockchain_block_number IS 'Block number in blockchain';

