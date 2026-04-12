import { useEffect, useState, useRef } from 'react';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090';

interface BlockchainEvent {
  type: 'tx_submitted' | 'tx_confirmed' | 'new_block' | 'peer_mismatch';
  tx_id?: string;
  device_id?: string;
  hash?: string;
  submitted_at?: string;
  confirmed_at?: string;
  producer?: string;
  blockchain_status?: string;
  confirmations?: string[];
  block_index?: number;
  block_hash?: string;
  prev_hash?: string;
  timestamp?: string;
}

interface BlockchainFlowEntry {
  deviceId: string;
  edgeSubmitted: boolean;
  backendReceived: boolean;
  hashComputed: boolean;
  hash?: string;
  blockchainSubmitted: boolean;
  txId?: string;
  confirmed: boolean;
  confirmations?: string[];
  timestamp: string;
}

export function useBlockchainWebSocket() {
  const [entries, setEntries] = useState<BlockchainFlowEntry[]>([]);
  const [connected, setConnected] = useState(false);
  const stompClientRef = useRef<any>(null);

  useEffect(() => {
    // Dynamically import WebSocket libraries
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
        console.log('Connected to blockchain WebSocket');
        setConnected(true);

        // Subscribe to blockchain events
        stompClient.subscribe('/topic/blockchain', (message) => {
          const event: BlockchainEvent = JSON.parse(message.body);
          handleBlockchainEvent(event);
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

  const handleBlockchainEvent = (event: BlockchainEvent) => {
    switch (event.type) {
      case 'tx_submitted':
        setEntries((prev) => [
          ...prev,
          {
            deviceId: event.device_id || 'unknown',
            edgeSubmitted: true,
            backendReceived: true,
            hashComputed: true,
            hash: event.hash,
            blockchainSubmitted: true,
            txId: event.tx_id,
            confirmed: false,
            timestamp: event.submitted_at || new Date().toISOString(),
          },
        ]);
        break;

      case 'tx_confirmed':
        setEntries((prev) =>
          prev.map((entry) =>
            entry.txId === event.tx_id
              ? {
                  ...entry,
                  confirmed: true,
                  confirmations: event.confirmations,
                }
              : entry
          )
        );
        break;

      case 'new_block':
        // Could add block visualization here
        console.log('New block:', event);
        break;
    }
  };

  return { entries, connected };
}
