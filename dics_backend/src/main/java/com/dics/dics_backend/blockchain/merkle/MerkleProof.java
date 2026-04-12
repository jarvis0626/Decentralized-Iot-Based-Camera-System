package com.dics.dics_backend.blockchain.merkle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Merkle proof for verifying a leaf node in the tree.
 * Contains the path from leaf to root with sibling hashes.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerkleProof {
    private String leafHash;
    private List<String> siblingHashes; // Hashes of sibling nodes along the path
    private List<Boolean> isLeftSibling; // true if sibling is on the left, false if on the right
    private String rootHash;
    private int leafIndex;

    public MerkleProof(String leafHash, int leafIndex) {
        this.leafHash = leafHash;
        this.leafIndex = leafIndex;
        this.siblingHashes = new ArrayList<>();
        this.isLeftSibling = new ArrayList<>();
    }

    public void addSibling(String siblingHash, boolean isLeft) {
        this.siblingHashes.add(siblingHash);
        this.isLeftSibling.add(isLeft);
    }
}

