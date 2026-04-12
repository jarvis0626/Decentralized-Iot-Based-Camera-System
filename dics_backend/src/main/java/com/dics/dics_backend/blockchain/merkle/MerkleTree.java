package com.dics.dics_backend.blockchain.merkle;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Binary Merkle Tree implementation for batch integrity verification.
 * 
 * Features:
 * - Builds a complete binary tree from leaf hashes
 * - Generates Merkle proofs for each leaf
 * - Validates proofs against root hash
 */
public class MerkleTree {

    private static final Logger logger = LoggerFactory.getLogger(MerkleTree.class);
    private static final String HASH_ALGORITHM = "SHA-256";

    private MerkleNode root;
    private List<MerkleNode> leaves;
    private List<MerkleProof> proofs;
    private String rootHash;

    public MerkleTree(List<String> leafHashes) {
        if (leafHashes == null || leafHashes.isEmpty()) {
            throw new IllegalArgumentException("Leaf hashes cannot be empty");
        }
        this.leaves = new ArrayList<>();
        this.proofs = new ArrayList<>();
        buildTree(leafHashes);
    }

    /**
     * Build the Merkle tree from leaf hashes.
     * Pads to even number if needed.
     */
    private void buildTree(List<String> leafHashes) {
        // Create leaf nodes
        List<MerkleNode> currentLevel = new ArrayList<>();
        for (int i = 0; i < leafHashes.size(); i++) {
            MerkleNode leaf = MerkleNode.builder()
                    .hash(leafHashes.get(i))
                    .isLeaf(true)
                    .level(0)
                    .index(i)
                    .build();
            currentLevel.add(leaf);
            leaves.add(leaf);
        }

        // Pad to even number if needed
        if (currentLevel.size() % 2 != 0) {
            MerkleNode padding = MerkleNode.builder()
                    .hash(sha256("")) // Hash of empty string for padding
                    .isLeaf(true)
                    .level(0)
                    .index(currentLevel.size())
                    .build();
            currentLevel.add(padding);
            leaves.add(padding);
        }

        int level = 0;
        // Build tree level by level
        while (currentLevel.size() > 1) {
            level++;
            List<MerkleNode> nextLevel = new ArrayList<>();

            for (int i = 0; i < currentLevel.size(); i += 2) {
                MerkleNode left = currentLevel.get(i);
                MerkleNode right = currentLevel.get(i + 1);

                String combinedHash = combineHashes(left.getHash(), right.getHash());
                MerkleNode parent = MerkleNode.builder()
                        .hash(combinedHash)
                        .left(left)
                        .right(right)
                        .isLeaf(false)
                        .level(level)
                        .index(i / 2)
                        .build();

                left.setParent(parent);
                right.setParent(parent);
                nextLevel.add(parent);
            }

            // Pad to even if needed
            if (nextLevel.size() > 1 && nextLevel.size() % 2 != 0) {
                MerkleNode last = nextLevel.get(nextLevel.size() - 1);
                MerkleNode padding = MerkleNode.builder()
                        .hash(last.getHash()) // Duplicate last node
                        .isLeaf(false)
                        .level(level)
                        .index(nextLevel.size())
                        .build();
                nextLevel.add(padding);
            }

            currentLevel = nextLevel;
        }

        this.root = currentLevel.get(0);
        this.rootHash = root.getHash();
        
        // Generate proofs for all leaves
        generateProofs();
        
        logger.info("Merkle tree built: {} leaves, root hash: {}", leaves.size(), rootHash);
    }

    /**
     * Combine two hashes to form parent hash.
     */
    private String combineHashes(String leftHash, String rightHash) {
        String combined = leftHash + rightHash;
        return sha256(combined);
    }

    /**
     * Generate Merkle proofs for all leaf nodes.
     */
    private void generateProofs() {
        for (MerkleNode leaf : leaves) {
            MerkleProof proof = generateProof(leaf);
            proofs.add(proof);
        }
    }

    /**
     * Generate Merkle proof for a specific leaf node.
     */
    private MerkleProof generateProof(MerkleNode leaf) {
        MerkleProof proof = new MerkleProof(leaf.getHash(), leaf.getIndex());
        proof.setRootHash(rootHash);

        MerkleNode current = leaf;
        while (current.getParent() != null) {
            MerkleNode parent = current.getParent();
            MerkleNode sibling = (current == parent.getLeft()) ? parent.getRight() : parent.getLeft();

            if (sibling != null) {
                proof.addSibling(sibling.getHash(), current == parent.getLeft());
            }

            current = parent;
        }

        return proof;
    }

    /**
     * Validate a Merkle proof.
     */
    public static boolean validateProof(MerkleProof proof) {
        if (proof == null || proof.getSiblingHashes() == null || proof.getSiblingHashes().isEmpty()) {
            return false;
        }

        String currentHash = proof.getLeafHash();
        List<String> siblings = proof.getSiblingHashes();
        List<Boolean> isLeft = proof.getIsLeftSibling();

        for (int i = 0; i < siblings.size(); i++) {
            String siblingHash = siblings.get(i);
            if (isLeft.get(i)) {
                // Sibling is on the left, current is on the right
                currentHash = sha256(siblingHash + currentHash);
            } else {
                // Sibling is on the right, current is on the left
                currentHash = sha256(currentHash + siblingHash);
            }
        }

        return currentHash.equals(proof.getRootHash());
    }

    /**
     * Compute SHA-256 hash of a string.
     */
    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(hashBytes);
        } catch (Exception e) {
            throw new RuntimeException("Error computing SHA-256 hash", e);
        }
    }

    /**
     * Convert byte array to hexadecimal string.
     */
    private static String bytesToHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }

    // Getters
    public String getRootHash() {
        return rootHash;
    }

    public MerkleNode getRoot() {
        return root;
    }

    public List<MerkleNode> getLeaves() {
        return leaves;
    }

    public List<MerkleProof> getProofs() {
        return proofs;
    }

    public MerkleProof getProofForLeaf(int leafIndex) {
        if (leafIndex < 0 || leafIndex >= proofs.size()) {
            return null;
        }
        return proofs.get(leafIndex);
    }
}

