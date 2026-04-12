-- V1__init_schema.sql
CREATE TABLE IF NOT EXISTS device (
                                      id BIGSERIAL PRIMARY KEY,
                                      ip VARCHAR(64) NOT NULL,
    mac VARCHAR(64),
    vendor VARCHAR(128),
    model VARCHAR(128),
    hostname VARCHAR(128),
    first_seen TIMESTAMP DEFAULT now(),
    last_seen TIMESTAMP DEFAULT now(),
    geo_lat double precision,
    geo_lon double precision
    );

CREATE TABLE IF NOT EXISTS port (
                                    id BIGSERIAL PRIMARY KEY,
                                    device_id BIGINT REFERENCES device(id) ON DELETE CASCADE,
    port INT,
    protocol VARCHAR(16),
    service VARCHAR(128),
    banner TEXT
    );

CREATE TABLE IF NOT EXISTS cve (
                                   id BIGSERIAL PRIMARY KEY,
                                   cve_id VARCHAR(64) UNIQUE,
    summary TEXT,
    score double precision
    );

CREATE TABLE IF NOT EXISTS device_cve (
                                          device_id BIGINT REFERENCES device(id) ON DELETE CASCADE,
    cve_id BIGINT REFERENCES cve(id) ON DELETE CASCADE,
    PRIMARY KEY (device_id, cve_id)
    );

CREATE TABLE IF NOT EXISTS snapshot (
                                        id BIGSERIAL PRIMARY KEY,
                                        device_id BIGINT REFERENCES device(id) ON DELETE CASCADE,
    filename VARCHAR(256),
    created_at TIMESTAMP DEFAULT now()
    );
