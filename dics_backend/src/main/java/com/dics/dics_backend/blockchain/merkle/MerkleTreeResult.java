package com.dics.dics_backend.blockchain.merkle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Result of building a Merkle tree from a batch of encrypted metadata.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerkleTreeResult {
    private String batchId;
    private String rootHash;
    private int leafCount;
    private List<MerkleProof> proofs;
    private MerkleTree tree; // Full tree for reference (optional)
}

