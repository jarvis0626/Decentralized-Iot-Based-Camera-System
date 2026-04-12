-- V5__add_shodan_metadata_to_device.sql
-- Migration to add shodan_metadata field to device table

ALTER TABLE device 
ADD COLUMN IF NOT EXISTS shodan_metadata TEXT;

COMMENT ON COLUMN device.shodan_metadata IS 'Shodan-specific metadata stored as JSON string';


