import { apiClient } from './client';
import type { Device } from '../types';

export const scanApi = {
  // Nmap scan
  nmapScan: async (target: string): Promise<Device[]> => {
    const response = await apiClient.get<Device[]>('/api/scan/nmap', {
      params: { target },
    });
    return response.data;
  },

  // Masscan hosts (now returns Device[] instead of string[])
  masscanHosts: async (
    cidr: string,
    ports: string = '80,443,554,8000-9000',
    rate: string = '1000'
  ): Promise<Device[]> => {
    const response = await apiClient.get<Device[]>('/api/scan/masscan/hosts', {
      params: { cidr, ports, rate },
    });
    return response.data;
  },

  // Full scan
  fullScan: async (cidr: string): Promise<Device[]> => {
    const response = await apiClient.post<Device[]>('/api/scan/full', null, {
      params: { cidr },
    });
    return response.data;
  },

  // Shodan scan - returns actual devices
  shodanScan: async (query: string, maxResults: number): Promise<Device[]> => {
    const response = await apiClient.post<Device[]>(
      '/api/scan/shodan',
      {
        query,
        max_results: maxResults,
      }
    );
    return response.data;
  },

  // Global scan - returns actual devices
  // If targets is empty, sends empty array to trigger random global IP scanning (like Shodan)
  globalScan: async (targets: string, ports: string, rate: number): Promise<Device[]> => {
    const targetList = targets.trim()
      ? targets
          .split('\n')
          .map(t => t.trim())
          .filter(t => t.length > 0)
      : []; // Empty array triggers random global IP scanning
    
    const response = await apiClient.post<Device[]>(
      '/api/scan/global',
      {
        targets: targetList,
        ports,
        rate,
      }
    );
    return response.data;
  },

  // Shodan range scan (async job)
  shodanRangeScan: async (body: {
    cidr: string;
    query?: string;
    max_results?: number;
    merge_with_global?: boolean;
    demo?: boolean;
  }): Promise<{ job_id: string; queued: boolean }> => {
    const response = await apiClient.post<{ job_id: string; queued: boolean }>('/api/scan/shodan-range', body);
    return response.data;
  },

  // Get scan job status
  getScanJob: async (jobId: string): Promise<{
    job_id: string;
    status: string;
    total_found: number;
    processed: number;
    cidr: string;
    query: string;
    merge_with_global: boolean;
    max_results: number;
    last_error?: string;
  }> => {
    const response = await apiClient.get(`/api/scan/jobs/${jobId}`);
    return response.data;
  },
};

