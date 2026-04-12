package com.dics.dics_backend.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entity for storing blockchain blocks.
 * Each block represents a transaction or group of transactions on the blockchain.
 */
@Entity
@Table(name = "blockchain_block")
// Note: Indexes are managed via database migrations, not JPA annotations
// to avoid conflicts when using ddl-auto: update
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "block_index", nullable = false)
    private Long blockIndex;

    @Column(name = "block_hash", nullable = false, unique = true, length = 64)
    private String blockHash;

    @Column(name = "previous_hash", length = 64)
    private String previousHash;

    @Column(name = "data_hash", nullable = false, length = 64)
    private String dataHash; // Hash of the canonical metadata

    @Column(name = "peer_id", nullable = false, length = 64)
    private String peerId; // Blockchain peer identifier (e.g., "A", "B", "C")

    @Column(name = "tx_id", length = 256)
    private String txId; // Transaction ID

    @Column(name = "camera_id", length = 128)
    private String cameraId;

    @Column(name = "segment_start")
    private LocalDateTime segmentStart;

    @Column(name = "segment_end")
    private LocalDateTime segmentEnd;

    @Column(name = "producer_id", length = 128)
    private String producerId;

    @Column(name = "tampered", nullable = false)
    @Builder.Default
    private Boolean tampered = false;

    @Column(name = "data_summary", columnDefinition = "TEXT")
    private String dataSummary; // JSON summary of block data

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

