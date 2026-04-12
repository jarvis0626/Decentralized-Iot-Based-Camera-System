import { apiClient } from './client';

export interface MetadataSubmitRequest {
  camera_id: string;
  dvr_id?: string;
  segment_start: string;
  segment_end: string;
  file_name?: string;
  file_size_bytes?: number;
  firmware_version?: string;
  edge_id?: string;
  location?: { lat: number; lon: number };
}

export interface MetadataSubmitResponse {
  success: boolean;
  tx_id?: string;
  hash?: string;
  stored_at?: string;
  error?: string;
}

export interface MetadataVerifyRequest {
  camera_id?: string;
  segment_start?: string;
  segment_end?: string;
  metadata?: Record<string, any>;
}

export interface MetadataVerifyResponse {
  match: boolean;
  computed_hash?: string;
  stored_hash?: string;
  tx_id?: string;
  differences?: string;
}

export const metadataApi = {
  /**
   * Submit video metadata for hashing and blockchain anchoring.
   */
  submit: async (request: MetadataSubmitRequest): Promise<MetadataSubmitResponse> => {
    const response = await apiClient.post<MetadataSubmitResponse>('/api/metadata/submit', request);
    return response.data;
  },

  /**
   * Verify metadata integrity.
   */
  verify: async (request: MetadataVerifyRequest): Promise<MetadataVerifyResponse> => {
    const response = await apiClient.post<MetadataVerifyResponse>('/api/metadata/verify', request);
    return response.data;
  },
};

