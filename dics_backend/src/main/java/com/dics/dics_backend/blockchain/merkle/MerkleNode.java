package com.dics.dics_backend.blockchain.merkle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a node in a Merkle tree.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerkleNode {
    private String hash;
    private MerkleNode left;
    private MerkleNode right;
    private MerkleNode parent;
    private boolean isLeaf;
    private int level;
    private int index;
}

