import { apiClient } from './client';
import type { Alert, WhatsAppAlertRequest } from '../types';

export const alertApi = {
  // Get all alerts
  getAll: async (): Promise<Alert[]> => {
    const response = await apiClient.get<Alert[]>('/api/alerts');
    return response.data;
  },

  // Get alerts by device
  getByDevice: async (deviceId: number): Promise<Alert[]> => {
    const response = await apiClient.get<Alert[]>(`/api/alerts/device/${deviceId}`);
    return response.data;
  },

  // Acknowledge alert
  acknowledge: async (id: number): Promise<void> => {
    await apiClient.post(`/api/alerts/${id}/ack`);
  },

  // Send WhatsApp alert
  sendWhatsApp: async (request: WhatsAppAlertRequest): Promise<void> => {
    try {
      await apiClient.post('/api/alerts/whatsapp', request);
    } catch (error: any) {
      // If endpoint doesn't exist yet, log and show success (as per requirements)
      if (error.response?.status === 404) {
        console.log('[WhatsApp Alert] Endpoint not ready, logging success');
        return;
      }
      throw error;
    }
  },
};

