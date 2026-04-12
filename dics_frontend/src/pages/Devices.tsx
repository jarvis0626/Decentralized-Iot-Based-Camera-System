import { useEffect, useState } from 'react';
import { deviceApi, mlApi } from '../api';
import { DataTable } from '../components/DataTable';
import { DeviceDetailModal } from '../components/DeviceDetailModal';
import { WhatsAppAlertButton } from '../components/WhatsAppAlertButton';
import { RiskBadge } from '../components/RiskBadge';
import type { Device } from '../types';
import type { MLPredictionResponse } from '../api/ml';
import { Search, Filter, Brain, Sparkles, AlertTriangle } from 'lucide-react';

export function Devices() {
  const [devices, setDevices] = useState<Device[]>([]);
  const [filteredDevices, setFilteredDevices] = useState<Device[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedDevice, setSelectedDevice] = useState<Device | null>(null);
  const [searchTerm, setSearchTerm] = useState('');
  const [riskFilter, setRiskFilter] = useState<'ALL' | 'HIGH' | 'MEDIUM' | 'LOW'>('ALL');
  const [mlPredictions, setMlPredictions] = useState<Map<number, MLPredictionResponse>>(new Map());
  const [analyzingDevice, setAnalyzingDevice] = useState<number | null>(null);
  const [modelAvailable, setModelAvailable] = useState<boolean | null>(null);
  const [bulkAnalyzing, setBulkAnalyzing] = useState(false);

  useEffect(() => {
    loadDevices();
    checkModelStatus();
  }, []);

  const checkModelStatus = async () => {
    try {
      const status = await mlApi.getStatus();
      setModelAvailable(status.model_available);
    } catch (err) {
      setModelAvailable(false);
    }
  };

  const analyzeDeviceWithML = async (device: Device) => {
    if (!modelAvailable) {
      alert('Device vulnerability prediction is not available. Use PCAP Analysis or Continuous Monitoring for threat detection.');
      return;
    }

    setAnalyzingDevice(device.id || 0);
    try {
      const prediction = await mlApi.predict({
        device_id: device.ip || `device-${device.id}`,
        ip_address: device.ip,
        vendor: device.vendor || '',
        model: device.model || '',
        firmware_version: device.firmwareVersion || '',
        firmware_age_days: device.firmwareAgeDays || 0,
        open_ports: device.ports?.length || 0,
        cve_count: device.cveCount || 0,
        // pass risk_score hint derived from existing riskScore
        risk_score: device.riskScore || 0,
        max_cvss_score: 0.0,
        port_list: device.ports?.map(p => p.port) || [],
      });

      if (prediction.success && device.id) {
        setMlPredictions(new Map(mlPredictions.set(device.id, prediction)));
      }
    } catch (err: any) {
      console.error('ML prediction failed:', err);
      alert(err.response?.data?.message || 'Failed to analyze device with ML');
    } finally {
      setAnalyzingDevice(null);
    }
  };

  const analyzeAllVisible = async () => {
    if (!modelAvailable) {
      alert('ML model unavailable. Please start the ML service or refresh status.');
      return;
    }
    setBulkAnalyzing(true);
    try {
      for (const d of filteredDevices) {
        await analyzeDeviceWithML(d);
      }
    } finally {
      setBulkAnalyzing(false);
    }
  };

  useEffect(() => {
    filterDevices();
  }, [devices, searchTerm, riskFilter]);

  const loadDevices = async () => {
    try {
      const data = await deviceApi.getAll();
      setDevices(data);
    } catch (error) {
      console.error('Failed to load devices:', error);
    } finally {
      setLoading(false);
    }
  };

  const filterDevices = () => {
    let filtered = [...devices];

    // Search filter
    if (searchTerm) {
      const term = searchTerm.toLowerCase();
      filtered = filtered.filter(
        (d) =>
          d.ip?.toLowerCase().includes(term) ||
          d.vendor?.toLowerCase().includes(term) ||
          d.model?.toLowerCase().includes(term) ||
          d.manufacturer?.toLowerCase().includes(term)
      );
    }

    // Risk filter - case-insensitive comparison
    if (riskFilter !== 'ALL') {
      filtered = filtered.filter((d) => {
        // If device has no riskLevel, calculate from riskScore
        let deviceRiskLevel = d.riskLevel;
        if (!deviceRiskLevel && d.riskScore != null) {
          if (d.riskScore >= 75) deviceRiskLevel = 'HIGH';
          else if (d.riskScore >= 45) deviceRiskLevel = 'MEDIUM';
          else deviceRiskLevel = 'LOW';
        }
        
        if (!deviceRiskLevel) return false;
        
        // Normalize both values to uppercase for comparison
        const deviceRisk = deviceRiskLevel.toUpperCase();
        const filterRisk = riskFilter.toUpperCase();
        return deviceRisk === filterRisk;
      });
    }

    setFilteredDevices(filtered);
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="text-gray-400">Loading devices...</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-3xl font-bold text-white">Devices</h1>
          <p className="text-gray-400 mt-1">
            {devices.length} devices discovered
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={analyzeAllVisible}
            disabled={bulkAnalyzing || !modelAvailable || filteredDevices.length === 0}
            className="px-3 py-2 text-sm bg-purple-600 hover:bg-purple-700 text-white rounded border border-purple-500/50 disabled:opacity-50 disabled:cursor-not-allowed"
            title="Run ML CVE threat analysis on all visible devices"
          >
            {bulkAnalyzing ? 'Analyzing visible...' : 'Analyze visible devices'}
          </button>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
        <div className="flex gap-4 items-center">
          <div className="flex-1 relative">
            <Search
              size={20}
              className="absolute left-3 top-1/2 transform -translate-y-1/2 text-gray-400"
            />
            <input
              type="text"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Search by IP, vendor, model..."
              className="w-full pl-10 pr-4 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500"
            />
          </div>
          <div className="flex items-center gap-2">
            <Filter size={20} className="text-gray-400" />
            <select
              value={riskFilter}
              onChange={(e) =>
                setRiskFilter(e.target.value as 'ALL' | 'HIGH' | 'MEDIUM' | 'LOW')
              }
              className="px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
            >
              <option value="ALL">All Risk Levels</option>
              <option value="HIGH">High Risk</option>
              <option value="MEDIUM">Medium Risk</option>
              <option value="LOW">Low Risk</option>
            </select>
          </div>
        </div>
      </div>

      {/* Devices Table */}
      <DataTable
        data={filteredDevices}
        columns={[
          { key: 'ip', header: 'IP Address' },
          {
            key: 'vendor',
            header: 'Vendor/Model',
            render: (d) => `${d.vendor || d.manufacturer || '-'} ${d.model || ''}`.trim() || '-',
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
            key: 'mlPrediction',
            header: 'ML CVE Threat',
            render: (d) => {
              const prediction = d.id ? mlPredictions.get(d.id) : null;
              const isAnalyzing = analyzingDevice === d.id;
              
              if (isAnalyzing) {
                return (
                  <div className="flex items-center gap-2 text-purple-400">
                    <Sparkles className="animate-pulse" size={16} />
                    <span className="text-xs">Analyzing...</span>
                  </div>
                );
              }
              
              if (prediction && prediction.predictions.length > 0) {
                const pred = prediction.predictions[0];
                const threatLabel = pred.predicted_label.toLowerCase();
                let color = 'text-gray-400';
                if (threatLabel.includes('ddos') || threatLabel.includes('c&c') || threatLabel.includes('botnet')) {
                  color = 'text-red-400';
                } else if (threatLabel.includes('portscan')) {
                  color = 'text-yellow-400';
                } else if (threatLabel.includes('benign')) {
                  color = 'text-green-400';
                }
                
                return (
                  <div className="flex items-center gap-2">
                    <Brain size={16} className={color} />
                    <span className={`text-xs ${color}`}>
                      {pred.predicted_label} ({(pred.confidence * 100).toFixed(0)}%)
                      <span className="text-gray-500 ml-1">
                        • uses CVE count {d.cveCount || 0} & risk {d.riskScore?.toFixed(1) ?? '0'}
                      </span>
                    </span>
                  </div>
                );
              }
              
              return (
                <button
                  onClick={(e) => {
                    e.stopPropagation();
                    analyzeDeviceWithML(d);
                  }}
                  disabled={!modelAvailable}
                  className="flex items-center gap-1 px-2 py-1 text-xs bg-purple-600/20 hover:bg-purple-600/30 text-purple-400 rounded border border-purple-500/50 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
                  title={modelAvailable ? 'Analyze CVE threat (uses CVE count + risk score)' : 'ML model unavailable'}
                >
                  <Brain size={14} />
                  Analyze CVE threat
                </button>
              );
            },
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
        onRowClick={(device) => setSelectedDevice(device)}
        emptyMessage="No devices found"
      />

      {/* Device Detail Modal */}
      {selectedDevice && (
        <DeviceDetailModal
          device={selectedDevice}
          mlPrediction={selectedDevice.id ? mlPredictions.get(selectedDevice.id) : undefined}
          onAnalyzeWithML={() => analyzeDeviceWithML(selectedDevice)}
          isAnalyzing={analyzingDevice === selectedDevice.id}
          modelAvailable={modelAvailable}
          onClose={() => setSelectedDevice(null)}
        />
      )}
    </div>
  );
}

