import { useEffect, useState, useRef } from 'react';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090';

interface MetadataEvent {
  type: 'metadata_submitted' | 'metadata_anchored' | 'provenance_update';
  timestamp: string;
  camera_id?: string;
  hash?: string;
  tx_id?: string;
  segment_start?: string;
  segment_end?: string;
}

export function useMetadataWebSocket() {
  const [connected, setConnected] = useState(false);
  const [events, setEvents] = useState<MetadataEvent[]>([]);
  const stompClientRef = useRef<any>(null);

  useEffect(() => {
    // Dynamically import WebSocket libraries (same pattern as useBlockchainWebSocket)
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
          console.log('Connected to metadata WebSocket');
          setConnected(true);

          // Subscribe to metadata stream
          stompClient.subscribe('/topic/stream', (message) => {
            try {
              const event: MetadataEvent = JSON.parse(message.body);
              setEvents(prev => [event, ...prev].slice(0, 100)); // Keep last 100 events
            } catch (error) {
              console.error('Error parsing WebSocket message', error);
            }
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

  return { connected, events };
}
