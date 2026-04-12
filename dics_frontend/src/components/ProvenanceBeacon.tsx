import { useState, useEffect } from 'react';
import { apiClient } from '../api/client';
import { Download, CheckCircle2, XCircle, Clock, Hash } from 'lucide-react';

interface Segment {
  segment_start: string;
  segment_end: string;
  hash: string;
  prev_hash: string | null;
  tx_id: string | null;
  anchor_timestamp: string | null;
  producer_id: string | null;
  trust_score: number;
  tampered: boolean;
}

interface ProvenanceData {
  camera_id: string;
  segments: Segment[];
  merkle_root: string | null;
  total_segments: number;
}

interface ProvenanceBeaconProps {
  cameraId: string;
  onClose?: () => void;
}

export function ProvenanceBeacon({ cameraId, onClose }: ProvenanceBeaconProps) {
  const [provenance, setProvenance] = useState<ProvenanceData | null>(null);
  const [loading, setLoading] = useState(true);
  const [selectedSegment, setSelectedSegment] = useState<Segment | null>(null);

  useEffect(() => {
    loadProvenance();
  }, [cameraId]);

  const loadProvenance = async () => {
    try {
      setLoading(true);
      const response = await apiClient.get<ProvenanceData>(`/api/provenance/${cameraId}`);
      setProvenance(response.data);
    } catch (error) {
      console.error('Failed to load provenance', error);
    } finally {
      setLoading(false);
    }
  };

  const downloadMerkleProof = (segment: Segment) => {
    const proof = {
      camera_id: cameraId,
      segment_start: segment.segment_start,
      segment_end: segment.segment_end,
      hash: segment.hash,
      prev_hash: segment.prev_hash,
      tx_id: segment.tx_id,
      anchor_timestamp: segment.anchor_timestamp,
      trust_score: segment.trust_score,
      tampered: segment.tampered,
    };

    const blob = new Blob([JSON.stringify(proof, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `merkle-proof-${cameraId}-${segment.segment_start}.json`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  };

  const getSegmentColor = (segment: Segment): string => {
    if (segment.tampered) return '#ef4444'; // Red
    if (segment.tx_id && segment.anchor_timestamp) return '#10b981'; // Green
    if (segment.tx_id) return '#f59e0b'; // Amber
    return '#6b7280'; // Gray
  };

  const getSegmentIcon = (segment: Segment) => {
    if (segment.tampered) return <XCircle size={16} />;
    if (segment.tx_id && segment.anchor_timestamp) return <CheckCircle2 size={16} />;
    if (segment.tx_id) return <Clock size={16} />;
    return <Hash size={16} />;
  };

  if (loading) {
    return (
      <div className="p-4 text-center text-gray-400">
        Loading provenance data...
      </div>
    );
  }

  if (!provenance || provenance.segments.length === 0) {
    return (
      <div className="p-4 text-center text-gray-400">
        <p>No provenance data available for this camera.</p>
        <p className="text-sm mt-2">Submit metadata to start building the lineage chain.</p>
      </div>
    );
  }

  return (
    <div className="p-4 space-y-4">
      <div className="flex justify-between items-center">
        <h3 className="text-lg font-semibold text-white">Provenance Beacon™</h3>
        {onClose && (
          <button
            onClick={onClose}
            className="text-gray-400 hover:text-white"
          >
            ×
          </button>
        )}
      </div>

      <div className="text-sm text-gray-400">
        <p>Camera: <span className="text-white font-mono">{cameraId}</span></p>
        <p>Total Segments: <span className="text-white">{provenance.total_segments}</span></p>
        {provenance.merkle_root && (
          <p>Merkle Root: <span className="text-white font-mono text-xs">{provenance.merkle_root.substring(0, 16)}...</span></p>
        )}
      </div>

      {/* Timeline */}
      <div className="relative">
        <div className="absolute left-4 top-0 bottom-0 w-0.5 bg-gray-700" />
        
        <div className="space-y-3">
          {provenance.segments.map((segment, index) => (
            <div
              key={index}
              className="relative pl-12 cursor-pointer hover:bg-dark-surface/50 rounded p-2 transition-colors"
              onClick={() => setSelectedSegment(segment)}
            >
              {/* Timeline node */}
              <div
                className="absolute left-2 top-2 w-4 h-4 rounded-full border-2 border-dark-border flex items-center justify-center"
                style={{ backgroundColor: getSegmentColor(segment) + '40', borderColor: getSegmentColor(segment) }}
              >
                {getSegmentIcon(segment)}
              </div>

              {/* Segment info */}
              <div className="flex justify-between items-start">
                <div className="flex-1">
                  <div className="text-white text-sm font-medium">
                    {new Date(segment.segment_start).toLocaleString()} - {new Date(segment.segment_end).toLocaleString()}
                  </div>
                  <div className="text-xs text-gray-400 font-mono mt-1">
                    Hash: {segment.hash.substring(0, 16)}...
                  </div>
                  {segment.tx_id && (
                    <div className="text-xs text-blue-400 font-mono mt-1">
                      TX: {segment.tx_id.substring(0, 16)}...
                    </div>
                  )}
                </div>
                <div className="text-xs text-gray-500">
                  Trust: {(segment.trust_score * 100).toFixed(0)}%
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Selected segment details */}
      {selectedSegment && (
        <div className="mt-4 p-4 bg-dark-surface border border-dark-border rounded-lg">
          <div className="flex justify-between items-start mb-3">
            <h4 className="text-white font-medium">Segment Details</h4>
            <button
              onClick={() => setSelectedSegment(null)}
              className="text-gray-400 hover:text-white"
            >
              ×
            </button>
          </div>
          
          <div className="space-y-2 text-sm">
            <div>
              <span className="text-gray-400">Start:</span>
              <span className="text-white ml-2">{selectedSegment.segment_start}</span>
            </div>
            <div>
              <span className="text-gray-400">End:</span>
              <span className="text-white ml-2">{selectedSegment.segment_end}</span>
            </div>
            <div>
              <span className="text-gray-400">Hash:</span>
              <code className="text-white ml-2 font-mono text-xs">{selectedSegment.hash}</code>
            </div>
            {selectedSegment.prev_hash && (
              <div>
                <span className="text-gray-400">Prev Hash:</span>
                <code className="text-white ml-2 font-mono text-xs">{selectedSegment.prev_hash}</code>
              </div>
            )}
            {selectedSegment.tx_id && (
              <div>
                <span className="text-gray-400">TX ID:</span>
                <code className="text-blue-400 ml-2 font-mono text-xs">{selectedSegment.tx_id}</code>
              </div>
            )}
            <div>
              <span className="text-gray-400">Trust Score:</span>
              <span className="text-white ml-2">{(selectedSegment.trust_score * 100).toFixed(1)}%</span>
            </div>
            <div>
              <span className="text-gray-400">Status:</span>
              <span className={`ml-2 ${
                selectedSegment.tampered ? 'text-red-400' :
                selectedSegment.tx_id ? 'text-green-400' : 'text-yellow-400'
              }`}>
                {selectedSegment.tampered ? 'Tampered' :
                 selectedSegment.tx_id ? 'Anchored' : 'Pending'}
              </span>
            </div>
          </div>

          <button
            onClick={() => downloadMerkleProof(selectedSegment)}
            className="mt-4 px-3 py-1.5 bg-blue-600 hover:bg-blue-700 text-white text-sm rounded flex items-center gap-2"
          >
            <Download size={14} />
            Download Merkle Proof
          </button>
        </div>
      )}
    </div>
  );
}

