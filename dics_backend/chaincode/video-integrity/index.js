/*
 * Hyperledger Fabric Chaincode for Video Integrity Verification
 * Chaincode Name: video-integrity
 * Language: Node.js
 * 
 * This chaincode stores and retrieves video segment hash metadata on the blockchain.
 */

'use strict';

const { Contract } = require('fabric-contract-api');

class VideoIntegrityContract extends Contract {

    /**
     * Initialize the chaincode (optional)
     */
    async Init(ctx) {
        console.info('Video Integrity Chaincode initialized');
        return { status: 'success', message: 'Video Integrity Chaincode initialized' };
    }

    /**
     * Submit a video hash to the blockchain.
     * 
     * @param {Context} ctx - Transaction context
     * @param {string} cameraId - Camera identifier
     * @param {string} segmentStart - Segment start timestamp (ISO format)
     * @param {string} segmentEnd - Segment end timestamp (ISO format)
     * @param {string} hash - SHA-256 hash of canonical metadata
     * @param {string} producerId - Producer identifier (e.g., "DICS_Backend")
     * @returns {Object} Transaction result with transaction ID
     */
    async submitHash(ctx, cameraId, segmentStart, segmentEnd, hash, producerId) {
        console.info('submitHash called with:', { cameraId, segmentStart, segmentEnd, hash, producerId });

        // Validate inputs
        if (!cameraId || !segmentStart || !segmentEnd || !hash || !producerId) {
            throw new Error('All parameters are required: cameraId, segmentStart, segmentEnd, hash, producerId');
        }

        // Validate hash format (should be 64 hex characters for SHA-256)
        if (!/^[a-f0-9]{64}$/i.test(hash)) {
            throw new Error('Invalid hash format. Expected SHA-256 (64 hex characters)');
        }

        // Create composite key: cameraId + segmentStart + segmentEnd
        const compositeKey = ctx.stub.createCompositeKey('videoHash', [cameraId, segmentStart, segmentEnd]);

        // Get current timestamp
        const timestamp = new Date().toISOString();
        const txId = ctx.stub.getTxID();
        const blockNumber = ctx.stub.getBlockHeight();

        // Create hash record
        const hashRecord = {
            cameraId: cameraId,
            segmentStart: segmentStart,
            segmentEnd: segmentEnd,
            hash: hash,
            producerId: producerId,
            timestamp: timestamp,
            txId: txId,
            blockNumber: blockNumber.toString()
        };

        // Store in world state
        await ctx.stub.putState(compositeKey, Buffer.from(JSON.stringify(hashRecord)));

        // Also store by transaction ID for easy lookup
        const txKey = ctx.stub.createCompositeKey('txHash', [txId]);
        await ctx.stub.putState(txKey, Buffer.from(JSON.stringify({
            compositeKey: compositeKey,
            ...hashRecord
        })));

        console.info('Hash submitted successfully. TX ID:', txId);

        return {
            status: 'success',
            txId: txId,
            blockNumber: blockNumber.toString(),
            message: 'Hash submitted to blockchain successfully'
        };
    }

    /**
     * Get the latest hash for a camera and segment.
     * 
     * @param {Context} ctx - Transaction context
     * @param {string} cameraId - Camera identifier
     * @param {string} segmentStart - Segment start timestamp (ISO format)
     * @param {string} segmentEnd - Segment end timestamp (ISO format)
     * @returns {Object} Hash record or null if not found
     */
    async getLatestHash(ctx, cameraId, segmentStart, segmentEnd) {
        console.info('getLatestHash called with:', { cameraId, segmentStart, segmentEnd });

        if (!cameraId || !segmentStart || !segmentEnd) {
            throw new Error('All parameters are required: cameraId, segmentStart, segmentEnd');
        }

        // Create composite key
        const compositeKey = ctx.stub.createCompositeKey('videoHash', [cameraId, segmentStart, segmentEnd]);

        // Get from world state
        const hashRecordBytes = await ctx.stub.getState(compositeKey);

        if (!hashRecordBytes || hashRecordBytes.length === 0) {
            return {
                status: 'not_found',
                message: 'No hash found for the specified camera and segment'
            };
        }

        const hashRecord = JSON.parse(hashRecordBytes.toString());
        console.info('Hash found:', hashRecord);

        return {
            status: 'success',
            ...hashRecord
        };
    }

