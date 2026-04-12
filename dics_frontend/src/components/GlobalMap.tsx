import { useEffect, useRef, useState, useCallback } from 'react';
import type { Device } from '../types';
import { apiClient } from '../api/client';

interface GlobalMapProps {
  devices?: Device[];
  onDeviceClick?: (device: Device) => void;
  height?: string;
  showHeatmap?: boolean;
  showClusters?: boolean;
}

export function GlobalMap({ 
  devices = [], 
  onDeviceClick, 
  height = '600px',
  showHeatmap = false,
  showClusters = true
}: GlobalMapProps) {
  const mapContainer = useRef<HTMLDivElement>(null);
  const map = useRef<any>(null);
  const markersRef = useRef<Map<number, any>>(new Map());
  const [mapLoaded, setMapLoaded] = useState(false);
  const [mapboxAvailable, setMapboxAvailable] = useState(false);
  const [mapboxToken, setMapboxToken] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const layersAddedRef = useRef(false);
  const mapboxRef = useRef<any>(null);

  // Load Mapbox token from config API
  useEffect(() => {
    apiClient.get('/api/config')
      .then((response) => {
        const token = response.data.mapbox_token;
        if (token) {
          setMapboxToken(token);
        } else {
          setError('Mapbox token not configured');
        }
      })
      .catch((err) => {
        console.error('Failed to load Mapbox token:', err);
        setError('Failed to load map configuration');
      });
  }, []);

  // Check if mapbox-gl is available
  useEffect(() => {
    if (!mapboxToken) return;
    
    import('mapbox-gl')
      .then((module) => {
        console.log('Mapbox GL module loaded');
        mapboxRef.current = module.default;
        setMapboxAvailable(true);
        import('mapbox-gl/dist/mapbox-gl.css').catch((cssErr) => {
          console.warn('Failed to load mapbox CSS:', cssErr);
        });
      })
      .catch((err) => {
        console.error('Failed to import mapbox-gl:', err);
        setMapboxAvailable(false);
        setError('Mapbox GL library not available. Install: npm install mapbox-gl');
      });
  }, [mapboxToken]);

  // Initialize map when mapbox becomes available
  useEffect(() => {
    if (!mapContainer.current || map.current || !mapboxAvailable || !mapboxToken) return;

    import('mapbox-gl').then((mapboxModule) => {
      const mapbox = mapboxModule.default;
      mapbox.accessToken = mapboxToken;

      try {
        map.current = new mapbox.Map({
          container: mapContainer.current!,
          style: 'mapbox://styles/mapbox/dark-v11',
          center: [0, 20],
          zoom: 2,
          maxBounds: [[-180, -85], [180, 85]],
        });

        map.current.on('load', () => {
          console.log('✅ Mapbox map loaded successfully');
          setMapLoaded(true);
          layersAddedRef.current = false;
        });

        map.current.on('error', (e: any) => {
          console.error('Mapbox map error:', e);
          setError(`Map error: ${e.error?.message || 'Unknown error'}`);
        });
      } catch (err: any) {
        console.error('Failed to create mapbox map:', err);
        setError(`Failed to initialize map: ${err.message}`);
      }
    }).catch((err) => {
      console.error('Failed to load mapbox-gl:', err);
      setMapboxAvailable(false);
    });

    return () => {
      if (map.current) {
        map.current.remove();
        map.current = null;
        setMapLoaded(false);
        layersAddedRef.current = false;
      }
    };
  }, [mapboxAvailable, mapboxToken]);

  // Add clustered layer using Mapbox GL clustering
  const addClusteredLayer = useCallback(() => {
    if (!map.current || !map.current.isStyleLoaded()) {
      console.warn('Map not ready for layer addition');
      return;
    }

    const mapbox = mapboxRef.current;
    if (!mapbox) {
      console.warn('Mapbox instance not ready');
      return;
    }
    
    // Filter devices with valid coordinates
    const validDevices = devices.filter((d) => {
      const hasCoords = d.geoLat != null && d.geoLon != null && 
                       !isNaN(d.geoLat) && !isNaN(d.geoLon) &&
                       d.geoLat >= -90 && d.geoLat <= 90 &&
                       d.geoLon >= -180 && d.geoLon <= 180;
      if (!hasCoords) {
        console.warn('Device missing or invalid coordinates:', d.ip, d.geoLat, d.geoLon);
      }
      return hasCoords;
    });

    if (validDevices.length === 0) {
      console.warn('No devices with valid coordinates to display');
      // Remove existing layers if no devices
      try {
        if (map.current.getSource('devices')) {
          map.current.removeLayer('device-clusters');
          map.current.removeLayer('device-cluster-count');
          map.current.removeLayer('device-unclustered');
          map.current.removeSource('devices');
        }
      } catch (e) {
        // Ignore errors when removing non-existent layers
      }
      return;
    }

    console.log(`Adding ${validDevices.length} devices to map with clustering`);
    
    // Prepare GeoJSON data with correct coordinate order [lon, lat]
    const geojsonData = {
      type: 'FeatureCollection' as const,
      features: validDevices.map((device) => {
        // Ensure coordinates are in correct order [longitude, latitude]
        const lon = device.geoLon!;
        const lat = device.geoLat!;
        
        // Double-check coordinate validity
        if (isNaN(lon) || isNaN(lat) || lon < -180 || lon > 180 || lat < -90 || lat > 90) {
          console.error('Invalid coordinates for device:', device.ip, lon, lat);
          return null;
        }
        
        // Resolve IP with robust fallbacks
        const ipAddr =
          device.ip ||
          (device as any).ipAddress ||
          (device as any).ip_address ||
          (device as any).ipaddress ||
          (device as any).ip_str ||
          (device as any).ipStr ||
          (device as any).ipv4 ||
          (device as any).ipv4Address ||
          (device as any).ipv4_address ||
          (device as any).ipv6 ||
          (device as any).ipv6Address ||
          (device as any).ipv6_address ||
          (device as any).address ||
          (device as any).host ||
          (device as any).hostname ||
          (device as any).domain ||
          (device as any).dnsName ||
          (device as any).publicIp ||
          (device as any).public_ip ||
          (device as any).externalIp ||
          '';

        if (!ipAddr) {
          console.warn('Device missing IP field, properties:', device);
        }

        return {
          type: 'Feature' as const,
          geometry: {
            type: 'Point' as const,
            coordinates: [lon, lat] as [number, number],
          },
          properties: {
            id: device.id,
            ip: ipAddr,
            vendor: device.vendor || 'Unknown',
            model: device.model || '',
            riskScore: device.riskScore || 0,
            riskLevel: device.riskLevel || 'Low',
            blockchainStatus: device.blockchainStatus || 'pending',
            ports: device.ports?.map(p => p?.port).filter(p => p != null) || [],
            cveCount: device.cveCount || 0,
          },
        };
      }).filter((f): f is NonNullable<typeof f> => f !== null), // Remove null entries
    };

    // Remove existing source/layer if present
    try {
      if (map.current.getSource('devices')) {
        if (map.current.getLayer('device-clusters')) {
          map.current.removeLayer('device-clusters');
        }
        if (map.current.getLayer('device-cluster-count')) {
          map.current.removeLayer('device-cluster-count');
        }
        if (map.current.getLayer('device-unclustered')) {
          map.current.removeLayer('device-unclustered');
        }
        map.current.removeSource('devices');
      }
    } catch (e) {
      console.warn('Error removing existing layers:', e);
    }

    // Add source
    try {
      map.current.addSource('devices', {
        type: 'geojson',
        data: geojsonData,
        cluster: showClusters,
        clusterMaxZoom: 14,
        clusterRadius: 50,
      });

      if (showClusters) {
        // Add cluster circles
        map.current.addLayer({
          id: 'device-clusters',
          type: 'circle',
          source: 'devices',
          filter: ['has', 'point_count'],
          paint: {
            'circle-color': [
              'step',
              ['get', 'point_count'],
              '#10b981', // Green for < 10
              10,
              '#f59e0b', // Yellow for 10-100
              100,
              '#ef4444', // Red for > 100
            ],
            'circle-radius': [
              'step',
              ['get', 'point_count'],
              20,
              10,
              30,
              100,
              40,
            ],
            'circle-opacity': 0.7,
            'circle-stroke-width': 2,
            'circle-stroke-color': '#fff',
          },
        });

        // Add cluster count labels
        map.current.addLayer({
          id: 'device-cluster-count',
          type: 'symbol',
          source: 'devices',
          filter: ['has', 'point_count'],
          layout: {
            'text-field': '{point_count_abbreviated}',
            'text-font': ['DIN Offc Pro Medium', 'Arial Unicode MS Bold'],
            'text-size': 12,
          },
          paint: {
            'text-color': '#fff',
          },
        });
      }

      // Add unclustered points
      map.current.addLayer({
        id: 'device-unclustered',
        type: 'circle',
        source: 'devices',
        filter: showClusters ? ['!', ['has', 'point_count']] : ['literal', true],
        paint: {
          'circle-color': [
            'case',
            ['>=', ['get', 'riskScore'], 75],
            '#ef4444', // Red for high risk
            ['>=', ['get', 'riskScore'], 45],
            '#f59e0b', // Yellow for medium risk
            '#10b981', // Green for low risk
          ],
          'circle-radius': 8,
          'circle-stroke-width': 2,
          'circle-stroke-color': '#fff',
          'circle-opacity': 0.8,
        },
      });

      // Click handler for clusters
      if (showClusters) {
        map.current.off('click', 'device-clusters');
        map.current.on('click', 'device-clusters', (e: any) => {
          const features = map.current.queryRenderedFeatures(e.point, {
            layers: ['device-clusters'],
          });
          if (features.length > 0) {
            const clusterId = features[0].properties.cluster_id;
            (map.current.getSource('devices') as any).getClusterExpansionZoom(clusterId, (err: any, zoom: number) => {
              if (err) return;
              map.current.easeTo({
                center: (features[0].geometry as any).coordinates,
                zoom: zoom,
              });
            });
          }
        });
      }

      // Click handler for unclustered points
      map.current.off('click', 'device-unclustered');
      map.current.on('click', 'device-unclustered', (e: any) => {
        const feature = e.features?.[0];
        if (!feature) return;
        
        const props = feature.properties;
        const ipAddr =
          props.ip ||
          props.ipAddress ||
          props.ip_address ||
          props.ipaddress ||
          props.ip_str ||
          props.ipStr ||
          props.ipv4 ||
          props.ipv4Address ||
          props.ipv4_address ||
          props.ipv6 ||
          props.ipv6Address ||
          props.ipv6_address ||
          props.address ||
          props.host ||
          props.hostname ||
          props.domain ||
          props.dnsName ||
          props.publicIp ||
          props.public_ip ||
          props.externalIp ||
          'Unknown';
        
        // Find device from props
        const device = devices.find(d => d.id === props.id);
        if (device && onDeviceClick) {
          onDeviceClick(device);
        }

        // Show popup
        const coordinates = (feature.geometry as any).coordinates.slice();
        const riskScore = props.riskScore || 0;
        const color = riskScore >= 75 ? '#ef4444' : riskScore >= 45 ? '#f59e0b' : '#10b981';

        new mapbox.Popup()
          .setLngLat(coordinates)
          .setHTML(`
            <div style="padding: 0.5rem; min-width: 200px;">
              <div style="font-weight: 600; margin-bottom: 0.25rem;">${ipAddr}</div>
              <div style="font-size: 0.75rem; color: #6b7280;">
                ${props.vendor} ${props.model}
              </div>
              <div style="font-size: 0.75rem; margin-top: 0.25rem;">
                Risk: <span style="color: ${color}">${riskScore.toFixed(1)}</span>
              </div>
              ${props.blockchainStatus ? `<div style="font-size: 0.75rem; margin-top: 0.25rem;">Blockchain: ${props.blockchainStatus}</div>` : ''}
              ${props.ports?.length > 0 ? `<div style="font-size: 0.75rem; margin-top: 0.25rem;">Ports: ${props.ports.join(', ')}</div>` : ''}
            </div>
          `)
          .addTo(map.current);
      });

      // Change cursor on hover
      map.current.off('mouseenter', 'device-clusters');
      map.current.off('mouseleave', 'device-clusters');
      map.current.off('mouseenter', 'device-unclustered');
      map.current.off('mouseleave', 'device-unclustered');
      map.current.off('mousemove', 'device-unclustered');

      if (showClusters) {
        map.current.on('mouseenter', 'device-clusters', () => {
          map.current.getCanvas().style.cursor = 'pointer';
        });
        map.current.on('mouseleave', 'device-clusters', () => {
          map.current.getCanvas().style.cursor = '';
        });
      }

      // Hover popup for unclustered points (IP + vendor)
      const hoverPopup = new mapbox.Popup({
        closeButton: false,
        closeOnClick: false,
        offset: 10,
        className: 'mapbox-popup',
      });

      map.current.on('mouseenter', 'device-unclustered', (e: any) => {
        if (!map.current) return;
        map.current.getCanvas().style.cursor = 'pointer';
        const coordinates = (e.features[0].geometry as any).coordinates.slice();
        const props = e.features[0].properties;
        const ipAddr =
          props.ip ||
          props.ipAddress ||
          props.ip_address ||
          props.ipaddress ||
          props.ip_str ||
          props.ipStr ||
          props.ipv4 ||
          props.ipv4Address ||
          props.ipv4_address ||
          props.ipv6 ||
          props.ipv6Address ||
          props.ipv6_address ||
          props.address ||
          props.host ||
          props.hostname ||
          props.domain ||
          props.dnsName ||
          props.publicIp ||
          props.public_ip ||
          props.externalIp ||
          'Unknown';
        hoverPopup
          .setLngLat(coordinates)
          .setHTML(`
            <div style="font-size: 12px; color: #0f172a; min-width: 150px;">
              <div><strong>${ipAddr}</strong></div>
              <div style="color:#475569; margin-top:2px;">${props.vendor || 'Unknown vendor'}</div>
            </div>
          `)
          .addTo(map.current);
      });

      map.current.on('mousemove', 'device-unclustered', (e: any) => {
        if (!map.current) return;
        const coordinates = (e.features[0].geometry as any).coordinates.slice();
        hoverPopup.setLngLat(coordinates);
      });

      map.current.on('mouseleave', 'device-unclustered', () => {
        if (!map.current) return;
        map.current.getCanvas().style.cursor = '';
        hoverPopup.remove();
      });

      // Fit bounds to all devices
      if (geojsonData.features.length > 0) {
        try {
          const bounds = geojsonData.features.reduce((bounds, feature) => {
            const [lon, lat] = feature.geometry.coordinates;
            return bounds.extend([lon, lat]);
          }, new mapbox.LngLatBounds());
          
          map.current.fitBounds(bounds, { padding: 50, maxZoom: 10 });
        } catch (e) {
          console.warn('Error fitting bounds:', e);
        }
      }

      layersAddedRef.current = true;
      console.log('✅ Device layers added successfully');
    } catch (e) {
      console.error('Error adding device layers:', e);
    }
  }, [devices, onDeviceClick, showClusters]);

  // Add heatmap layer for risk visualization
  const addHeatmapLayer = useCallback(() => {
    if (!map.current || !map.current.isStyleLoaded()) return;

    const validDevices = devices.filter((d) => 
      d.geoLat != null && d.geoLon != null && 
      d.riskScore != null &&
      !isNaN(d.geoLat) && !isNaN(d.geoLon) &&
      d.geoLat >= -90 && d.geoLat <= 90 &&
      d.geoLon >= -180 && d.geoLon <= 180
    );

    if (validDevices.length === 0) {
      // Remove heatmap if no devices
      try {
        if (map.current.getSource('heatmap-devices')) {
          map.current.removeLayer('heatmap-layer');
          map.current.removeSource('heatmap-devices');
        }
      } catch (e) {
        // Ignore
      }
      return;
    }

    const geojsonData = {
      type: 'FeatureCollection' as const,
      features: validDevices.map((device) => ({
        type: 'Feature' as const,
        geometry: {
          type: 'Point' as const,
          coordinates: [device.geoLon!, device.geoLat!] as [number, number],
        },
        properties: {
          riskScore: device.riskScore || 0,
        },
      })),
    };

    try {
      if (map.current.getSource('heatmap-devices')) {
        map.current.removeLayer('heatmap-layer');
        map.current.removeSource('heatmap-devices');
      }

      map.current.addSource('heatmap-devices', {
        type: 'geojson',
        data: geojsonData,
      });

      map.current.addLayer({
        id: 'heatmap-layer',
        type: 'heatmap',
        source: 'heatmap-devices',
        maxzoom: 9,
        paint: {
          'heatmap-weight': [
            'interpolate',
            ['linear'],
            ['get', 'riskScore'],
            0, 0,
            50, 0.5,
            75, 1,
            100, 1.5,
          ],
          'heatmap-intensity': [
            'interpolate',
            ['linear'],
            ['zoom'],
            0, 1,
            9, 3,
          ],
          'heatmap-color': [
            'interpolate',
            ['linear'],
            ['heatmap-density'],
            0, 'rgba(16, 185, 129, 0)',
            0.2, 'rgba(16, 185, 129, 0.5)',
            0.4, 'rgba(245, 158, 11, 0.5)',
            0.6, 'rgba(245, 158, 11, 0.8)',
            0.8, 'rgba(239, 68, 68, 0.8)',
            1, 'rgba(239, 68, 68, 1)',
          ],
          'heatmap-radius': [
            'interpolate',
            ['linear'],
            ['zoom'],
            0, 2,
            9, 20,
          ],
          'heatmap-opacity': 0.6,
        },
      });
    } catch (e) {
      console.error('Error adding heatmap layer:', e);
    }
  }, [devices, showHeatmap]);

  // Update map when devices change or map loads
  useEffect(() => {
    if (!map.current || !mapboxAvailable) {
      console.log('Map not ready:', { mapLoaded, mapboxAvailable, hasMap: !!map.current });
      return;
    }

    const updateLayers = () => {
      if (!map.current.isStyleLoaded()) {
        console.log('Waiting for map style to load...');
        const styleLoadHandler = () => {
          console.log('Map style loaded, adding layers');
          addClusteredLayer();
          if (showHeatmap) {
            addHeatmapLayer();
          }
          map.current.off('style.load', styleLoadHandler);
        };
        map.current.on('style.load', styleLoadHandler);
        return () => {
          map.current?.off('style.load', styleLoadHandler);
        };
      }

      console.log(`Updating map with ${devices.length} devices (${devices.filter(d => d.geoLat != null && d.geoLon != null).length} with coordinates)`);
      addClusteredLayer();
      
      if (showHeatmap) {
        addHeatmapLayer();
      }
    };

    if (mapLoaded) {
      updateLayers();
    } else {
      // Wait for map to load first
      const loadHandler = () => {
        setMapLoaded(true);
        updateLayers();
      };
      map.current.on('load', loadHandler);
      return () => {
        map.current?.off('load', loadHandler);
      };
    }
  }, [devices, mapLoaded, mapboxAvailable, showClusters, showHeatmap, addClusteredLayer, addHeatmapLayer]);

  return (
    <div
      style={{
        position: 'relative',
        width: '100%',
        height,
        borderRadius: '8px',
        overflow: 'hidden',
        border: '1px solid #334155',
        backgroundColor: '#1e293b',
        minHeight: height,
      }}
    >
      <div
        ref={mapContainer}
        style={{
          width: '100%',
          height: '100%',
        }}
      />

      {/* Overlays */}
      {error && (
        <div
          style={{
            position: 'absolute',
            inset: 0,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: 'rgba(17, 24, 39, 0.85)',
            color: '#94a3b8',
            padding: '1.5rem',
            textAlign: 'center',
          }}
        >
          <div>
            <div style={{ color: '#ef4444', marginBottom: '0.5rem' }}>⚠️ {error}</div>
            <div style={{ fontSize: '0.875rem', opacity: 0.8 }}>Check browser console (F12) for details</div>
          </div>
        </div>
      )}

      {(!mapboxAvailable || !mapboxToken) && !error && (
        <div
          style={{
            position: 'absolute',
            inset: 0,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: 'rgba(17, 24, 39, 0.85)',
            color: '#94a3b8',
            padding: '1.5rem',
            textAlign: 'center',
          }}
        >
          <div>
            <div style={{ marginBottom: '0.5rem' }}>Loading map configuration...</div>
          </div>
        </div>
      )}

      {mapboxAvailable && !mapLoaded && !error && (
        <div
          style={{
            position: 'absolute',
            inset: 0,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: 'rgba(17, 24, 39, 0.65)',
            color: '#94a3b8',
            padding: '1.5rem',
            textAlign: 'center',
          }}
        >
          <div>
            <div style={{ marginBottom: '0.5rem' }}>Loading map...</div>
            <div style={{ fontSize: '0.875rem', opacity: 0.8 }}>
              {devices?.length || 0} device(s) ready to display
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
