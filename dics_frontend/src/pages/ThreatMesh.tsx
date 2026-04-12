import { useState } from 'react';
import { StatCard } from '../components/StatCard';
import { blockchainApi } from '../api';
import type { BlockchainNode, DeviceReputation, BlockchainBlock } from '../types';
import {
  Network,
  Shield,
  Users,
  Send,
  CheckCircle,
  AlertCircle,
} from 'lucide-react';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
} from 'recharts';

// Mock data for Blockchain Threat Mesh (placeholder)
const mockNodes: BlockchainNode[] = [
  { id: 'node-1', address: '0x1234...5678', reputation: 0.95, lastSeen: '2024-01-15T10:00:00' },
  { id: 'node-2', address: '0xabcd...efgh', reputation: 0.87, lastSeen: '2024-01-15T09:45:00' },
  { id: 'node-3', address: '0x9876...5432', reputation: 0.72, lastSeen: '2024-01-15T09:30:00' },
  { id: 'node-4', address: '0xfedc...ba98', reputation: 0.91, lastSeen: '2024-01-15T10:15:00' },
];

const mockReputations: DeviceReputation[] = [
  { deviceId: 1, trustScore: 0.85, peerVotes: 12, lastUpdated: '2024-01-15T10:00:00' },
  { deviceId: 2, trustScore: 0.62, peerVotes: 8, lastUpdated: '2024-01-15T09:50:00' },
  { deviceId: 3, trustScore: 0.45, peerVotes: 3, lastUpdated: '2024-01-15T09:30:00' },
  { deviceId: 4, trustScore: 0.78, peerVotes: 15, lastUpdated: '2024-01-15T10:10:00' },
];

const mockBlocks: BlockchainBlock[] = [
  { hash: '0xabc123...', canonical: '{"deviceId":1,"risk":"HIGH"}', timestamp: '2024-01-15T10:00:00', nonce: '12345' },
  { hash: '0xdef456...', canonical: '{"deviceId":2,"risk":"MEDIUM"}', timestamp: '2024-01-15T09:45:00', nonce: '67890' },
];

