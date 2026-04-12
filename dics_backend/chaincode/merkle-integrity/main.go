package main

import (
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"log"
	"time"

	"github.com/hyperledger/fabric-contract-api-go/contractapi"
)

// MerkleIntegrityContract provides functions for managing Merkle roots and metadata on blockchain
type MerkleIntegrityContract struct {
	contractapi.Contract
}

// MerkleRootRecord represents a Merkle root stored on the blockchain
type MerkleRootRecord struct {
	BatchID      string    `json:"batchId"`
	MerkleRoot   string    `json:"merkleRoot"`
	Timestamp    string    `json:"timestamp"`
	SegmentCount int       `json:"segmentCount"`
	CreatedAt    time.Time `json:"createdAt"`
	TxID         string    `json:"txId"`
}

// MetadataRecord represents device/video metadata stored on the blockchain
type MetadataRecord struct {
	Key           string    `json:"key"`           // Composite key (cameraId_timestamp_timestamp)
	CameraID      string    `json:"cameraId"`
	SegmentStart  string    `json:"segmentStart"`
	SegmentEnd    string    `json:"segmentEnd"`
	Hash          string    `json:"hash"`          // Canonical metadata hash
	ProducerID    string    `json:"producerId"`
	Metadata      string    `json:"metadata"`      // Full metadata JSON (optional)
	Timestamp     string    `json:"timestamp"`
	CreatedAt     time.Time `json:"createdAt"`
	TxID          string    `json:"txId"`
}

// MerkleProof represents a Merkle proof for verification
type MerkleProof struct {
	LeafHash      string   `json:"leafHash"`
	SiblingHashes []string `json:"siblingHashes"`
	IsLeftSibling []bool   `json:"isLeftSibling"`
	RootHash      string   `json:"rootHash"`
}

// StoreMerkleRoot stores a Merkle root on the blockchain
// Args: batchId, merkleRoot, timestamp, segmentCount
func (s *MerkleIntegrityContract) StoreMerkleRoot(ctx contractapi.TransactionContextInterface, batchId string, merkleRoot string, timestamp string, segmentCount string) error {
	if batchId == "" || merkleRoot == "" || timestamp == "" || segmentCount == "" {
		return fmt.Errorf("all parameters are required: batchId, merkleRoot, timestamp, segmentCount")
	}

	// Validate Merkle root format (should be 64 hex characters for SHA-256)
	if len(merkleRoot) != 64 {
		return fmt.Errorf("invalid merkle root format. Expected 64 hex characters (SHA-256)")
	}

	// Parse segment count
	var segCount int
	_, err := fmt.Sscanf(segmentCount, "%d", &segCount)
	if err != nil {
		return fmt.Errorf("invalid segment count: %v", err)
	}

	// Create record
	record := MerkleRootRecord{
		BatchID:      batchId,
		MerkleRoot:   merkleRoot,
		Timestamp:    timestamp,
		SegmentCount: segCount,
		CreatedAt:    time.Now(),
		TxID:         ctx.GetStub().GetTxID(),
	}

	// Serialize to JSON
	recordJSON, err := json.Marshal(record)
	if err != nil {
		return fmt.Errorf("failed to marshal record: %v", err)
	}

	// Store in world state
	err = ctx.GetStub().PutState(batchId, recordJSON)
	if err != nil {
		return fmt.Errorf("failed to put state: %v", err)
	}

	log.Printf("Stored Merkle root: batchId=%s, root=%s, txId=%s", batchId, merkleRoot, record.TxID)
	return nil
}

// StoreMetadata stores device/video metadata on the blockchain
// Args: key, cameraId, segmentStart, segmentEnd, hash, producerId, metadata (optional JSON)
func (s *MerkleIntegrityContract) StoreMetadata(ctx contractapi.TransactionContextInterface, key string, cameraId string, segmentStart string, segmentEnd string, hash string, producerId string, metadata string) error {
	if key == "" || cameraId == "" || hash == "" {
		return fmt.Errorf("key, cameraId, and hash are required")
	}

	// Validate hash format
	if len(hash) != 64 {
		return fmt.Errorf("invalid hash format. Expected 64 hex characters (SHA-256)")
	}

	// Create record
	record := MetadataRecord{
		Key:          key,
		CameraID:     cameraId,
		SegmentStart: segmentStart,
		SegmentEnd:   segmentEnd,
		Hash:         hash,
		ProducerID:   producerId,
		Metadata:     metadata, // Optional full metadata JSON
		Timestamp:    time.Now().Format(time.RFC3339),
		CreatedAt:    time.Now(),
		TxID:         ctx.GetStub().GetTxID(),
	}

	// Serialize to JSON
	recordJSON, err := json.Marshal(record)
	if err != nil {
		return fmt.Errorf("failed to marshal metadata record: %v", err)
	}

	// Store in world state
	err = ctx.GetStub().PutState(key, recordJSON)
	if err != nil {
		return fmt.Errorf("failed to put state: %v", err)
	}

	log.Printf("Stored metadata: key=%s, cameraId=%s, hash=%s, txId=%s", key, cameraId, hash, record.TxID)
	return nil
}

// GetMerkleRoot retrieves a Merkle root from the blockchain
// Args: batchId
func (s *MerkleIntegrityContract) GetMerkleRoot(ctx contractapi.TransactionContextInterface, batchId string) (string, error) {
	if batchId == "" {
		return "", fmt.Errorf("batchId is required")
	}

	recordJSON, err := ctx.GetStub().GetState(batchId)
	if err != nil {
		return "", fmt.Errorf("failed to get state: %v", err)
	}

	if recordJSON == nil {
		return "", fmt.Errorf("merkle root not found for batchId: %s", batchId)
	}

	var record MerkleRootRecord
	err = json.Unmarshal(recordJSON, &record)
	if err != nil {
		return "", fmt.Errorf("failed to unmarshal record: %v", err)
	}

	return record.MerkleRoot, nil
}

