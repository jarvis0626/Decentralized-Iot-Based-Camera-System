import { apiClient } from './client';
import type { Cve } from '../types';

export const cveApi = {
  getByDevice: async (deviceId: number): Promise<Cve[]> => {
    const response = await apiClient.get<Cve[]>(`/api/cve/${deviceId}`);
    return response.data;
  },
};

