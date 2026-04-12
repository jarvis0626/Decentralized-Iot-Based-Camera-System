-- V6__add_whois_metadata_to_device.sql
-- Migration to add whois_metadata field to device table

ALTER TABLE device 
ADD COLUMN IF NOT EXISTS whois_metadata TEXT;

COMMENT ON COLUMN device.whois_metadata IS 'WHOIS information stored as JSON string (org, country, ASN, etc.)';

