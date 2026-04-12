import { apiClient } from './client';

export type VideoMetadata = {
  camera_id: string;
  dvr_id?: string;
  segment_start: string;
  segment_end: string;
  file_size_bytes?: number;
  firmware_version?: string;
};

export type VerifyRequest = VideoMetadata & {
  metadata_version?: string;
};

export type VerifyResponse = {
  is_valid: boolean;
  is_tampered: boolean;
  stored_hash: string;
  computed_hash: string;
  camera_id: string;
  segment_start: string;
  segment_end: string;
  blockchain_tx_id?: string;
  blockchain_block_number?: number;
  verification_timestamp: string;
  message: string;
};

export type SubmitResponse = {
  status: string;
  hashLogId: number;
  canonicalHash: string;
  blockchainTxId?: string;
};

export const videoIntegrityApi = {
  /**
   * Submit a video segment for processing and blockchain storage
   */
  async submitSegment(data: VideoMetadata): Promise<SubmitResponse> {
    const response = await apiClient.post<SubmitResponse>(
      '/api/video-integrity/submit',
      data
    );
    return response.data;
  },

  /**
   * Verify video integrity by comparing recomputed hash with stored hash
   */
  async verifyIntegrity(data: VerifyRequest): Promise<VerifyResponse> {
    const response = await apiClient.post<VerifyResponse>(
      '/api/video-integrity/verify',
      data
    );
    return response.data;
  },
};

