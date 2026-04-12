/**
 * Enhanced Blockchain page with Provenance Beacon™.
 * Purpose: Real-time blockchain metadata visualization.
 */

import { useState, useEffect } from 'react';
import { BlockchainFlow } from '../components/BlockchainFlow';
import { ProvenanceBeacon } from '../components/ProvenanceBeacon';
import { useBlockchainWebSocket } from '../hooks/useBlockchainWebSocket';
import { useMetadataWebSocket } from '../hooks/useMetadataWebSocket';
import { apiClient } from '../api/client';
import { Link2, Upload, CheckCircle2, Clock, Database, X } from 'lucide-react';

interface BlockchainMetadata {
  id: number;
  cameraId: string;
  segmentStart: string;
  segmentEnd: string;
  canonicalHash: string;
  txId?: string;
  blockchainStatus: string;
  submittedAt: string;
  confirmedAt?: string;
  producerId?: string;
}

export function BlockchainEnhanced() {
  const { entries: blockchainFlowEntries, connected } = useBlockchainWebSocket();
  const { events: metadataEvents, connected: metadataConnected } = useMetadataWebSocket();
  const [metadata, setMetadata] = useState<BlockchainMetadata[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedCameraId, setSelectedCameraId] = useState<string | null>(null);
  const [stats, setStats] = useState({
    total: 0,
    pending: 0,
    confirmed: 0,
    rejected: 0,
  });

  useEffect(() => {
    loadData();
    const interval = setInterval(loadData, 10000); // Refresh every 10 seconds
    return () => clearInterval(interval);
  }, []);

  // React to real-time metadata events
  useEffect(() => {
    if (metadataEvents.length > 0) {
      const latestEvent = metadataEvents[0];
      if (latestEvent.type === 'metadata_anchored' || latestEvent.type === 'metadata_submitted') {
        console.log('Received metadata event:', latestEvent);
        // Refresh data when new metadata is anchored
        loadData();
      }
    }
  }, [metadataEvents]);

  const loadData = async () => {
    try {
      setLoading(true);
      await loadMetadata();
    } catch (error) {
      console.error('Failed to load data:', error);
    } finally {
      setLoading(false);
    }
  };

  const loadMetadata = async () => {
    try {
      const response = await apiClient.get('/api/video-integrity/logs');
      if (response.data) {
        const transformed = response.data
          .map((item: any) => {
            const submitted =
              item.createdAt ||
              item.blockchainSubmittedAt ||
              item.segmentStart ||
              item.segmentEnd ||
              null;
            return {
              id: item.id,
              cameraId: item.cameraId,
              segmentStart: item.segmentStart,
              segmentEnd: item.segmentEnd,
              canonicalHash: item.canonicalMetadataHash,
              txId: item.blockchainTxId,
              blockchainStatus: item.blockchainTxId ? 'confirmed' : 'pending',
              submittedAt: submitted,
              confirmedAt: item.blockchainSubmittedAt,
              producerId: item.dvrId || 'system',
            };
          })
          // Sort descending by submittedAt so newest appears first
          .sort((a: BlockchainMetadata, b: BlockchainMetadata) => {
            const aTime = a.submittedAt ? new Date(a.submittedAt).getTime() : 0;
            const bTime = b.submittedAt ? new Date(b.submittedAt).getTime() : 0;
            return bTime - aTime;
          });
        setMetadata(transformed);

        setStats({
          total: transformed.length,
          pending: transformed.filter((m: BlockchainMetadata) => m.blockchainStatus === 'pending').length,
          confirmed: transformed.filter((m: BlockchainMetadata) => m.blockchainStatus === 'confirmed').length,
          rejected: transformed.filter((m: BlockchainMetadata) => m.blockchainStatus === 'rejected').length,
        });
      }
    } catch (error) {
      console.error('Failed to load metadata:', error);
    }
  };


  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-white flex items-center gap-3">
          <Link2 size={32} className="text-blue-500" />
          Blockchain Dashboard
        </h1>
        <p className="text-gray-400 mt-1">
          Real-time blockchain metadata tracking and verification
        </p>
      </div>

      {/* Stats Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-400 text-sm">Total Submissions</p>
              <p className="text-2xl font-bold text-white mt-1">{stats.total}</p>
            </div>
            <Database className="text-blue-500" size={24} />
          </div>
        </div>
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-400 text-sm">Pending</p>
              <p className="text-2xl font-bold text-yellow-500 mt-1">{stats.pending}</p>
            </div>
            <Clock className="text-yellow-500" size={24} />
          </div>
        </div>
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-400 text-sm">Confirmed</p>
              <p className="text-2xl font-bold text-green-500 mt-1">{stats.confirmed}</p>
            </div>
            <CheckCircle2 className="text-green-500" size={24} />
          </div>
        </div>
      </div>

      {/* Provenance Beacon Section */}
      {selectedCameraId && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <div className="flex justify-between items-center mb-4">
            <h2 className="text-lg font-semibold text-white">Provenance Beacon™</h2>
            <button
              onClick={() => setSelectedCameraId(null)}
              className="text-gray-400 hover:text-white"
            >
              <X size={20} />
            </button>
          </div>
          <ProvenanceBeacon cameraId={selectedCameraId} />
        </div>
      )}

      {/* Real-time Blockchain Flow */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="flex justify-between items-center mb-4">
          <h2 className="text-lg font-semibold text-white flex items-center gap-2">
            <Upload size={20} />
            Real-time Upload Flow
          </h2>
          <div className="flex items-center gap-2">
            <div className={`w-2 h-2 rounded-full ${connected ? 'bg-green-500' : 'bg-red-500'}`} />
            <span className="text-xs text-gray-400">
              {connected ? 'Connected' : 'Disconnected'}
            </span>
          </div>
        </div>
        <BlockchainFlow entries={blockchainFlowEntries} liveMode={true} />
      </div>

      {/* Recent Metadata Submissions */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="flex justify-between items-center mb-4">
          <h2 className="text-lg font-semibold text-white">Recent Metadata Submissions</h2>
          <button
            onClick={loadMetadata}
            disabled={loading}
            className="px-3 py-1.5 bg-blue-600 hover:bg-blue-700 text-white text-sm rounded transition-colors disabled:opacity-50"
          >
            {loading ? 'Loading...' : 'Refresh'}
          </button>
        </div>

        {loading ? (
          <div className="text-center py-8 text-gray-400">Loading metadata...</div>
        ) : metadata.length === 0 ? (
          <div className="text-center py-8 text-gray-400">
            <Database size={48} className="mx-auto mb-4 opacity-50" />
            <p>No metadata uploaded yet</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr className="border-b border-dark-border">
                  <th className="text-left py-3 px-4 text-gray-400 font-medium">Camera ID</th>
                  <th className="text-left py-3 px-4 text-gray-400 font-medium">Segment</th>
                  <th className="text-left py-3 px-4 text-gray-400 font-medium">Hash</th>
                  <th className="text-left py-3 px-4 text-gray-400 font-medium">TX ID</th>
                  <th className="text-left py-3 px-4 text-gray-400 font-medium">Status</th>
                  <th className="text-left py-3 px-4 text-gray-400 font-medium">Submitted</th>
                </tr>
              </thead>
              <tbody>
                {metadata.slice(0, 20).map((item) => (
                  <tr key={item.id} className="border-b border-dark-border hover:bg-dark-bg/50">
                    <td className="py-3 px-4">
                      <button
                        onClick={() => setSelectedCameraId(item.cameraId)}
                        className="text-white font-mono text-sm hover:text-blue-400 underline"
                      >
                        {item.cameraId}
                      </button>
                    </td>
                    <td className="py-3 px-4 text-gray-300 text-sm">
                      {new Date(item.segmentStart).toLocaleString()} - {new Date(item.segmentEnd).toLocaleString()}
                    </td>
                    <td className="py-3 px-4">
                      <code className="text-xs text-gray-400 font-mono">
                        {item.canonicalHash.substring(0, 16)}...
                      </code>
                    </td>
                    <td className="py-3 px-4">
                      {item.txId ? (
                        <code className="text-xs text-blue-400 font-mono">
                          {item.txId.substring(0, 16)}...
                        </code>
                      ) : (
                        <span className="text-gray-500 text-xs">-</span>
                      )}
                    </td>
                    <td className="py-3 px-4">
                      <span
                        className={`px-2 py-1 rounded text-xs font-medium ${
                          item.blockchainStatus === 'confirmed'
                            ? 'bg-green-500/20 text-green-400'
                            : item.blockchainStatus === 'pending'
                            ? 'bg-yellow-500/20 text-yellow-400'
                            : 'bg-red-500/20 text-red-400'
                        }`}
                      >
                        {item.blockchainStatus}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-gray-400 text-sm">
                      {new Date(item.submittedAt).toLocaleString()}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

