import { useEffect, useState } from 'react';
import { apiClient } from '../api/client';
import { Server, AlertTriangle, Shield, Globe, MapPin, Activity } from 'lucide-react';
import {
  PieChart,
  Pie,
  Cell,
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  Legend,
} from 'recharts';

interface DeviceStats {
  total: number;
  byVendor: Array<{ vendor: string; count: number }>;
  byRisk: Array<{ riskLevel: string; count: number }>;
  byCountry: Array<{ country: string; count: number }>;
  byPort: Array<{ port: number; count: number }>;
  bySource: Array<{ source: string; count: number }>;
  cveDistribution: Array<{ range: string; count: number }>;
  highRiskCount: number;
  mediumRiskCount: number;
  lowRiskCount: number;
  totalCves: number;
  avgRiskScore: number;
}

const COLORS = ['#10b981', '#f59e0b', '#ef4444', '#3b82f6', '#8b5cf6', '#ec4899'];

export function StatsPanel() {
  const [stats, setStats] = useState<DeviceStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    loadStats();
    const interval = setInterval(loadStats, 30000); // Refresh every 30 seconds
    return () => clearInterval(interval);
  }, []);

  const loadStats = async () => {
    try {
      const response = await apiClient.get<DeviceStats>('/api/devices/stats');
      setStats(response.data);
      setError(null);
    } catch (err: any) {
      console.error('Failed to load stats:', err);
      setError(err.message || 'Failed to load statistics');
    } finally {
      setLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="text-gray-400 text-center">Loading statistics...</div>
      </div>
    );
  }

  if (error || !stats) {
    return (
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="text-red-400 text-center">Error loading statistics: {error || 'Unknown error'}</div>
        <button
          onClick={loadStats}
          className="mt-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded text-sm"
        >
          Retry
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Summary Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center gap-3">
            <Server className="text-blue-500" size={24} />
            <div>
              <div className="text-gray-400 text-sm">Total Devices</div>
              <div className="text-2xl font-bold text-white">{stats.total}</div>
            </div>
          </div>
        </div>
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center gap-3">
            <AlertTriangle className="text-red-500" size={24} />
            <div>
              <div className="text-gray-400 text-sm">High Risk</div>
              <div className="text-2xl font-bold text-white">{stats.highRiskCount}</div>
            </div>
          </div>
        </div>
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center gap-3">
            <Shield className="text-yellow-500" size={24} />
            <div>
              <div className="text-gray-400 text-sm">Total CVEs</div>
              <div className="text-2xl font-bold text-white">{stats.totalCves}</div>
            </div>
          </div>
        </div>
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center gap-3">
            <Activity className="text-green-500" size={24} />
            <div>
              <div className="text-gray-400 text-sm">Avg Risk Score</div>
              <div className="text-2xl font-bold text-white">{stats.avgRiskScore.toFixed(1)}</div>
            </div>
          </div>
        </div>
      </div>

      {/* Charts Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Risk Distribution */}
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h3 className="text-lg font-semibold text-white mb-4 flex items-center gap-2">
            <AlertTriangle size={20} />
            Risk Distribution
          </h3>
          <ResponsiveContainer width="100%" height={250}>
            <PieChart>
              <Pie
                data={stats.byRisk}
                cx="50%"
                cy="50%"
                labelLine={false}
                label={({ name, percent }) => `${name}: ${(percent * 100).toFixed(0)}%`}
                outerRadius={80}
                fill="#8884d8"
                dataKey="count"
              >
                {stats.byRisk.map((entry, index) => (
                  <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                ))}
              </Pie>
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
            </PieChart>
          </ResponsiveContainer>
        </div>

        {/* Top Vendors */}
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h3 className="text-lg font-semibold text-white mb-4 flex items-center gap-2">
            <Server size={20} />
            Top Vendors
          </h3>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={stats.byVendor.slice(0, 10)}>
              <XAxis
                dataKey="vendor"
                stroke="#9ca3af"
                angle={-45}
                textAnchor="end"
                height={80}
              />
              <YAxis stroke="#9ca3af" />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Bar dataKey="count" fill="#3b82f6" />
            </BarChart>
          </ResponsiveContainer>
        </div>

        {/* Top Countries */}
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h3 className="text-lg font-semibold text-white mb-4 flex items-center gap-2">
            <Globe size={20} />
            Top Countries
          </h3>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={stats.byCountry.slice(0, 10)}>
              <XAxis
                dataKey="country"
                stroke="#9ca3af"
                angle={-45}
                textAnchor="end"
                height={80}
              />
              <YAxis stroke="#9ca3af" />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Bar dataKey="count" fill="#10b981" />
            </BarChart>
          </ResponsiveContainer>
        </div>

        {/* Top Ports */}
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h3 className="text-lg font-semibold text-white mb-4 flex items-center gap-2">
            <Activity size={20} />
            Common Ports
          </h3>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={stats.byPort.slice(0, 10)}>
              <XAxis dataKey="port" stroke="#9ca3af" />
              <YAxis stroke="#9ca3af" />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Bar dataKey="count" fill="#f59e0b" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* Source Distribution */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h3 className="text-lg font-semibold text-white mb-4 flex items-center gap-2">
          <MapPin size={20} />
          Discovery Sources
        </h3>
        <ResponsiveContainer width="100%" height={200}>
          <BarChart data={stats.bySource}>
            <XAxis dataKey="source" stroke="#9ca3af" />
            <YAxis stroke="#9ca3af" />
            <Tooltip
              contentStyle={{
                backgroundColor: '#1e293b',
                border: '1px solid #334155',
                color: '#fff',
              }}
            />
            <Bar dataKey="count" fill="#8b5cf6" />
          </BarChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}