    /**
     * Get hash by transaction ID.
     * 
     * @param {Context} ctx - Transaction context
     * @param {string} txId - Transaction ID
     * @returns {Object} Hash record or null if not found
     */
    async getHashByTxId(ctx, txId) {
        console.info('getHashByTxId called with:', { txId });

        if (!txId) {
            throw new Error('Transaction ID is required');
        }

        const txKey = ctx.stub.createCompositeKey('txHash', [txId]);
        const hashRecordBytes = await ctx.stub.getState(txKey);

        if (!hashRecordBytes || hashRecordBytes.length === 0) {
            return {
                status: 'not_found',
                message: 'No hash found for the specified transaction ID'
            };
        }

        const hashRecord = JSON.parse(hashRecordBytes.toString());
        return {
            status: 'success',
            ...hashRecord
        };
    }

    /**
     * Query all hashes for a specific camera (within a date range, optional).
     * 
     * @param {Context} ctx - Transaction context
     * @param {string} cameraId - Camera identifier
     * @param {string} startDate - Start date (ISO format, optional)
     * @param {string} endDate - End date (ISO format, optional)
     * @returns {Array} Array of hash records
     */
    async queryHashesByCamera(ctx, cameraId, startDate, endDate) {
        console.info('queryHashesByCamera called with:', { cameraId, startDate, endDate });

        if (!cameraId) {
            throw new Error('Camera ID is required');
        }

        // Create query iterator for composite key prefix
        const iterator = await ctx.stub.getStateByPartialCompositeKey('videoHash', [cameraId]);

        const results = [];
        let result = await iterator.next();

        while (!result.done) {
            const hashRecordBytes = result.value.value;
            const hashRecord = JSON.parse(hashRecordBytes.toString());

            // Filter by date range if provided
            if (startDate && hashRecord.segmentStart < startDate) {
                result = await iterator.next();
                continue;
            }
            if (endDate && hashRecord.segmentEnd > endDate) {
                result = await iterator.next();
                continue;
            }

            results.push(hashRecord);
            result = await iterator.next();
        }

        await iterator.close();

        return {
            status: 'success',
            count: results.length,
            hashes: results
        };
    }

    /**
     * Verify hash integrity by comparing stored hash with provided hash.
     * 
     * @param {Context} ctx - Transaction context
     * @param {string} cameraId - Camera identifier
     * @param {string} segmentStart - Segment start timestamp (ISO format)
     * @param {string} segmentEnd - Segment end timestamp (ISO format)
     * @param {string} providedHash - Hash to verify against stored hash
     * @returns {Object} Verification result
     */
    async verifyHash(ctx, cameraId, segmentStart, segmentEnd, providedHash) {
        console.info('verifyHash called with:', { cameraId, segmentStart, segmentEnd, providedHash });

        // Get stored hash
        const storedHashResult = await this.getLatestHash(ctx, cameraId, segmentStart, segmentEnd);

        if (storedHashResult.status === 'not_found') {
            return {
                status: 'error',
                isValid: false,
                message: 'No stored hash found for verification'
            };
        }

        const storedHash = storedHashResult.hash;
        const isValid = storedHash === providedHash;

        return {
            status: 'success',
            isValid: isValid,
            storedHash: storedHash,
            providedHash: providedHash,
            message: isValid 
                ? 'Hash verification passed - integrity confirmed' 
                : 'Hash verification failed - possible tampering detected'
        };
    }
}

module.exports = VideoIntegrityContract;

