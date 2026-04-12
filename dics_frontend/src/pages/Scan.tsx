import { useState } from 'react';
import { scanApi, deviceApi } from '../api';
import { DataTable } from '../components/DataTable';
import { RiskBadge } from '../components/RiskBadge';
import type { Device } from '../types';
import { Play, Loader2 } from 'lucide-react';

export function Scan() {
  const [target, setTarget] = useState('');
  const [scanType, setScanType] = useState<'nmap' | 'masscan' | 'full' | 'auto' | 'shodan' | 'global'>('auto');
  const [loading, setLoading] = useState(false);
  const [results, setResults] = useState<Device[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [scanCompleted, setScanCompleted] = useState(false);
  
  // Shodan scan fields
  const [shodanQuery, setShodanQuery] = useState('port:554 country:IN');
  const [shodanMaxResults, setShodanMaxResults] = useState(100);
  
  // Global scan fields
  const [globalTargets, setGlobalTargets] = useState('');
  const [globalPorts, setGlobalPorts] = useState('80,443,554,22,23,3389,8080,8000-9000');
  const [globalRate, setGlobalRate] = useState(1000);

  const handleScan = async () => {
    if (!target.trim() && scanType !== 'auto' && scanType !== 'shodan' && scanType !== 'global') {
      setError('Please enter a target IP or CIDR');
      return;
    }
    
    if (scanType === 'shodan' && !shodanQuery.trim()) {
      setError('Please enter a Shodan query string');
      return;
    }
    
    // Global scan doesn't require targets - will scan random global IPs if empty (like Shodan)

    setLoading(true);
    setError(null);
    setResults([]);
    setScanCompleted(false);

    try {
      let devices: Device[] = [];

      switch (scanType) {
        case 'auto':
          devices = await deviceApi.discoverAuto();
          break;
        case 'nmap':
          devices = await scanApi.nmapScan(target);
          break;
        case 'masscan':
          // Masscan now returns Device objects with basic info
          devices = await scanApi.masscanHosts(target);
          break;
        case 'full':
          devices = await scanApi.fullScan(target);
          break;
        case 'shodan':
          devices = await scanApi.shodanScan(shodanQuery, shodanMaxResults);
          break;
        case 'global':
          devices = await scanApi.globalScan(globalTargets, globalPorts, globalRate);
          break;
      }

      setResults(devices);
      setScanCompleted(true);
    } catch (err: any) {
      const errorMessage = err.response?.data?.error || err.response?.data?.message || err.message || 'Scan failed';
      setError(errorMessage);
      setScanCompleted(true);
      console.error('Scan error:', err);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-white">Network Scan</h1>
        <p className="text-gray-400 mt-1">
          Discover and scan IoT devices on your network with real-time blockchain tracking
        </p>
      </div>

      {/* Scan Form */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="space-y-4">
          <div>
            <label className="block text-sm text-gray-400 mb-2">Scan Type</label>
            <select
              value={scanType}
              onChange={(e) =>
                setScanType(e.target.value as 'nmap' | 'masscan' | 'full' | 'auto' | 'shodan' | 'global')
              }
              className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
            >
              <option value="auto">Auto Discovery (Detect Subnet)</option>
              <option value="nmap">Nmap Deep Scan</option>
              <option value="masscan">Masscan Fast Host Discovery</option>
              <option value="full">Full Scan (Masscan + Nmap)</option>
              <option value="shodan">Shodan Scan</option>
              <option value="global">Global Scan</option>
            </select>
          </div>

          {/* Shodan Scan Fields */}
          {scanType === 'shodan' && (
            <>
              <div>
                <label className="block text-sm text-gray-400 mb-2">
                  Query String (IP, CIDR, or Shodan Query)
                </label>
                <input
                  type="text"
                  value={shodanQuery}
                  onChange={(e) => setShodanQuery(e.target.value)}
                  placeholder="port:554 country:IN or 1.2.3.0/24 or 1.2.3.4"
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono"
                />
                <p className="text-xs text-gray-500 mt-1">
                  Examples: "port:554", "1.2.3.4", "1.2.3.0/24", "1.2.3.0/24 port:554", "country:IN product:camera"
                </p>
              </div>
              <div>
                <label className="block text-sm text-gray-400 mb-2">
                  Max Results
                </label>
                <input
                  type="number"
                  value={shodanMaxResults}
                  onChange={(e) => setShodanMaxResults(parseInt(e.target.value) || 100)}
                  min="1"
                  max="1000"
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500"
                />
              </div>
            </>
          )}

          {/* Global Scan Fields */}
          {scanType === 'global' && (
            <>
              <div>
                <label className="block text-sm text-gray-400 mb-2">
                  Target Ranges (Optional - leave empty to scan random global IPs like Shodan)
                </label>
                <textarea
                  value={globalTargets}
                  onChange={(e) => setGlobalTargets(e.target.value)}
                  placeholder="Leave empty to scan random global IP ranges (like Shodan)&#10;Or specify ranges: 1.2.3.0/24, 103.x.x.x/20"
                  rows={3}
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono"
                />
                <p className="text-xs text-gray-500 mt-1">
                  💡 Leave empty to scan random global IP ranges across the internet (no IPs needed!)
                </p>
              </div>
              <div>
                <label className="block text-sm text-gray-400 mb-2">
                  Ports
                </label>
                <input
                  type="text"
                  value={globalPorts}
                  onChange={(e) => setGlobalPorts(e.target.value)}
                  placeholder="1-65535 or 80,443,554"
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono"
                />
              </div>
              <div>
                <label className="block text-sm text-gray-400 mb-2">
                  Rate (packets/sec)
                </label>
                <input
                  type="number"
                  value={globalRate}
                  onChange={(e) => setGlobalRate(parseInt(e.target.value) || 500)}
                  min="1"
                  max="10000"
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500"
                />
              </div>
            </>
          )}

          {/* Regular Target Field (for nmap, masscan, full) */}
          {scanType !== 'auto' && scanType !== 'shodan' && scanType !== 'global' && (
            <div>
              <label className="block text-sm text-gray-400 mb-2">
                Target (IP or CIDR)
              </label>
              <input
                type="text"
                value={target}
                onChange={(e) => setTarget(e.target.value)}
                placeholder="e.g., 192.168.1.0/24 or 192.168.1.100"
                className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono"
              />
            </div>
          )}

          {error && (
            <div className="bg-red-900/20 border border-red-600 rounded p-3 text-red-400 text-sm">
              {error}
            </div>
          )}

          <button
            onClick={handleScan}
            disabled={loading}
            className="inline-flex items-center gap-2 px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading ? (
              <>
                <Loader2 size={20} className="animate-spin" />
                Scanning...
              </>
            ) : (
              <>
                <Play size={20} />
                Start Scan
              </>
            )}
          </button>
        </div>
      </div>

      {/* Results */}
      {scanCompleted && results.length > 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
              <h2 className="text-lg font-semibold text-white mb-4">
            Scan Results ({results.length} device{results.length !== 1 ? 's' : ''})
          </h2>
          <DataTable
            data={results}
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
                    pulse={d.riskLevel?.toUpperCase() === 'HIGH'}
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
                key: 'ports',
                header: 'Open Ports',
                render: (d) => d.ports?.length || 0,
              },
            ]}
          />
        </div>
      )}

      {/* No Devices Found Message */}
      {scanCompleted && !loading && results.length === 0 && !error && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-8">
          <div className="text-center">
            <div className="inline-flex items-center justify-center w-16 h-16 rounded-full bg-gray-700 mb-4">
              <svg
                className="w-8 h-8 text-gray-400"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={2}
                  d="M9.172 16.172a4 4 0 015.656 0M9 10h.01M15 10h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"
                />
              </svg>
            </div>
            <h3 className="text-xl font-semibold text-white mb-2">
              No CCTV Devices Found
            </h3>
            <p className="text-gray-400 mb-4">
              The scan completed successfully, but no CCTV or IoT devices were discovered on the target network.
            </p>
            <p className="text-sm text-gray-500">
              Try scanning a different network range or check your network configuration.
            </p>
          </div>
        </div>
      )}
    </div>
  );
}

