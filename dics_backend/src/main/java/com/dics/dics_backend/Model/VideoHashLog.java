package com.dics.dics_backend.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entity for storing video segment hash logs.
 * Each record represents a video segment (00:00-12:00 or 12:00-24:00) with its computed hash.
 */
@Entity
@Table(name = "video_hash_log", indexes = {
    @Index(name = "idx_camera_segment", columnList = "camera_id,segment_start,segment_end"),
    @Index(name = "idx_created_at", columnList = "created_at")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VideoHashLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "camera_id", nullable = false, length = 128)
    private String cameraId;

    @Column(name = "dvr_id", length = 128)
    private String dvrId;

    @Column(name = "segment_start", nullable = false)
    private LocalDateTime segmentStart;

    @Column(name = "segment_end", nullable = false)
    private LocalDateTime segmentEnd;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "video_checksum", nullable = false, length = 64)
    private String videoChecksum; // SHA-256 hash

    @Column(name = "firmware_version", length = 128)
    private String firmwareVersion;

    @Column(name = "metadata_version", length = 32)
    private String metadataVersion;

    @Column(name = "canonical_metadata_hash", nullable = false, length = 64)
    private String canonicalMetadataHash; // SHA-256 of canonicalized metadata JSON

    @Column(name = "blockchain_tx_id", length = 256)
    private String blockchainTxId; // Hyperledger Fabric transaction ID

    @Column(name = "blockchain_block_number")
    private Long blockchainBlockNumber;

    @Column(name = "blockchain_submitted_at")
    private LocalDateTime blockchainSubmittedAt;

    @Column(name = "producer_id", length = 128)
    private String producerId; // Who submitted this (e.g., "DICS_Backend")

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

