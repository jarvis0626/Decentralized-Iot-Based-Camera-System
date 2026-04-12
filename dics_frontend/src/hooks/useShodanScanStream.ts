import { useEffect, useRef, useState } from 'react';
import type { ScanJobStatus, ShodanDeviceRecord } from '../types';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090';

type ScanSocketEvent =
  | { type: 'job_started'; job_id: string; cidr: string; query?: string }
  | { type: 'device_found'; job_id: string; device: ShodanDeviceRecord }
  | { type: 'job_progress'; job_id: string; scanned: number; total_found: number; processed: number }
  | { type: 'job_finished'; job_id: string; total_found: number; processed: number };

export function useShodanScanStream() {
  const [connected, setConnected] = useState(false);
  const [devices, setDevices] = useState<ShodanDeviceRecord[]>([]);
  const [jobs, setJobs] = useState<Record<string, ScanJobStatus>>({});
  const wsRef = useRef<WebSocket | null>(null);

  useEffect(() => {
    const ws = new WebSocket(`${API_BASE_URL.replace(/^http/, 'ws')}/ws/scan`);
    wsRef.current = ws;

    ws.onopen = () => setConnected(true);
    ws.onclose = () => setConnected(false);
    ws.onerror = () => setConnected(false);
    ws.onmessage = (event) => {
      try {
        const payload: ScanSocketEvent = JSON.parse(event.data);
        handleEvent(payload);
      } catch (err) {
        console.warn('Invalid WS message', err);
      }
    };

    return () => {
      ws.close();
    };
  }, []);

  const handleEvent = (event: ScanSocketEvent) => {
    if (event.type === 'device_found') {
      const deviceWithJob = { ...event.device, job_id: event.job_id };
      setDevices((prev) => {
        const exists = prev.find((d) => d.ip === event.device.ip);
        if (exists) {
          return prev.map((d) => (d.ip === event.device.ip ? { ...d, ...deviceWithJob } : d));
        }
        return [...prev, deviceWithJob];
      });
    } else if (event.type === 'job_started') {
      setJobs((prev) => ({
        ...prev,
        [event.job_id]: {
          job_id: event.job_id,
          status: 'running',
          total_found: 0,
          processed: 0,
          cidr: event.cidr,
          query: event.query,
        },
      }));
    } else if (event.type === 'job_progress') {
      setJobs((prev) => {
        const existing = prev[event.job_id] || {
          job_id: event.job_id,
          status: 'running',
          total_found: 0,
          processed: 0,
          cidr: '',
        };
        return {
          ...prev,
          [event.job_id]: {
            ...existing,
            total_found: event.total_found,
            processed: event.processed,
          },
        };
      });
    } else if (event.type === 'job_finished') {
      setJobs((prev) => {
        const existing = prev[event.job_id] || {
          job_id: event.job_id,
          status: 'finished',
          total_found: event.total_found,
          processed: event.processed,
          cidr: '',
        };
        return {
          ...prev,
          [event.job_id]: {
            ...existing,
            status: 'finished',
            total_found: event.total_found,
            processed: event.processed,
          },
        };
      });
    }
  };

  return { connected, devices, jobs };
}