// GetMetadata retrieves metadata from the blockchain
// Args: key
func (s *MerkleIntegrityContract) GetMetadata(ctx contractapi.TransactionContextInterface, key string) (*MetadataRecord, error) {
	if key == "" {
		return nil, fmt.Errorf("key is required")
	}

	recordJSON, err := ctx.GetStub().GetState(key)
	if err != nil {
		return nil, fmt.Errorf("failed to get state: %v", err)
	}

	if recordJSON == nil {
		return nil, fmt.Errorf("metadata not found for key: %s", key)
	}

	var record MetadataRecord
	err = json.Unmarshal(recordJSON, &record)
	if err != nil {
		return nil, fmt.Errorf("failed to unmarshal record: %v", err)
	}

	return &record, nil
}

// GetMetadataHash retrieves just the hash from metadata record
// Args: key
func (s *MerkleIntegrityContract) GetMetadataHash(ctx contractapi.TransactionContextInterface, key string) (string, error) {
	record, err := s.GetMetadata(ctx, key)
	if err != nil {
		return "", err
	}
	return record.Hash, nil
}

// GetMerkleRootRecord retrieves the full Merkle root record
// Args: batchId
func (s *MerkleIntegrityContract) GetMerkleRootRecord(ctx contractapi.TransactionContextInterface, batchId string) (*MerkleRootRecord, error) {
	if batchId == "" {
		return nil, fmt.Errorf("batchId is required")
	}

	recordJSON, err := ctx.GetStub().GetState(batchId)
	if err != nil {
		return nil, fmt.Errorf("failed to get state: %v", err)
	}

	if recordJSON == nil {
		return nil, fmt.Errorf("merkle root not found for batchId: %s", batchId)
	}

	var record MerkleRootRecord
	err = json.Unmarshal(recordJSON, &record)
	if err != nil {
		return nil, fmt.Errorf("failed to unmarshal record: %v", err)
	}

	return &record, nil
}

// VerifyMerkleProof verifies a Merkle proof against the stored root
// Args: batchId, leafHash, merkleProofJson
func (s *MerkleIntegrityContract) VerifyMerkleProof(ctx contractapi.TransactionContextInterface, batchId string, leafHash string, merkleProofJson string) (bool, error) {
	if batchId == "" || leafHash == "" || merkleProofJson == "" {
		return false, fmt.Errorf("all parameters are required: batchId, leafHash, merkleProofJson")
	}

	// Get stored Merkle root
	record, err := s.GetMerkleRootRecord(ctx, batchId)
	if err != nil {
		return false, fmt.Errorf("failed to get merkle root: %v", err)
	}

	// Parse Merkle proof
	var proof MerkleProof
	err = json.Unmarshal([]byte(merkleProofJson), &proof)
	if err != nil {
		return false, fmt.Errorf("failed to parse merkle proof: %v", err)
	}

	// Verify proof
	isValid := verifyMerkleProof(leafHash, proof, record.MerkleRoot)

	log.Printf("Merkle proof verification: batchId=%s, isValid=%v", batchId, isValid)
	return isValid, nil
}

// verifyMerkleProof validates a Merkle proof
func verifyMerkleProof(leafHash string, proof MerkleProof, storedRoot string) bool {
	if len(proof.SiblingHashes) != len(proof.IsLeftSibling) {
		return false
	}

	currentHash := leafHash

	for i := 0; i < len(proof.SiblingHashes); i++ {
		siblingHash := proof.SiblingHashes[i]
		isLeft := proof.IsLeftSibling[i]

		var combined string
		if isLeft {
			// Sibling is on the left, current is on the right
			combined = siblingHash + currentHash
		} else {
			// Sibling is on the right, current is on the left
			combined = currentHash + siblingHash
		}

		// Compute SHA-256 of combined hash
		hash := sha256.Sum256([]byte(combined))
		currentHash = hex.EncodeToString(hash[:])
	}

	return currentHash == storedRoot
}

// QueryAllMerkleRoots queries all Merkle roots (for admin/debugging)
func (s *MerkleIntegrityContract) QueryAllMerkleRoots(ctx contractapi.TransactionContextInterface) ([]*MerkleRootRecord, error) {
	resultsIterator, err := ctx.GetStub().GetStateByRange("", "")
	if err != nil {
		return nil, fmt.Errorf("failed to get state by range: %v", err)
	}
	defer resultsIterator.Close()

	var records []*MerkleRootRecord
	for resultsIterator.HasNext() {
		queryResponse, err := resultsIterator.Next()
		if err != nil {
			return nil, fmt.Errorf("failed to get next result: %v", err)
		}

		var record MerkleRootRecord
		err = json.Unmarshal(queryResponse.Value, &record)
		if err != nil {
			continue // Skip invalid records
		}

		records = append(records, &record)
	}

	return records, nil
}

func main() {
	merkleIntegrityContract, err := contractapi.NewChaincode(&MerkleIntegrityContract{})
	if err != nil {
		log.Panicf("Error creating merkle-integrity chaincode: %v", err)
	}

	if err := merkleIntegrityContract.Start(); err != nil {
		log.Panicf("Error starting merkle-integrity chaincode: %v", err)
	}
}

