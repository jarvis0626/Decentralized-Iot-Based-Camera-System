import { apiClient } from './client';
import type { CidrIntelligenceResult, CidrIntelligenceRequest } from '../types';

export const cidrIntelligenceApi = {
  /**
   * Analyze CIDR ranges for IP exposure and intelligence.
   */
  analyzeCidrRanges: async (request: CidrIntelligenceRequest): Promise<CidrIntelligenceResult> => {
    const response = await apiClient.post<CidrIntelligenceResult>(
      '/api/scan/cidr-intelligence',
      request
    );
    return response.data;
  },

  /**
   * Get status of CIDR intelligence service.
   */
  getStatus: async (): Promise<{ service: string; status: string; description: string }> => {
    const response = await apiClient.get('/api/scan/cidr-intelligence/status');
    return response.data;
  },
};

