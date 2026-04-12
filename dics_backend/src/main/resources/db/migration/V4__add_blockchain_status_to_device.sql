-- V4__add_blockchain_status_to_device.sql
-- Migration to add blockchain_status field to device table

ALTER TABLE device 
ADD COLUMN IF NOT EXISTS blockchain_status VARCHAR(32) DEFAULT 'pending';

COMMENT ON COLUMN device.blockchain_status IS 'Blockchain status: pending, confirmed, rejected';

-- Create index for efficient queries
CREATE INDEX IF NOT EXISTS idx_device_blockchain_status ON device(blockchain_status);

