/**
 * API client for map-related endpoints.
 * Purpose: Fetch devices for map visualization and device details with blockchain timeline.
 */

import { apiClient } from './client';
import type { Device } from '../types';

export interface MapDeviceResponse {
  type: 'FeatureCollection';
  features: Array<{
    type: 'Feature';
    geometry: {
      type: 'Point';
      coordinates: [number, number]; // [lon, lat]
    };
    properties: {
      device_id: number;
      ip: string;
      source: string;
      risk_score: number;
      cve_list: string[];
      first_seen: string | null;
      last_seen: string | null;
      vendor: string | null;
      model: string | null;
      tampered: boolean;
      tx_id?: string;
    };
  }>;
}

export interface DeviceWithTimeline {
  device: Device;
  blockchain_timeline: Array<{
    timestamp: string;
    canonical_hash: string;
    tx_id: string | null;
    blockchain_submitted_at: string | null;
    segment_start: string;
    segment_end: string;
    producer_id: string | null;
  }>;
  blockchain_status: 'pending' | 'confirmed' | 'rejected';
}

export const mapApi = {
  /**
   * GET /api/map/devices
   * Get devices as GeoJSON for map visualization.
   */
  getDevices: async (params?: {
    source?: string;
    from?: string;
    to?: string;
    min_risk?: number;
    q?: string;
    limit?: number;
  }): Promise<MapDeviceResponse> => {
    const queryParams = new URLSearchParams();
    if (params?.source) queryParams.append('source', params.source);
    if (params?.from) queryParams.append('from', params.from);
    if (params?.to) queryParams.append('to', params.to);
    if (params?.min_risk !== undefined) queryParams.append('min_risk', params.min_risk.toString());
    if (params?.q) queryParams.append('q', params.q);
    if (params?.limit) queryParams.append('limit', params.limit.toString());

    const response = await apiClient.get<MapDeviceResponse>(
      `/api/map/devices${queryParams.toString() ? '?' + queryParams.toString() : ''}`
    );
    return response.data;
  },

  /**
   * GET /api/map/device/{id}
   * Get device details with blockchain timeline.
   */
  getDevice: async (id: number): Promise<DeviceWithTimeline> => {
    const response = await apiClient.get<DeviceWithTimeline>(`/api/map/device/${id}`);
    return response.data;
  },
};

