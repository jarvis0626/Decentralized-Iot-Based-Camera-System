import { useEffect, useRef } from 'react';
import { Link2, CheckCircle2, Clock, Hash, Server, Smartphone } from 'lucide-react';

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

interface BlockchainFlowProps {
  entries?: BlockchainFlowEntry[];
  liveMode?: boolean;
}

export function BlockchainFlow({ entries = [], liveMode = true }: BlockchainFlowProps) {
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (liveMode && containerRef.current) {
      containerRef.current.scrollTop = containerRef.current.scrollHeight;
    }
  }, [entries, liveMode]);

  if (entries.length === 0) {
    return (
      <div className="flex items-center justify-center h-64 text-gray-500">
        <div className="text-center">
          <Clock size={32} className="mx-auto mb-2 opacity-50" />
          <p className="text-sm">Waiting for submissions...</p>
        </div>
      </div>
    );
  }

  return (
    <div
      ref={containerRef}
      className="space-y-3 overflow-y-auto"
      style={{ maxHeight: '400px' }}
    >
      {entries.map((entry, idx) => {
        const steps = [
          { icon: Smartphone, label: 'Edge Agent', active: entry.edgeSubmitted },
          { icon: Server, label: 'Backend', active: entry.backendReceived },
          { icon: Hash, label: 'Hash', active: entry.hashComputed, hash: entry.hash },
          { icon: Link2, label: 'Blockchain', active: entry.blockchainSubmitted, txId: entry.txId },
          { icon: CheckCircle2, label: 'Confirmed', active: entry.confirmed, confirmations: entry.confirmations },
        ];

        return (
          <div
            key={idx}
            className="bg-blue-900/10 border-l-4 border-blue-500 rounded p-3"
          >
            <div className="flex gap-2 mb-2">
              {steps.map((step, stepIdx) => {
                const Icon = step.icon;
                return (
                  <div
                    key={stepIdx}
                    className={`flex-1 text-center transition-opacity ${
                      step.active ? 'opacity-100' : 'opacity-30'
                    }`}
                  >
                    <Icon
                      size={20}
                      className={`mx-auto mb-1 ${
                        step.active ? 'text-blue-400' : 'text-gray-500'
                      }`}
                    />
                    <div className="text-xs text-gray-400">{step.label}</div>
                    {step.hash && step.active && (
                      <div className="text-xs font-mono text-gray-500 mt-1">
                        {step.hash.substring(0, 8)}...
                      </div>
                    )}
                    {step.txId && step.active && (
                      <div className="text-xs font-mono text-gray-500 mt-1">
                        {step.txId.substring(0, 12)}...
                      </div>
                    )}
                    {step.confirmations && step.active && (
                      <div className="text-xs text-gray-500 mt-1">
                        {step.confirmations.length} peers
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
            <div className="flex justify-between text-xs text-gray-500 mt-2">
              <span>Device: {entry.deviceId}</span>
              <span>{new Date(entry.timestamp).toLocaleTimeString()}</span>
            </div>
          </div>
        );
      })}
    </div>
  );
}
