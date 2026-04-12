import { apiClient } from './client';
import type { BlockchainBlock } from '../types';

export const blockchainApi = {
  // Test endpoint
  test: async (): Promise<string> => {
    const response = await apiClient.get<string>('/api/blockchain/test');
    return response.data;
  },

  // Submit payload
  submit: async (payload: Record<string, any>): Promise<{ canonical: string; hash: string }> => {
    const response = await apiClient.post<{ canonical: string; hash: string }>(
      '/api/blockchain/submit',
      payload
    );
    return response.data;
  },

  // Submit device
  submitDevice: async (device: Record<string, any>): Promise<BlockchainBlock> => {
    const response = await apiClient.post<BlockchainBlock>(
      '/api/blockchain/submit-device',
      device
    );
    return response.data;
  },

  // Verify chain
  verify: async (): Promise<{ status: string; message: string }> => {
    const response = await apiClient.get<{ status: string; message: string }>(
      '/api/blockchain/verify'
    );
    return response.data;
  },
};

