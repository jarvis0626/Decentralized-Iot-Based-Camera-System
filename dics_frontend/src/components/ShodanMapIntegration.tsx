import { useEffect, useRef, useState } from 'react';
import type { ShodanDeviceRecord } from '../types';
import { apiClient } from '../api/client';

interface Props {
  devices: ShodanDeviceRecord[];
  onSelect?: (device: ShodanDeviceRecord) => void;
  height?: string;
}

export function ShodanMapIntegration({ devices, onSelect, height = '420px' }: Props) {
  const mapContainer = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<any>(null);
  const markersRef = useRef<any[]>([]);
  const [token, setToken] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiClient
      .get('/api/config')
      .then((res) => setToken(res.data.mapbox_token))
      .catch(() => setError('Mapbox token missing'));
  }, []);

  useEffect(() => {
    if (!token || !mapContainer.current || mapRef.current) return;
    import('mapbox-gl')
      .then((mapboxModule) => {
        const mapboxgl = mapboxModule.default;
        mapboxgl.accessToken = token;
        mapRef.current = new mapboxgl.Map({
          container: mapContainer.current!,
          style: 'mapbox://styles/mapbox/dark-v11',
          center: [0, 10],
          zoom: 1.5,
        });
      })
      .catch((err) => setError(err.message));

    return () => {
      if (mapRef.current) {
        mapRef.current.remove();
        mapRef.current = null;
      }
    };
  }, [token]);

  useEffect(() => {
    if (!mapRef.current) return;
    markersRef.current.forEach((m) => m.remove());
    markersRef.current = [];

    import('mapbox-gl').then((mapboxModule) => {
      const mapboxgl = mapboxModule.default;
      devices
        .filter((d) => d.lat != null && d.lon != null)
        .forEach((d) => {
          const color = d.source === 'shodan' ? '#2563eb' : '#f59e0b';
          const marker = new mapboxgl.Marker({ color })
            .setLngLat([d.lon!, d.lat!])
            .setPopup(
              new mapboxgl.Popup({ offset: 10 }).setHTML(`
                <div style="font-size:12px">
                  <div><strong>${d.ip}</strong></div>
                  <div>${d.vendor || ''} ${d.model || ''}</div>
                  <div>Ports: ${(d.ports || []).join(', ')}</div>
                  <div>Threat: ${((d.threat_score || 0) * 100).toFixed(1)}</div>
                </div>
              `)
            )
            .addTo(mapRef.current);

          marker.getElement().addEventListener('click', () => {
            onSelect?.(d);
          });
          markersRef.current.push(marker);
        });
    });
  }, [devices, onSelect]);

  if (error) {
    return (
      <div className="text-red-400 bg-dark-surface border border-dark-border rounded p-3">
        Map failed: {error}
      </div>
    );
  }

  return (
    <div
      ref={mapContainer}
      style={{ width: '100%', height, borderRadius: '12px', overflow: 'hidden', border: '1px solid #334155' }}
    />
  );
}