export function ThreatMesh() {
  const [submitting, setSubmitting] = useState(false);
  const [selectedDevice, setSelectedDevice] = useState<number | null>(null);

  const handleSubmitVulnerability = async () => {
    if (!selectedDevice) {
      alert('Please select a device first');
      return;
    }

    setSubmitting(true);
    try {
      const device = mockReputations.find((r) => r.deviceId === selectedDevice);
      if (device) {
        const result = await blockchainApi.submitDevice({
          deviceId: device.deviceId,
          riskLevel: 'HIGH',
          cveIds: ['CVE-2024-XXXX'],
        });
        alert(`Vulnerability record submitted!\nHash: ${result.hash}`);
      }
    } catch (error) {
      console.error('Failed to submit:', error);
      alert('Failed to submit vulnerability record. Check console for details.');
    } finally {
      setSubmitting(false);
    }
  };

  const reputationData = mockReputations.map((r) => ({
    device: `Device ${r.deviceId}`,
    score: r.trustScore * 100,
  }));

  const nodeStatusData = [
    { name: 'Active', value: mockNodes.filter((n) => parseFloat(n.lastSeen) > Date.now() - 3600000).length, color: '#10b981' },
    { name: 'Inactive', value: mockNodes.filter((n) => parseFloat(n.lastSeen) <= Date.now() - 3600000).length, color: '#ef4444' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-3xl font-bold text-white">Threat Intelligence Mesh</h1>
          <p className="text-gray-400 mt-1">
            Decentralized blockchain-based threat intelligence network
          </p>
        </div>
        <button
          onClick={handleSubmitVulnerability}
          disabled={submitting || !selectedDevice}
          className="inline-flex items-center gap-2 px-4 py-2 bg-purple-600 hover:bg-purple-700 text-white rounded-lg transition-colors disabled:opacity-50"
        >
          <Send size={18} />
          {submitting ? 'Submitting...' : 'Submit Vulnerability Record'}
        </button>
      </div>

      {/* Stats */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-6">
        <StatCard
          title="Peer Nodes"
          value={mockNodes.length}
          icon={<Network size={24} className="text-blue-500" />}
          subtitle={`${mockNodes.filter((n) => parseFloat(n.lastSeen) > Date.now() - 3600000).length} active`}
        />
        <StatCard
          title="Avg Trust Score"
          value={`${(
            mockReputations.reduce((sum, r) => sum + r.trustScore, 0) /
            mockReputations.length
          ).toFixed(2)}`}
          icon={<Shield size={24} className="text-green-500" />}
        />
        <StatCard
          title="Total Votes"
          value={mockReputations.reduce((sum, r) => sum + r.peerVotes, 0)}
          icon={<Users size={24} />}
        />
        <StatCard
          title="Blocks Submitted"
          value={mockBlocks.length}
          icon={<CheckCircle size={24} className="text-purple-500" />}
        />
      </div>

      {/* Peer Nodes Dashboard */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">Peer Nodes</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {mockNodes.map((node) => (
            <div
              key={node.id}
              className="bg-dark-bg border border-dark-border rounded p-4"
            >
              <div className="flex justify-between items-start">
                <div>
                  <p className="text-white font-mono text-sm">{node.address}</p>
                  <p className="text-gray-400 text-xs mt-1">
                    Last seen: {new Date(node.lastSeen).toLocaleString()}
                  </p>
                </div>
                <div className="text-right">
                  <span
                    className={`inline-block px-2 py-1 rounded text-xs font-semibold ${
                      node.reputation > 0.8
                        ? 'bg-green-600 text-white'
                        : node.reputation > 0.6
                        ? 'bg-yellow-600 text-white'
                        : 'bg-red-600 text-white'
                    }`}
                  >
                    {(node.reputation * 100).toFixed(0)}%
                  </span>
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Device Reputation */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">
          Device Reputation / Trust Score
        </h2>
        <div className="mb-4">
          <label className="block text-sm text-gray-400 mb-2">
            Select Device to Submit
          </label>
          <select
            value={selectedDevice || ''}
            onChange={(e) => setSelectedDevice(Number(e.target.value))}
            className="w-full md:w-64 px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
          >
            <option value="">Select a device...</option>
            {mockReputations.map((r) => (
              <option key={r.deviceId} value={r.deviceId}>
                Device {r.deviceId} (Trust: {(r.trustScore * 100).toFixed(0)}%)
              </option>
            ))}
          </select>
        </div>
        <ResponsiveContainer width="100%" height={300}>
          <BarChart data={reputationData}>
            <XAxis dataKey="device" stroke="#9ca3af" />
            <YAxis stroke="#9ca3af" />
            <Tooltip
              contentStyle={{
                backgroundColor: '#1e293b',
                border: '1px solid #334155',
                color: '#fff',
              }}
            />
            <Bar dataKey="score" fill="#8b5cf6" name="Trust Score %" />
          </BarChart>
        </ResponsiveContainer>
      </div>

      {/* Node Status Distribution */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">Node Status</h2>
        <ResponsiveContainer width="100%" height={200}>
          <PieChart>
            <Pie
              data={nodeStatusData}
              cx="50%"
              cy="50%"
              labelLine={false}
              label={({ name, percent }) => `${name}: ${(percent * 100).toFixed(0)}%`}
              outerRadius={80}
              fill="#8884d8"
              dataKey="value"
            >
              {nodeStatusData.map((entry, index) => (
                <Cell key={`cell-${index}`} fill={entry.color} />
              ))}
            </Pie>
            <Tooltip />
          </PieChart>
        </ResponsiveContainer>
      </div>

      {/* Recent Blocks */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">Recent Blocks</h2>
        <div className="space-y-3">
          {mockBlocks.map((block, idx) => (
            <div
              key={idx}
              className="bg-dark-bg border border-dark-border rounded p-4"
            >
              <div className="flex justify-between items-start">
                <div className="flex-1">
                  <p className="text-white font-mono text-sm break-all">{block.hash}</p>
                  <p className="text-gray-400 text-xs mt-1 font-mono">
                    {block.canonical}
                  </p>
                  <p className="text-gray-500 text-xs mt-1">
                    {new Date(block.timestamp).toLocaleString()}
                  </p>
                </div>
                <CheckCircle size={20} className="text-green-500 ml-4" />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Placeholder Note */}
      <div className="bg-blue-900/20 border border-blue-600 rounded-lg p-4">
        <p className="text-blue-300 text-sm">
          <strong>Note:</strong> This is a UI placeholder for the Blockchain module. The
          actual blockchain implementation will be integrated later. Current data is mock
          data for demonstration purposes. The "Submit Vulnerability Record" button
          connects to the existing backend blockchain API endpoint.
        </p>
      </div>
    </div>
  );
}

