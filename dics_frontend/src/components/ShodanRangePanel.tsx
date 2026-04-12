import { useMemo, useState } from 'react';
import { scanApi } from '../api';
import { useShodanScanStream } from '../hooks/useShodanScanStream';
import type { ScanJobStatus, ShodanDeviceRecord } from '../types';
import { ShodanMapIntegration } from './ShodanMapIntegration';
import { Download, Globe2, MapPin, Play, ShieldAlert } from 'lucide-react';

export function ShodanRangePanel() {
  const { connected, devices, jobs } = useShodanScanStream();
  const [cidr, setCidr] = useState('103.56.0.0/16');
  const [query, setQuery] = useState('port:554');
  const [maxResults, setMaxResults] = useState(500);
  const [mergeWithGlobal, setMergeWithGlobal] = useState(true);
  const [demoMode, setDemoMode] = useState(false);
  const [activeJobId, setActiveJobId] = useState<string | null>(null);
  const [selectedDevice, setSelectedDevice] = useState<ShodanDeviceRecord | null>(null);
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  const jobList: ScanJobStatus[] = useMemo(() => Object.values(jobs), [jobs]);
  const jobDevices = useMemo(
    () => (activeJobId ? devices.filter((d: any) => (d as any).job_id === activeJobId) : devices),
    [devices, activeJobId]
  );

  const startScan = async () => {
    setStarting(true);
    setError(null);
    setInfo(null);
    try {
      const resp = await scanApi.shodanRangeScan({
        cidr,
        query,
        max_results: maxResults,
        merge_with_global: mergeWithGlobal,
        demo: demoMode,
      });
      setActiveJobId(resp.job_id);
      setInfo(`Job ${resp.job_id} queued`);
    } catch (e: any) {
      const msg = e.response?.data?.error || e.message || 'Failed to start scan';
      setError(msg);
    } finally {
      setStarting(false);
    }
  };

  const exportCsv = () => {
    const rows = jobDevices.map((d) => [
      d.ip,
      d.vendor || '',
      d.model || '',
      (d.ports || []).join(';'),
      (d.cve_list || []).join(';'),
      d.threat_score ?? 0,
      d.last_seen || '',
    ]);
    const header = ['ip', 'vendor', 'model', 'ports', 'cves', 'threat_score', 'last_seen'];
    const csv = [header, ...rows].map((r) => r.join(',')).join('\n');
    const blob = new Blob([csv], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'shodan_devices.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  const exportGeoJson = () => {
    const features = jobDevices
      .filter((d) => d.lat != null && d.lon != null)
      .map((d) => ({
        type: 'Feature',
        geometry: {
          type: 'Point',
          coordinates: [d.lon!, d.lat!],
        },
        properties: { ip: d.ip, vendor: d.vendor, model: d.model, threat: d.threat_score },
      }));
    const geojson = { type: 'FeatureCollection', features };
    const blob = new Blob([JSON.stringify(geojson, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'shodan_devices.geojson';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="bg-dark-surface border border-dark-border rounded-xl p-6 space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-xl font-semibold text-white">Shodan Range Scan</h2>
          <p className="text-sm text-gray-400">
            Start a Shodan-sourced CIDR scan, stream results live, and export findings.
          </p>
        </div>
        <div className="text-xs text-gray-400">
          WS: <span className={connected ? 'text-green-400' : 'text-red-400'}>{connected ? 'connected' : 'offline'}</span>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div>
          <label className="text-sm text-gray-400">CIDR</label>
          <input
            value={cidr}
            onChange={(e) => setCidr(e.target.value)}
            className="w-full mt-1 px-3 py-2 bg-dark-bg border border-dark-border rounded text-white font-mono"
            placeholder="103.56.0.0/16"
          />
        </div>
        <div>
          <label className="text-sm text-gray-400">Query (optional)</label>
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            className="w-full mt-1 px-3 py-2 bg-dark-bg border border-dark-border rounded text-white font-mono"
            placeholder="port:554"
          />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="text-sm text-gray-400">Max results</label>
            <input
              type="number"
              value={maxResults}
              onChange={(e) => setMaxResults(parseInt(e.target.value) || 1000)}
              min={1}
              max={10000}
              className="w-full mt-1 px-3 py-2 bg-dark-bg border border-dark-border rounded text-white"
            />
          </div>
          <div className="flex items-center gap-2 mt-6">
            <input
              id="merge"
              type="checkbox"
              checked={mergeWithGlobal}
              onChange={(e) => setMergeWithGlobal(e.target.checked)}
              className="w-4 h-4"
            />
            <label htmlFor="merge" className="text-sm text-gray-300">
              Merge with local inventory
            </label>
          </div>
        </div>
      </div>

      <div className="flex items-center gap-4">
        <button
          onClick={startScan}
          disabled={starting}
          className="inline-flex items-center gap-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-lg disabled:opacity-50"
        >
          <Play size={16} />
          {starting ? 'Queuing...' : 'Start Shodan Range Scan'}
        </button>
        <label className="flex items-center gap-2 text-sm text-gray-300">
          <input type="checkbox" checked={demoMode} onChange={(e) => setDemoMode(e.target.checked)} />
          Demo mode (use bundled sample)
        </label>
        <div className="ml-auto flex gap-2">
          <button
            onClick={exportCsv}
            className="inline-flex items-center gap-2 px-3 py-2 bg-dark-bg border border-dark-border text-white rounded-lg"
          >
            <Download size={16} /> CSV
          </button>
          <button
            onClick={exportGeoJson}
            className="inline-flex items-center gap-2 px-3 py-2 bg-dark-bg border border-dark-border text-white rounded-lg"
          >
            <Globe2 size={16} /> GeoJSON
          </button>
        </div>
      </div>

      {error && <div className="text-red-400 text-sm bg-red-900/30 border border-red-700 rounded p-2">{error}</div>}
      {info && <div className="text-green-400 text-sm bg-green-900/20 border border-green-700 rounded p-2">{info}</div>}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <div className="lg:col-span-1 space-y-2">
          <div className="text-sm text-gray-300 font-semibold">Jobs</div>
          <div className="space-y-2 max-h-72 overflow-auto">
            {jobList.length === 0 && <div className="text-gray-500 text-sm">No jobs yet</div>}
            {jobList.map((job) => (
              <div
                key={job.job_id}
                onClick={() => setActiveJobId(job.job_id)}
                className={`p-3 rounded border cursor-pointer ${
                  job.job_id === activeJobId ? 'border-blue-500 bg-blue-500/10' : 'border-dark-border bg-dark-bg'
                }`}
              >
                <div className="flex justify-between text-sm text-white">
                  <span>{job.job_id}</span>
                  <span className="text-xs text-gray-400">{job.status}</span>
                </div>
                <div className="text-xs text-gray-400">
                  {job.cidr} • {job.processed}/{job.total_found} processed
                </div>
                {job.last_error && <div className="text-xs text-red-400 mt-1">{job.last_error}</div>}
              </div>
            ))}
          </div>
        </div>

        <div className="lg:col-span-2">
          <ShodanMapIntegration devices={jobDevices} onSelect={setSelectedDevice} height="320px" />
        </div>
      </div>

      <div className="bg-dark-bg border border-dark-border rounded-lg overflow-hidden">
        <div className="px-4 py-3 border-b border-dark-border flex items-center justify-between">
          <div className="text-sm text-gray-300">
            Live devices ({jobDevices.length}) {activeJobId ? `for ${activeJobId}` : ''}
          </div>
        </div>
        <div className="overflow-auto">
          <table className="min-w-full text-sm">
            <thead className="bg-slate-800 text-gray-300">
              <tr>
                <th className="px-3 py-2 text-left">IP</th>
                <th className="px-3 py-2 text-left">Vendor</th>
                <th className="px-3 py-2 text-left">Ports</th>
                <th className="px-3 py-2 text-left">Top CVEs</th>
                <th className="px-3 py-2 text-left">Threat</th>
                <th className="px-3 py-2 text-left">Last Seen</th>
                <th className="px-3 py-2 text-left">Actions</th>
              </tr>
            </thead>
            <tbody>
              {jobDevices.map((d, idx) => (
                <tr key={d.ip + idx} className="border-t border-dark-border hover:bg-slate-800/50">
                  <td className="px-3 py-2 font-mono text-white">{d.ip}</td>
                  <td className="px-3 py-2 text-gray-200">{`${d.vendor || ''} ${d.model || ''}`}</td>
                  <td className="px-3 py-2 text-gray-300">{(d.ports || []).join(', ')}</td>
                  <td className="px-3 py-2 text-blue-300">
                    {(d.cve_list || []).slice(0, 3).map((cve) => (
                      <a
                        key={cve}
                        className="underline mr-2"
                        href={`https://nvd.nist.gov/vuln/detail/${cve}`}
                        target="_blank"
                        rel="noreferrer"
                      >
                        {cve}
                      </a>
                    ))}
                  </td>
                  <td className="px-3 py-2">
                    <div className="flex items-center gap-2">
                      <div className="w-24 h-2 bg-slate-700 rounded">
                        <div
                          className="h-2 rounded"
                          style={{
                            width: `${Math.min(100, Math.round((d.threat_score || 0) * 100))}%`,
                            background:
                              (d.threat_score || 0) > 0.7
                                ? '#ef4444'
                                : (d.threat_score || 0) > 0.4
                                ? '#f59e0b'
                                : '#22c55e',
                          }}
                        />
                      </div>
                      <span className="text-gray-200">
                        {((d.threat_score || 0) * 100).toFixed(1)}
                      </span>
                    </div>
                  </td>
                  <td className="px-3 py-2 text-gray-400">{d.last_seen || '-'}</td>
                  <td className="px-3 py-2 flex gap-2">
                    <button
                      onClick={() => setSelectedDevice(d)}
                      className="text-xs px-2 py-1 bg-dark-border text-white rounded"
                    >
                      View raw
                    </button>
                    <button className="text-xs px-2 py-1 bg-amber-600 text-white rounded">Report</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {selectedDevice && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50">
          <div className="bg-dark-surface border border-dark-border rounded-xl p-6 max-w-3xl w-full max-h-[80vh] overflow-auto space-y-3">
            <div className="flex justify-between items-center">
              <div className="text-white font-semibold flex items-center gap-2">
                <ShieldAlert size={18} /> {selectedDevice.ip}
              </div>
              <button
                onClick={() => setSelectedDevice(null)}
                className="text-sm text-gray-400 hover:text-white px-2 py-1 border border-dark-border rounded"
              >
                Close
              </button>
            </div>
            <div className="text-sm text-gray-300 space-y-1">
              <div className="flex items-center gap-2">
                <MapPin size={14} /> {selectedDevice.city || '-'} {selectedDevice.country || ''}
              </div>
              <div>ASN: {selectedDevice.asn || '-'}</div>
              <div>ISP: {selectedDevice.isp || '-'}</div>
            </div>
            <div className="bg-slate-900 rounded p-3 text-xs text-gray-200 whitespace-pre-wrap">
              {JSON.stringify(selectedDevice, null, 2)}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

