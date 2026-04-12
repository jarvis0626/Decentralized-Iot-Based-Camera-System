import { apiClient } from './client';
import type { Device } from '../types';

export const deviceApi = {
  // Get all devices
  getAll: async (): Promise<Device[]> => {
    const response = await apiClient.get<Device[]>('/api/devices');
    return response.data;
  },

  // Get device by ID
  getById: async (id: number): Promise<Device> => {
    const response = await apiClient.get<Device>(`/api/devices/${id}`);
    return response.data;
  },

  // Manual discovery
  discoverManual: async (target: string): Promise<Device[]> => {
    const response = await apiClient.post<Device[]>(
      '/api/devices/discover/manual',
      null,
      { params: { target } }
    );
    return response.data;
  },

  // Auto discovery
  discoverAuto: async (): Promise<Device[]> => {
    const response = await apiClient.post<Device[]>('/api/devices/discover/auto');
    return response.data;
  },

  // Trigger scan for IP
  triggerScan: async (ip: string): Promise<string> => {
    const response = await apiClient.post<string>(
      '/api/devices/scan',
      null,
      { params: { ip } }
    );
    return response.data;
  },

  // Approve device
  approve: async (id: number): Promise<Device> => {
    const response = await apiClient.put<Device>(`/api/devices/${id}/approve`);
    return response.data;
  },

  // Reject device
  reject: async (id: number): Promise<Device> => {
    const response = await apiClient.put<Device>(`/api/devices/${id}/reject`);
    return response.data;
  },

  // Get device snapshot (returns blob URL)
  getSnapshot: async (id: number): Promise<string> => {
    const response = await apiClient.get(`/api/devices/${id}/snapshot`, {
      responseType: 'blob',
    });
    return URL.createObjectURL(response.data);
  },

  // ONVIF discovery
  onvifDiscover: async (): Promise<Device[]> => {
    const response = await apiClient.post<Device[]>('/api/devices/onvif/discover');
    return response.data;
  },

  // ONVIF probe
  onvifProbe: async (
    xaddr: string,
    user?: string,
    pass?: string
  ): Promise<Device> => {
    const response = await apiClient.post<Device>(
      '/api/devices/onvif/probe',
      null,
      { params: { xaddr, user, pass } }
    );
    return response.data;
  },

  // Nmap scan for device
  scanNmap: async (id: number): Promise<Device> => {
    const response = await apiClient.post<Device>(`/api/devices/${id}/scan-nmap`);
    return response.data;
  },
};

