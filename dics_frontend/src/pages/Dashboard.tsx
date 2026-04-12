import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { StatCard } from '../components/StatCard';
import { RiskBadge } from '../components/RiskBadge';
import { DataTable } from '../components/DataTable';
import { WhatsAppAlertButton } from '../components/WhatsAppAlertButton';
import { GlobalMap } from '../components/GlobalMap';
import { summaryApi, deviceApi, mlApi } from '../api';
import type { SummaryDto, Device } from '../types';
import {
  Server,
  AlertTriangle,
  Shield,
  TrendingUp,
  ArrowRight,
  RefreshCw,
  Brain,
} from 'lucide-react';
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

const COLORS = ['#10b981', '#f59e0b', '#ef4444'];

export function Dashboard() {
  const [summary, setSummary] = useState<SummaryDto | null>(null);
  const [devices, setDevices] = useState<Device[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastScanTime, setLastScanTime] = useState<Date | null>(null);
  const [modelAvailable, setModelAvailable] = useState<boolean | null>(null);

  useEffect(() => {
    loadData();
    checkMLStatus();
    // Refresh every 30 seconds
    const interval = setInterval(() => {
      loadData();
      checkMLStatus();
    }, 30000);
    return () => clearInterval(interval);
  }, []);

  const checkMLStatus = async () => {
    try {
      // Use lightweight status endpoint for frequent polling
      const status = await mlApi.getStatus();
      setModelAvailable(status.model_available);
    } catch (err) {
      setModelAvailable(false);
      console.error('Failed to check ML status:', err);
    }
  };

  const loadData = async () => {
    setLoading(true);
    setError(null);
    try {
      console.log('[Dashboard] Loading data...');
      const [summaryData, devicesData] = await Promise.all([
        summaryApi.getSummary(),
        deviceApi.getAll(),
      ]);
      
      console.log('[Dashboard] Summary data:', summaryData);
      console.log('[Dashboard] Devices data:', devicesData.length, 'devices');
      
      setSummary(summaryData);
      setDevices(devicesData);

      // Calculate last scan time from most recent lastSeen
      if (devicesData.length > 0) {
        const mostRecent = devicesData
          .map((d) => (d.lastSeen ? new Date(d.lastSeen).getTime() : 0))
          .reduce((a, b) => Math.max(a, b), 0);
        if (mostRecent > 0) {
          setLastScanTime(new Date(mostRecent));
        }
      }
    } catch (error: any) {
      const errorMessage = error.response?.data?.message || error.message || 'Failed to load dashboard data';
      console.error('[Dashboard] Error loading data:', error);
      setError(errorMessage);
    } finally {
      setLoading(false);
    }
  };

  // Normalize risk levels to uppercase for consistent comparison
  // Handle null/undefined riskLevel by calculating from riskScore if available
  // Ensure no device is counted in multiple categories (no overlapping)
  const devicesWithRiskLevel = devices.map((d) => {
    let riskLevel: string = d.riskLevel || '';
    
    // Normalize existing riskLevel to uppercase
    if (riskLevel) {
      riskLevel = riskLevel.toUpperCase().trim();
    }
    
    // If riskLevel is missing or invalid, calculate from riskScore
    if (!riskLevel || !['HIGH', 'MEDIUM', 'LOW'].includes(riskLevel)) {
      if (d.riskScore !== undefined && d.riskScore !== null) {
        // Calculate risk level from risk score using same logic as backend
        if (d.riskScore >= 75) riskLevel = 'HIGH';
        else if (d.riskScore >= 45) riskLevel = 'MEDIUM';
        else riskLevel = 'LOW';
      } else {
        // Default to LOW if no risk score or level available
        riskLevel = 'LOW';
      }
    }
    
    return { ...d, riskLevel };
  });

  const highRiskDevices = devicesWithRiskLevel.filter((d) => d.riskLevel === 'HIGH');
  const mediumRiskDevices = devicesWithRiskLevel.filter((d) => d.riskLevel === 'MEDIUM');
  const lowRiskDevices = devicesWithRiskLevel.filter((d) => d.riskLevel === 'LOW');

  // Ensure no overlapping counts - each device should only be in one category
  const totalDevicesWithRisk = highRiskDevices.length + mediumRiskDevices.length + lowRiskDevices.length;
  
  const riskDistribution = [
    { name: 'Low', value: lowRiskDevices.length, color: COLORS[0] },
    { name: 'Medium', value: mediumRiskDevices.length, color: COLORS[1] },
    { name: 'High', value: highRiskDevices.length, color: COLORS[2] },
  ].filter((item) => item.value > 0 || totalDevicesWithRisk === 0); // Only show categories with values, or show all if no devices

  const topRiskyDevices = [...devicesWithRiskLevel]
    .sort((a, b) => (b.riskScore || 0) - (a.riskScore || 0))
    .slice(0, 5);

  const riskScoreData = devices
    .filter((d) => d.riskScore !== undefined)
    .map((d) => ({
      ip: d.ip.substring(d.ip.lastIndexOf('.') + 1),
      score: d.riskScore || 0,
    }))
    .slice(0, 10);

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="text-gray-400">Loading dashboard...</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-3xl font-bold text-white">Dashboard</h1>
          <p className="text-gray-400 mt-1">
            Security overview and risk analysis
          </p>
        </div>
        <div className="flex items-center gap-3">
          <button
            onClick={loadData}
            disabled={loading}
            className="inline-flex items-center gap-2 px-4 py-2 bg-dark-surface border border-dark-border hover:bg-dark-bg text-white rounded-lg transition-colors disabled:opacity-50"
            title="Refresh data"
          >
            <RefreshCw size={18} className={loading ? 'animate-spin' : ''} />
            Refresh
          </button>
          <WhatsAppAlertButton highRiskDevices={highRiskDevices} />
        </div>
      </div>

      {error && (
        <div className="bg-red-900/20 border border-red-600 rounded-lg p-4 text-red-400">
          <p className="font-semibold">Error loading data:</p>
          <p className="text-sm mt-1">{error}</p>
          <button
            onClick={loadData}
            className="mt-2 text-sm underline hover:text-red-300"
          >
            Try again
          </button>
        </div>
      )}

      {/* Stats Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        <StatCard
          title="Total Devices"
          value={summary?.totalDevices ?? devices.length}
          icon={<Server size={24} />}
          subtitle={lastScanTime ? `Last scan: ${lastScanTime.toLocaleTimeString()}` : undefined}
        />
        <StatCard
          title="High Risk Devices"
          value={summary?.highRiskCount ?? highRiskDevices.length}
          icon={<AlertTriangle size={24} className="text-red-500" />}
          subtitle={`${highRiskDevices.length} require immediate attention`}
        />
        <StatCard
          title="Total CVEs"
          value={summary?.totalCves ?? devices.reduce((sum, d) => sum + (d.cveCount || 0), 0)}
          icon={<Shield size={24} />}
        />
        <StatCard
          title="Risk Score Avg"
          value={
            devices.length > 0
              ? (
                  devices.reduce((sum, d) => sum + (d.riskScore || 0), 0) /
                  devices.length
                ).toFixed(1)
              : '0.0'
          }
          icon={<TrendingUp size={24} />}
        />
        <StatCard
          title="ML Model Status"
          value={modelAvailable === null ? 'Checking...' : modelAvailable ? 'Available' : 'Unavailable'}
          icon={<Brain size={24} className={modelAvailable ? 'text-purple-500' : 'text-gray-500'} />}
          subtitle={modelAvailable ? 'Ready for analysis' : 'Start TF Serving'}
        />
      </div>

      {/* Shodan Map */}
      {devices.filter((d) => d.source === 'shodan' && d.geoLat && d.geoLon).length > 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h2 className="text-lg font-semibold text-white mb-2">Shodan Exposure Map</h2>
          <p className="text-xs text-gray-400 mb-4">
            Visualizing Shodan-discovered hosts with their open ports and services. (Mapbox)
          </p>
          <GlobalMap
            devices={devices.filter((d) => d.source === 'shodan' && d.geoLat && d.geoLon)}
            height="420px"
            showHeatmap={false}
            showClusters={true}
          />
        </div>
      )}

      {/* Charts Row */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Risk Distribution Pie Chart */}
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h2 className="text-lg font-semibold text-white mb-4">
            Risk Distribution
          </h2>
          <ResponsiveContainer width="100%" height={300}>
            <PieChart>
              <Pie
                data={riskDistribution}
                cx="50%"
                cy="50%"
                labelLine={false}
                label={({ name, percent }) =>
                  `${name}: ${(percent * 100).toFixed(0)}%`
                }
                outerRadius={80}
                fill="#8884d8"
                dataKey="value"
              >
                {riskDistribution.map((entry, index) => (
                  <Cell key={`cell-${index}`} fill={entry.color} />
                ))}
              </Pie>
              <Tooltip />
            </PieChart>
          </ResponsiveContainer>
        </div>

        {/* Risk Score Bar Chart */}
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h2 className="text-lg font-semibold text-white mb-4">
            Top Risk Scores
          </h2>
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={riskScoreData}>
              <XAxis dataKey="ip" stroke="#9ca3af" />
              <YAxis stroke="#9ca3af" />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Bar dataKey="score" fill="#ef4444" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* Top Risky Devices Table */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="flex justify-between items-center mb-4">
          <h2 className="text-lg font-semibold text-white">Top Risky Devices</h2>
          <Link
            to="/devices"
            className="text-blue-400 hover:text-blue-300 text-sm flex items-center gap-1"
          >
            View All <ArrowRight size={16} />
          </Link>
        </div>
        <DataTable
          data={topRiskyDevices}
          columns={[
            { key: 'ip', header: 'IP Address' },
            {
              key: 'vendor',
              header: 'Vendor/Model',
              render: (d) => `${d.vendor || '-'} ${d.model || ''}`.trim() || '-',
            },
            {
              key: 'riskLevel',
              header: 'Risk Level',
              render: (d) => (
                <RiskBadge
                  riskLevel={d.riskLevel}
                  riskScore={d.riskScore}
                  pulse={d.riskLevel === 'HIGH'}
                />
              ),
            },
            {
              key: 'riskScore',
              header: 'Risk Score',
              render: (d) => (d.riskScore?.toFixed(2) || '-'),
            },
            {
              key: 'cveCount',
              header: 'CVE Count',
              render: (d) => d.cveCount || 0,
            },
            {
              key: 'lastSeen',
              header: 'Last Seen',
              render: (d) =>
                d.lastSeen
                  ? new Date(d.lastSeen).toLocaleString()
                  : '-',
            },
          ]}
        />
      </div>
    </div>
  );
}

