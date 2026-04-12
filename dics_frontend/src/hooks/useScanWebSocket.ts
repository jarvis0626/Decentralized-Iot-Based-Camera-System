import { useEffect, useState, useRef } from 'react';
import type { Device } from '../types';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090';

interface ScanEvent {
  type: 'device_found' | 'device_updated' | 'job_completed' | 'scan_progress' | 'alert_high_risk';
  timestamp: string;
  source?: string;
  device?: {
    id: number;
    ip: string;
    lat?: number;
    lon?: number;
    vendor?: string;
    model?: string;
    risk_score?: number;
    risk_level?: string;
    country?: string;
    ports?: number[];
    product?: string;
    cpe?: string;
    vulns?: string[];
    location?: { lat: number; lon: number };
  };
  job?: {
    job_id: string;
    status: string;
    scanned_count: number;
    open_found: number;
  };
}

export function useScanWebSocket() {
  const [devices, setDevices] = useState<Device[]>([]);
  const [connected, setConnected] = useState(false);
  const stompClientRef = useRef<any>(null);

  useEffect(() => {
    Promise.all([
      import('sockjs-client'),
      import('stompjs')
    ]).then(([sockjsModule, stompModule]) => {
      const SockJS = sockjsModule.default;
      const Stomp = stompModule.default;

      const socket = new SockJS(`${API_BASE_URL}/ws`);
      const stompClient = Stomp.over(socket);
      stompClient.debug = () => {}; // Disable debug logging

      stompClient.connect(
        {},
        () => {
          console.log('Connected to scan WebSocket');
          setConnected(true);

          // Subscribe to scan events
          stompClient.subscribe('/topic/scans', (message) => {
            const event: ScanEvent = JSON.parse(message.body);
            handleScanEvent(event);
          });
        },
        (error) => {
          console.error('WebSocket connection error:', error);
          setConnected(false);
        }
      );

      stompClientRef.current = stompClient;
    }).catch((err) => {
      console.warn('WebSocket libraries not available. Install: npm install sockjs-client stompjs', err);
    });

    return () => {
      if (stompClientRef.current) {
        stompClientRef.current.disconnect();
      }
    };
  }, []);

  const handleScanEvent = (event: ScanEvent) => {
    if (event.type === 'device_found' && event.device) {
      const device: Device = {
        id: event.device.id,
        ip: event.device.ip,
        vendor: event.device.vendor,
        model: event.device.model || event.device.product,
        riskScore: event.device.risk_score,
        riskLevel: event.device.risk_level as any,
        geoLat: event.device.lat || event.device.location?.lat,
        geoLon: event.device.lon || event.device.location?.lon,
        firstSeen: event.timestamp,
        lastSeen: event.timestamp,
        source: event.source || 'scan',
        ports: event.device.ports?.map(p => ({ port: p })) || [],
        cveIds: event.device.vulns || [],
      };

      setDevices((prev) => {
        // Avoid duplicates
        const exists = prev.find(d => d.id === device.id || d.ip === device.ip);
        if (exists) {
          return prev.map(d => d.id === device.id || d.ip === device.ip ? device : d);
        }
        return [...prev, device];
      });
    } else if (event.type === 'device_updated' && event.device) {
      setDevices((prev) =>
        prev.map((d) =>
          d.id === event.device!.id ? { ...d, ...event.device } : d
        )
      );
    }
  };

  return { devices, connected };
}
