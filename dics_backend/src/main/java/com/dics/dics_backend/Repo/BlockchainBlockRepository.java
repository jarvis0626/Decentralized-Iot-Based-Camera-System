package com.dics.dics_backend.Repo;

import com.dics.dics_backend.Model.BlockchainBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BlockchainBlockRepository extends JpaRepository<BlockchainBlock, Long> {

    /**
     * Find all blocks for a specific peer, ordered by block index.
     */
    @Query("SELECT b FROM BlockchainBlock b WHERE b.peerId = :peerId ORDER BY b.blockIndex ASC")
    List<BlockchainBlock> findByPeerIdOrderByBlockIndex(@Param("peerId") String peerId);

    /**
     * Find the latest block for a peer (highest block index).
     */
    @Query("SELECT b FROM BlockchainBlock b WHERE b.peerId = :peerId ORDER BY b.blockIndex DESC")
    Optional<BlockchainBlock> findLatestByPeerId(@Param("peerId") String peerId);

    /**
     * Find block by hash.
     */
    Optional<BlockchainBlock> findByBlockHash(String blockHash);

    /**
     * Find block by transaction ID.
     */
    Optional<BlockchainBlock> findByTxId(String txId);

    /**
     * Get the next block index for a peer.
     */
    @Query("SELECT COALESCE(MAX(b.blockIndex), 0) + 1 FROM BlockchainBlock b WHERE b.peerId = :peerId")
    Long getNextBlockIndex(@Param("peerId") String peerId);

    /**
     * Get the latest block hash for a peer.
     */
    @Query("SELECT b.blockHash FROM BlockchainBlock b WHERE b.peerId = :peerId ORDER BY b.blockIndex DESC")
    Optional<String> findLatestBlockHashByPeerId(@Param("peerId") String peerId);

    /**
     * Find all unique peer IDs.
     */
    @Query("SELECT DISTINCT b.peerId FROM BlockchainBlock b")
    List<String> findAllPeerIds();
}

