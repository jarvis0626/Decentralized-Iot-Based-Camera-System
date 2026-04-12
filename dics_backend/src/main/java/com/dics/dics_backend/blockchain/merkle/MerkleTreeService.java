package com.dics.dics_backend.blockchain.merkle;

import com.dics.dics_backend.blockchain.encryption.EncryptedMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Service for building Merkle trees from encrypted metadata batches.
 * 
 * Groups encrypted metadata into 3-hour batches and constructs Merkle trees.
 */
@Service
public class MerkleTreeService {

    private static final Logger logger = LoggerFactory.getLogger(MerkleTreeService.class);

    /**
     * Build a Merkle tree from a batch of encrypted metadata.
     * 
     * @param encryptedMetadataList List of encrypted metadata for the batch
     * @return MerkleTreeResult containing root hash and proofs
     */
    public MerkleTreeResult buildMerkleTree(List<EncryptedMetadata> encryptedMetadataList) {
        if (encryptedMetadataList == null || encryptedMetadataList.isEmpty()) {
            throw new IllegalArgumentException("Encrypted metadata list cannot be empty");
        }

        logger.info("Building Merkle tree for {} encrypted metadata items", encryptedMetadataList.size());

        // Compute leaf hashes: SHA256(encrypted_data + iv + tag)
        List<String> leafHashes = new ArrayList<>();
        for (EncryptedMetadata encrypted : encryptedMetadataList) {
            // Combine byte arrays
            byte[] combined = new byte[encrypted.getEncryptedData().length + 
                                     encrypted.getIv().length + 
                                     encrypted.getTag().length];
            System.arraycopy(encrypted.getEncryptedData(), 0, combined, 0, encrypted.getEncryptedData().length);
            System.arraycopy(encrypted.getIv(), 0, combined, encrypted.getEncryptedData().length, encrypted.getIv().length);
            System.arraycopy(encrypted.getTag(), 0, combined, 
                           encrypted.getEncryptedData().length + encrypted.getIv().length, 
                           encrypted.getTag().length);
            
            // Compute SHA-256 hash
            String leafHash = MerkleTree.sha256(new String(combined, java.nio.charset.StandardCharsets.UTF_8));
            leafHashes.add(leafHash);
        }

        // Build Merkle tree
        MerkleTree tree = new MerkleTree(leafHashes);
        String rootHash = tree.getRootHash();
        List<MerkleProof> proofs = tree.getProofs();

        logger.info("Merkle tree built successfully. Root hash: {}", rootHash);

        return MerkleTreeResult.builder()
                .batchId(UUID.randomUUID().toString())
                .rootHash(rootHash)
                .leafCount(encryptedMetadataList.size())
                .proofs(proofs)
                .tree(tree)
                .build();
    }

    /**
     * Validate a Merkle proof against a stored root hash.
     * 
     * @param proof Merkle proof to validate
     * @param storedRootHash Root hash stored on blockchain
     * @return true if proof is valid
     */
    public boolean validateMerkleProof(MerkleProof proof, String storedRootHash) {
        if (proof == null || storedRootHash == null) {
            return false;
        }

        // Update proof's root hash to match stored root
        proof.setRootHash(storedRootHash);
        
        boolean isValid = MerkleTree.validateProof(proof);
        logger.info("Merkle proof validation: {}", isValid ? "PASSED" : "FAILED");
        
        return isValid;
    }
}

