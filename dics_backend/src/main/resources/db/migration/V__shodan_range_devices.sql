-- Shodan range scan metadata, canonical device records, and failure tracking.
-- Creates scan_jobs, devices (canonical Shodan devices), and scan_failures tables.

CREATE TABLE IF NOT EXISTS scan_jobs (
    job_id VARCHAR(64) PRIMARY KEY,
    type VARCHAR(64) NOT NULL,
    cidr VARCHAR(64) NOT NULL,
    query TEXT,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now(),
    total_found INT DEFAULT 0,
    processed_count INT DEFAULT 0,
    max_results INT DEFAULT 1000,
    merge_with_global BOOLEAN DEFAULT FALSE,
    last_error TEXT
);

CREATE TABLE IF NOT EXISTS devices (
    id UUID PRIMARY KEY,
    ip VARCHAR(64) NOT NULL,
    source VARCHAR(32) NOT NULL,
    raw_shodan JSONB,
    ports INTEGER[],
    banners JSONB,
    vendor VARCHAR(128),
    product VARCHAR(128),
    model VARCHAR(128),
    cpe VARCHAR(256),
    asn VARCHAR(64),
    isp VARCHAR(128),
    lat DOUBLE PRECISION,
    lon DOUBLE PRECISION,
    country VARCHAR(64),
    city VARCHAR(128),
    first_seen TIMESTAMPTZ,
    last_seen TIMESTAMPTZ,
    threat_score DOUBLE PRECISION,
    cve_list TEXT[],
    merged BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_devices_ip ON devices(ip);
CREATE INDEX IF NOT EXISTS idx_devices_threat_score ON devices(threat_score);

CREATE TABLE IF NOT EXISTS scan_failures (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(64) REFERENCES scan_jobs(job_id) ON DELETE CASCADE,
    error_message TEXT,
    stacktrace TEXT,
    created_at TIMESTAMPTZ DEFAULT now()
);

