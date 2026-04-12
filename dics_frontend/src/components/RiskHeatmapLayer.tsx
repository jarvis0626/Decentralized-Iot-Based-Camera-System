import { useEffect, useRef } from 'react';

interface RiskHeatmapLayerProps {
  map: any; // Mapbox map instance
  devices: Array<{
    geoLat: number;
    geoLon: number;
    riskScore: number;
  }>;
  enabled: boolean;
}

export function RiskHeatmapLayer({ map, devices, enabled }: RiskHeatmapLayerProps) {
  const layerAddedRef = useRef(false);

  useEffect(() => {
    if (!map || !map.isStyleLoaded() || !enabled) {
      // Remove layer if disabled
      if (layerAddedRef.current && map) {
        try {
          if (map.getLayer('risk-heatmap')) {
            map.removeLayer('risk-heatmap');
          }
          if (map.getSource('risk-heatmap-data')) {
            map.removeSource('risk-heatmap-data');
          }
        } catch (e) {
          console.warn('Error removing heatmap layer:', e);
        }
        layerAddedRef.current = false;
      }
      return;
    }

    // Prepare heatmap data
    const heatmapData = {
      type: 'FeatureCollection' as const,
      features: devices
        .filter((d) => d.geoLat != null && d.geoLon != null && d.riskScore != null)
        .map((device) => ({
          type: 'Feature' as const,
          geometry: {
            type: 'Point' as const,
            coordinates: [device.geoLon, device.geoLat] as [number, number],
          },
          properties: {
            riskScore: device.riskScore || 0,
          },
        })),
    };

    // Remove existing layer if present
    if (layerAddedRef.current) {
      try {
        if (map.getLayer('risk-heatmap')) {
          map.removeLayer('risk-heatmap');
        }
        if (map.getSource('risk-heatmap-data')) {
          map.removeSource('risk-heatmap-data');
        }
      } catch (e) {
        console.warn('Error removing existing heatmap:', e);
      }
    }

    // Add heatmap source
    try {
      map.addSource('risk-heatmap-data', {
        type: 'geojson',
        data: heatmapData,
      });

      // Add heatmap layer
      map.addLayer({
        id: 'risk-heatmap',
        type: 'heatmap',
        source: 'risk-heatmap-data',
        maxzoom: 9,
        paint: {
          'heatmap-weight': [
            'interpolate',
            ['linear'],
            ['get', 'riskScore'],
            0, 0,
            25, 0.2,
            50, 0.5,
            75, 1.0,
            100, 1.5,
          ],
          'heatmap-intensity': [
            'interpolate',
            ['linear'],
            ['zoom'],
            0, 1,
            5, 2,
            9, 3,
          ],
          'heatmap-color': [
            'interpolate',
            ['linear'],
            ['heatmap-density'],
            0, 'rgba(16, 185, 129, 0)', // Green (low risk)
            0.2, 'rgba(16, 185, 129, 0.3)',
            0.4, 'rgba(245, 158, 11, 0.5)', // Yellow (medium risk)
            0.6, 'rgba(245, 158, 11, 0.7)',
            0.8, 'rgba(239, 68, 68, 0.8)', // Red (high risk)
            1, 'rgba(239, 68, 68, 1)',
          ],
          'heatmap-radius': [
            'interpolate',
            ['linear'],
            ['zoom'],
            0, 5,
            5, 15,
            9, 25,
          ],
          'heatmap-opacity': 0.7,
        },
      });

      layerAddedRef.current = true;
    } catch (e) {
      console.error('Error adding heatmap layer:', e);
    }

    return () => {
      if (layerAddedRef.current && map) {
        try {
          if (map.getLayer('risk-heatmap')) {
            map.removeLayer('risk-heatmap');
          }
          if (map.getSource('risk-heatmap-data')) {
            map.removeSource('risk-heatmap-data');
          }
        } catch (e) {
          console.warn('Error cleaning up heatmap:', e);
        }
        layerAddedRef.current = false;
      }
    };
  }, [map, devices, enabled]);

  return null; // This component doesn't render anything
}
