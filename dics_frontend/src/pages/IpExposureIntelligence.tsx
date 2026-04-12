import { useState, useEffect } from 'react';
import { cidrIntelligenceApi } from '../api';
import { DataTable } from '../components/DataTable';
import { RiskBadge } from '../components/RiskBadge';
import { GlobalMap } from '../components/GlobalMap';
import type { IpExposureData, CidrIntelligenceResult } from '../types';
import { 
  Search, 
  Loader2, 
  MapPin, 
  Globe, 
  Shield, 
  Download,
  Filter,
  X
} from 'lucide-react';

export function IpExposureIntelligence() {
  const [cidrRanges, setCidrRanges] = useState('');
  const [maxIpsPerRange, setMaxIpsPerRange] = useState(50);
  const [ports, setPorts] = useState('80,443,554,22,23,3389,8000-9000');
  const [loading, setLoading] = useState(false);
  const [results, setResults] = useState<IpExposureData[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [totalAnalyzed, setTotalAnalyzed] = useState(0);
  
  // Filters
  const [filterCountry, setFilterCountry] = useState('');
  const [filterRiskLevel, setFilterRiskLevel] = useState('');
  const [filterIsp, setFilterIsp] = useState('');
  const [showFilters, setShowFilters] = useState(false);

  // Get unique values for filters
  const countries = Array.from(new Set(results.map(r => r.country).filter(Boolean))).sort();
  const isps = Array.from(new Set(results.map(r => r.isp).filter(Boolean))).sort();
  const riskLevels = Array.from(new Set(results.map(r => r.riskLevel).filter(Boolean))).sort();
  const asns = Array.from(new Set(results.map(r => r.asn).filter(Boolean))).sort();

  const countBy = (values: (string | undefined)[]) => {
    const map = new Map<string, number>();
    values.filter(Boolean).forEach(v => map.set(v as string, (map.get(v as string) || 0) + 1));
    return Array.from(map.entries()).sort((a, b) => b[1] - a[1]);
  };

  const topCountries = countBy(results.map(r => r.country)).slice(0, 5);
  const topIsps = countBy(results.map(r => r.isp || r.organization)).slice(0, 5);
  const topAsns = countBy(results.map(r => r.asn)).slice(0, 5);

  // Filter results
  const filteredResults = results.filter(result => {
    if (filterCountry && result.country !== filterCountry) return false;
    if (filterRiskLevel && result.riskLevel !== filterRiskLevel) return false;
    if (filterIsp && result.isp !== filterIsp) return false;
    return true;
  });

  const handleAnalyze = async () => {
    if (!cidrRanges.trim()) {
      setError('Please enter at least one CIDR range');
      return;
    }

    setLoading(true);
    setError(null);
    setResults([]);
    setTotalAnalyzed(0);

    try {
      const cidrList = cidrRanges
        .split('\n')
        .map(line => line.trim())
        .filter(line => line.length > 0);

      const response = await cidrIntelligenceApi.analyzeCidrRanges({
        cidrRanges: cidrList,
        maxIpsPerRange,
        ports,
        scanDelayMs: 1000,
      });

      setResults(response.results);
      setTotalAnalyzed(response.totalIpsAnalyzed);
    } catch (err: any) {
      const errorMessage = err.response?.data?.error || err.message || 'Analysis failed';
      setError(errorMessage);
      console.error('CIDR intelligence error:', err);
    } finally {
      setLoading(false);
    }
  };

  const handleExport = (format: 'csv' | 'json') => {
    const data = filteredResults;
    
    if (format === 'csv') {
      const headers = ['IP', 'Country', 'City', 'ISP', 'ASN', 'Open Ports', 'Services', 'CVEs', 'Risk Score', 'Risk Level'];
      const rows = data.map(r => [
        r.ip,
        r.country || '',
        r.city || '',
        r.isp || '',
        r.asn || '',
        r.openPorts?.join(',') || '',
        r.services?.map(s => `${s.port}(${s.service || 'unknown'})`).join(',') || '',
        r.cves?.map(c => c.cveId).join(',') || '',
        r.riskScore?.toFixed(2) || '0',
        r.riskLevel || 'LOW',
      ]);
      
      const csv = [headers.join(','), ...rows.map(row => row.map(cell => `"${cell}"`).join(','))].join('\n');
      const blob = new Blob([csv], { type: 'text/csv' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `ip-exposure-intelligence-${new Date().toISOString().split('T')[0]}.csv`;
      a.click();
      URL.revokeObjectURL(url);
    } else {
      const json = JSON.stringify(data, null, 2);
      const blob = new Blob([json], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `ip-exposure-intelligence-${new Date().toISOString().split('T')[0]}.json`;
      a.click();
      URL.revokeObjectURL(url);
    }
  };

  // Convert IpExposureData to Device format for map
  const mapDevices = filteredResults
    .filter(r => r.coordinates?.lat && r.coordinates?.lon)
    .map(r => ({
      id: 0,
      ip: r.ip,
      vendor: r.isp,
      model: r.organization,
      riskScore: r.riskScore,
      riskLevel: r.riskLevel as any,
      geoLat: r.coordinates!.lat,
      geoLon: r.coordinates!.lon,
      ports: r.services?.map(s => ({
        port: s.port,
        protocol: 'tcp',
        service: s.service || 'unknown',
        banner: s.version || '',
      })),
      cveCount: r.cves?.length || 0,
    }));

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-3xl font-bold text-white">IP Exposure Intelligence</h1>
          <p className="text-gray-400 mt-1">
            OSINT-style CIDR range analysis and exposure assessment
          </p>
        </div>
        {results.length > 0 && (
          <div className="flex items-center gap-2">
            <button
              onClick={() => handleExport('csv')}
              className="inline-flex items-center gap-2 px-4 py-2 bg-dark-surface border border-dark-border hover:bg-dark-bg text-white rounded-lg transition-colors"
            >
              <Download size={18} />
              Export CSV
            </button>
            <button
              onClick={() => handleExport('json')}
              className="inline-flex items-center gap-2 px-4 py-2 bg-dark-surface border border-dark-border hover:bg-dark-bg text-white rounded-lg transition-colors"
            >
              <Download size={18} />
              Export JSON
            </button>
          </div>
        )}
      </div>

      {/* Analysis Form */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="space-y-4">
          <div>
            <label className="block text-sm text-gray-400 mb-2">
              CIDR Ranges (one per line)
            </label>
            <textarea
              value={cidrRanges}
              onChange={(e) => setCidrRanges(e.target.value)}
              placeholder="46.25.0.0/16&#10;218.76.0.0/16&#10;168.197.0.0/16"
              rows={4}
              className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono"
            />
            <p className="text-xs text-gray-500 mt-1">
              Enter CIDR ranges to analyze. Each range will be sampled (max {maxIpsPerRange} IPs per range).
            </p>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm text-gray-400 mb-2">
                Max IPs per Range
              </label>
              <input
                type="number"
                value={maxIpsPerRange}
                onChange={(e) => setMaxIpsPerRange(Math.min(100, Math.max(1, parseInt(e.target.value) || 50)))}
                min="1"
                max="100"
                className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
              />
            </div>

            <div>
              <label className="block text-sm text-gray-400 mb-2">
                Ports to Scan
              </label>
              <input
                type="text"
                value={ports}
                onChange={(e) => setPorts(e.target.value)}
                placeholder="80,443,554,22,23,3389"
                className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono"
              />
            </div>
          </div>

          {error && (
            <div className="bg-red-900/20 border border-red-600 rounded p-3 text-red-400 text-sm">
              {error}
            </div>
          )}

          <button
            onClick={handleAnalyze}
            disabled={loading}
            className="inline-flex items-center gap-2 px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading ? (
              <>
                <Loader2 size={20} className="animate-spin" />
                Analyzing...
              </>
            ) : (
              <>
                <Search size={20} />
                Start Analysis
              </>
            )}
          </button>
        </div>
      </div>

      {/* Results Summary */}
      {totalAnalyzed > 0 && (
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
            <div className="flex items-center gap-3">
              <Globe size={24} className="text-blue-500" />
              <div>
                <div className="text-2xl font-bold text-white">{totalAnalyzed}</div>
                <div className="text-sm text-gray-400">IPs Analyzed</div>
              </div>
            </div>
          </div>
          <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
            <div className="flex items-center gap-3">
              <MapPin size={24} className="text-green-500" />
              <div>
                <div className="text-2xl font-bold text-white">{filteredResults.length}</div>
                <div className="text-sm text-gray-400">Results</div>
              </div>
            </div>
          </div>
          <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
            <div className="flex items-center gap-3">
              <Shield size={24} className="text-yellow-500" />
              <div>
                <div className="text-2xl font-bold text-white">
                  {filteredResults.filter(r => r.riskLevel === 'HIGH' || r.riskLevel === 'CRITICAL').length}
                </div>
                <div className="text-sm text-gray-400">High Risk</div>
              </div>
            </div>
          </div>
          <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
            <div className="flex items-center gap-3">
              <Globe size={24} className="text-purple-500" />
              <div>
                <div className="text-2xl font-bold text-white">{countries.length}</div>
                <div className="text-sm text-gray-400">Countries</div>
              </div>
            </div>
          </div>
          <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
            <div className="flex items-center gap-3">
              <Globe size={24} className="text-sky-500" />
              <div>
                <div className="text-2xl font-bold text-white">{isps.length}</div>
                <div className="text-sm text-gray-400">ISPs / ASNs</div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Coverage & Distribution */}
      {totalAnalyzed > 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-lg font-semibold text-white">Coverage & Distribution</h2>
            <div className="text-xs text-gray-500">
              Sampled up to {maxIpsPerRange} IPs per CIDR (ethical cap)
            </div>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div>
              <h3 className="text-sm font-semibold text-gray-300 mb-2">Top Countries</h3>
              {topCountries.length > 0 ? (
                <div className="flex flex-wrap gap-2">
                  {topCountries.map(([c, n]) => (
                    <span key={c} className="px-3 py-1 bg-blue-900/30 text-blue-200 rounded-full text-xs">
                      {c} • {n}
                    </span>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-gray-500">No country data yet.</p>
              )}
            </div>
            <div>
              <h3 className="text-sm font-semibold text-gray-300 mb-2">Top ISPs / Orgs</h3>
              {topIsps.length > 0 ? (
                <div className="flex flex-wrap gap-2">
                  {topIsps.map(([c, n]) => (
                    <span key={c} className="px-3 py-1 bg-emerald-900/30 text-emerald-200 rounded-full text-xs">
                      {c} • {n}
                    </span>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-gray-500">No ISP/org data yet.</p>
              )}
            </div>
            <div>
              <h3 className="text-sm font-semibold text-gray-300 mb-2">Top ASNs</h3>
              {topAsns.length > 0 ? (
                <div className="flex flex-wrap gap-2">
                  {topAsns.map(([c, n]) => (
                    <span key={c} className="px-3 py-1 bg-purple-900/30 text-purple-200 rounded-full text-xs">
                      {c} • {n}
                    </span>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-gray-500">No ASN data yet.</p>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Filters */}
      {results.length > 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-lg font-semibold text-white flex items-center gap-2">
              <Filter size={20} />
              Filters
            </h2>
            <button
              onClick={() => setShowFilters(!showFilters)}
              className="text-gray-400 hover:text-white"
            >
              {showFilters ? <X size={20} /> : <Filter size={20} />}
            </button>
          </div>
          
          {showFilters && (
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div>
                <label className="block text-sm text-gray-400 mb-2">Country</label>
                <select
                  value={filterCountry}
                  onChange={(e) => setFilterCountry(e.target.value)}
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
                >
                  <option value="">All Countries</option>
                  {countries.map(country => (
                    <option key={country} value={country}>{country}</option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-sm text-gray-400 mb-2">Risk Level</label>
                <select
                  value={filterRiskLevel}
                  onChange={(e) => setFilterRiskLevel(e.target.value)}
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
                >
                  <option value="">All Risk Levels</option>
                  {riskLevels.map(level => (
                    <option key={level} value={level}>{level}</option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-sm text-gray-400 mb-2">ISP</label>
                <select
                  value={filterIsp}
                  onChange={(e) => setFilterIsp(e.target.value)}
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white focus:outline-none focus:border-blue-500"
                >
                  <option value="">All ISPs</option>
                  {isps.map(isp => (
                    <option key={isp} value={isp}>{isp}</option>
                  ))}
                </select>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Map View */}
      {mapDevices.length > 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h2 className="text-lg font-semibold text-white mb-4">Geographic Distribution</h2>
          <GlobalMap devices={mapDevices} height="500px" />
        </div>
      )}

      {/* Results Table */}
      {filteredResults.length > 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h2 className="text-lg font-semibold text-white mb-4">
            Analysis Results ({filteredResults.length} IPs)
          </h2>
          <DataTable
            data={filteredResults}
            columns={[
              { key: 'ip', header: 'IP Address' },
              {
                key: 'country',
                header: 'Country',
                render: (r) => (
                  <div>
                    <div className="text-white">{r.country || '-'}</div>
                    {r.city && <div className="text-xs text-gray-400">{r.city}</div>}
                  </div>
                ),
              },
              {
                key: 'isp',
                header: 'ISP / Organization',
                render: (r) => (
                  <div>
                    <div className="text-white">{r.isp || '-'}</div>
                    {r.organization && <div className="text-xs text-gray-400">{r.organization}</div>}
                    {r.asn && <div className="text-xs text-gray-500">ASN: {r.asn}</div>}
                  </div>
                ),
              },
              {
                key: 'openPorts',
                header: 'Open Ports',
                render: (r) => (
                  <div className="flex flex-wrap gap-1">
                    {r.openPorts?.slice(0, 5).map(port => (
                      <span key={port} className="px-2 py-1 bg-blue-900/30 text-blue-300 rounded text-xs">
                        {port}
                      </span>
                    ))}
                    {r.openPorts && r.openPorts.length > 5 && (
                      <span className="text-gray-500 text-xs">+{r.openPorts.length - 5}</span>
                    )}
                  </div>
                ),
              },
              {
                key: 'services',
                header: 'Services',
                render: (r) => (
                  <div className="space-y-1">
                    {r.services?.slice(0, 3).map((s, idx) => (
                      <div key={idx} className="text-xs text-gray-300">
                        {s.port}: {s.service || 'unknown'}
                        {s.version && <span className="text-gray-500"> ({s.version.substring(0, 20)})</span>}
                      </div>
                    ))}
                    {r.services && r.services.length > 3 && (
                      <div className="text-gray-500 text-xs">+{r.services.length - 3} more</div>
                    )}
                  </div>
                ),
              },
              {
                key: 'cves',
                header: 'CVEs',
                render: (r) => (
                  <div>
                    {r.cves && r.cves.length > 0 ? (
                      <div className="space-y-1">
                        {r.cves.slice(0, 2).map((cve, idx) => (
                          <div key={idx} className="text-xs">
                            <span className="text-red-400">{cve.cveId}</span>
                            {cve.severity && (
                              <span className={`ml-2 px-1 rounded ${
                                cve.severity === 'CRITICAL' ? 'bg-red-900/50 text-red-300' :
                                cve.severity === 'HIGH' ? 'bg-orange-900/50 text-orange-300' :
                                'bg-yellow-900/50 text-yellow-300'
                              }`}>
                                {cve.severity}
                              </span>
                            )}
                          </div>
                        ))}
                        {r.cves.length > 2 && (
                          <div className="text-gray-500 text-xs">+{r.cves.length - 2} more</div>
                        )}
                      </div>
                    ) : (
                      <span className="text-gray-500">-</span>
                    )}
                  </div>
                ),
              },
              {
                key: 'riskLevel',
                header: 'Risk',
                render: (r) => (
                  <RiskBadge
                    riskLevel={r.riskLevel}
                    riskScore={r.riskScore}
                    pulse={r.riskLevel === 'HIGH' || r.riskLevel === 'CRITICAL'}
                  />
                ),
              },
            ]}
          />
        </div>
      )}

      {/* Empty State (before any analysis) */}
      {!loading && results.length === 0 && totalAnalyzed === 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-12 text-center">
          <Globe size={48} className="text-gray-600 mx-auto mb-4" />
          <h3 className="text-xl font-semibold text-white mb-2">
            No Analysis Results
          </h3>
          <p className="text-gray-400">
            Enter CIDR ranges above and click "Start Analysis" to begin intelligence gathering.
          </p>
        </div>
      )}

      {/* No findings after analysis */}
      {!loading && totalAnalyzed > 0 && filteredResults.length === 0 && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-8">
          <div className="flex items-start gap-4">
            <div className="flex-shrink-0">
              <Shield size={28} className="text-gray-400" />
            </div>
            <div>
              <h3 className="text-lg font-semibold text-white mb-2">
                No exposed services detected for the sampled IPs
              </h3>
              <p className="text-gray-400 text-sm leading-6">
                We sampled up to the configured limit per CIDR and queried geolocation via ip-api (with freeipapi fallback),
                but did not find open ports or mapped CVEs for these IPs. This can happen if hosts are filtered, offline,
                not running the scanned ports, or the sampled IPs didn&apos;t include exposed devices. Try increasing the
                IP sample size (within safety limits), adjusting the port list, scanning additional CIDR ranges, or re-running
                at a different time window.
              </p>
              <div className="mt-3 text-xs text-gray-500 space-y-1">
                <div>Tips:</div>
                <div>• Increase sample size modestly (stay under the safety cap).</div>
                <div>• Broaden ports: add 8081, 8443, 8888, 37777 if relevant.</div>
                <div>• Re-scan during different hours; some hosts are offline/filtered.</div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

