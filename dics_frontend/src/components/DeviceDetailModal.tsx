import { useEffect, useState } from 'react';
import type { Device, Cve, PortInfo } from '../types';
import type { MLPredictionResponse } from '../api/ml';
import { RiskBadge } from './RiskBadge';
import { WhatsAppAlertButton } from './WhatsAppAlertButton';
import { deviceApi, cveApi } from '../api';
import { X, Brain, Sparkles, AlertTriangle, CheckCircle2 } from 'lucide-react';

interface DeviceDetailModalProps {
  device: Device | null;
  mlPrediction?: MLPredictionResponse;
  onAnalyzeWithML?: () => void;
  isAnalyzing?: boolean;
  modelAvailable?: boolean | null;
  onClose: () => void;
}

export function DeviceDetailModal({ 
  device, 
  mlPrediction, 
  onAnalyzeWithML, 
  isAnalyzing = false,
  modelAvailable = null,
  onClose 
}: DeviceDetailModalProps) {
  const [cves, setCves] = useState<Cve[]>([]);
  const [loading, setLoading] = useState(false);
  const [snapshotUrl, setSnapshotUrl] = useState<string | null>(null);

  useEffect(() => {
    if (device?.id) {
      setLoading(true);
      cveApi
        .getByDevice(device.id)
        .then(setCves)
        .catch(console.error)
        .finally(() => setLoading(false));

      // Try to load snapshot
      deviceApi
        .getSnapshot(device.id)
        .then(setSnapshotUrl)
        .catch(() => setSnapshotUrl(null));
    }

    return () => {
      if (snapshotUrl) {
        URL.revokeObjectURL(snapshotUrl);
      }
    };
  }, [device?.id]);

  if (!device) return null;

  return (
    <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
      <div className="bg-dark-surface border border-dark-border rounded-lg max-w-4xl w-full max-h-[90vh] overflow-y-auto">
        <div className="sticky top-0 bg-dark-surface border-b border-dark-border p-6 flex justify-between items-center">
          <h2 className="text-2xl font-bold text-white">Device Details</h2>
          <div className="flex items-center gap-3">
            <WhatsAppAlertButton device={device} />
            <button
              onClick={onClose}
              className="text-gray-400 hover:text-white transition-colors"
            >
              <X size={24} />
            </button>
          </div>
        </div>

        <div className="p-6 space-y-6">
          {/* Basic Info */}
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="text-sm text-gray-400">IP Address</label>
              <p className="text-white font-mono">{device.ip}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">Risk Level</label>
              <div className="mt-1">
                <RiskBadge
                  riskLevel={device.riskLevel}
                  riskScore={device.riskScore}
                  pulse={device.riskLevel === 'HIGH'}
                />
              </div>
            </div>
            <div>
              <label className="text-sm text-gray-400">Manufacturer</label>
              <p className="text-white">{device.manufacturer || device.vendor || '-'}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">Model</label>
              <p className="text-white">{device.model || '-'}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">Firmware Version</label>
              <p className="text-white">{device.firmwareVersion || '-'}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">Serial Number</label>
              <p className="text-white font-mono">{device.serialNumber || '-'}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">MAC Address</label>
              <p className="text-white font-mono">{device.macAddress || '-'}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">RTSP URL</label>
              <p className="text-white font-mono text-sm break-all">
                {device.rtspUrl || '-'}
              </p>
            </div>
            <div>
              <label className="text-sm text-gray-400">Risk Score</label>
              <p className="text-white">{device.riskScore?.toFixed(2) || '-'}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">CVE Count</label>
              <p className="text-white">{device.cveCount || 0}</p>
            </div>
            <div>
              <label className="text-sm text-gray-400">First Seen</label>
              <p className="text-white text-sm">
                {device.firstSeen
                  ? new Date(device.firstSeen).toLocaleString()
                  : '-'}
              </p>
            </div>
            <div>
              <label className="text-sm text-gray-400">Last Seen</label>
              <p className="text-white text-sm">
                {device.lastSeen
                  ? new Date(device.lastSeen).toLocaleString()
                  : '-'}
              </p>
            </div>
          </div>

          {/* Snapshot */}
          {snapshotUrl && (
            <div>
              <label className="text-sm text-gray-400">Snapshot</label>
              <div className="mt-2">
                <img
                  src={snapshotUrl}
                  alt="Device snapshot"
                  className="max-w-md rounded border border-dark-border"
                />
              </div>
            </div>
          )}

          {/* Ports Table */}
          {device.ports && device.ports.length > 0 && (
            <div>
              <label className="text-sm text-gray-400 mb-2 block">Open Ports</label>
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead className="bg-dark-bg">
                    <tr>
                      <th className="px-4 py-2 text-left text-gray-400">Port</th>
                      <th className="px-4 py-2 text-left text-gray-400">Protocol</th>
                      <th className="px-4 py-2 text-left text-gray-400">Service</th>
                      <th className="px-4 py-2 text-left text-gray-400">Banner</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-dark-border">
                    {device.ports.map((port: PortInfo, idx: number) => (
                      <tr key={idx}>
                        <td className="px-4 py-2 text-white font-mono">{port.port}</td>
                        <td className="px-4 py-2 text-gray-300">{port.protocol}</td>
                        <td className="px-4 py-2 text-gray-300">{port.service || '-'}</td>
                        <td className="px-4 py-2 text-gray-300 text-xs max-w-xs truncate">
                          {port.banner || '-'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* Known CVEs */}
          <div className="bg-dark-bg border border-dark-border rounded-lg p-4">
            <div className="flex items-center justify-between mb-3">
              <label className="text-sm font-semibold text-gray-300">
                Known CVEs ({cves.length})
              </label>
            </div>
            {loading ? (
              <div className="text-xs text-gray-500">Loading CVEs...</div>
            ) : cves.length === 0 ? (
              <div className="text-xs text-gray-500">No CVEs mapped to this device yet.</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead className="bg-dark-surface">
                    <tr>
                      <th className="px-3 py-2 text-left text-gray-400">CVE ID</th>
                      <th className="px-3 py-2 text-left text-gray-400">Severity</th>
                      <th className="px-3 py-2 text-left text-gray-400">Score</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-dark-border">
                    {cves.map((cve) => (
                      <tr key={cve.id}>
                        <td className="px-3 py-2 text-blue-300 underline">
                          <a
                            href={`https://nvd.nist.gov/vuln/detail/${cve.cveId}`}
                            target="_blank"
                            rel="noreferrer"
                          >
                            {cve.cveId}
                          </a>
                        </td>
                        <td className="px-3 py-2 text-gray-200">{cve.severity || 'Unknown'}</td>
                        <td className="px-3 py-2 text-gray-200">{cve.score ?? '-'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* ML Prediction Section */}
          <div className="bg-dark-bg border border-dark-border rounded-lg p-4">
            <div className="flex items-center justify-between mb-3">
              <label className="text-sm font-semibold text-gray-300 flex items-center gap-2">
                <Brain size={18} className="text-purple-500" />
                ML Threat Analysis
              </label>
              {onAnalyzeWithML && (
                <button
                  onClick={onAnalyzeWithML}
                  disabled={isAnalyzing || !modelAvailable}
                  className="flex items-center gap-2 px-3 py-1.5 text-xs bg-purple-600 hover:bg-purple-700 text-white rounded border border-purple-500/50 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
                >
                  {isAnalyzing ? (
                    <>
                      <Sparkles className="animate-pulse" size={14} />
                      Analyzing...
                    </>
                  ) : (
                    <>
                      <Brain size={14} />
                      Analyze with ML
                    </>
                  )}
                </button>
              )}
            </div>
            
            {!modelAvailable && (
              <div className="text-xs text-gray-500 py-2">
                Device vulnerability prediction is not available. Use PCAP Analysis or Continuous Monitoring for threat detection.
              </div>
            )}
            {modelAvailable && (
              <div className="text-xs text-gray-400 pb-2">
                Analysis uses current CVE count ({device.cveCount || 0}) and risk score ({device.riskScore?.toFixed(1) ?? '0'}) as features.
              </div>
            )}
            
            {mlPrediction && mlPrediction.predictions.length > 0 ? (
              <div className="space-y-3">
                {mlPrediction.predictions.map((pred, idx) => {
                  const threatLabel = pred.predicted_label.toLowerCase();
                  let threatColor = 'text-gray-400';
                  let bgColor = 'bg-gray-600/20';
                  
                  if (threatLabel.includes('ddos') || threatLabel.includes('c&c') || threatLabel.includes('botnet')) {
                    threatColor = 'text-red-400';
                    bgColor = 'bg-red-600/20';
                  } else if (threatLabel.includes('portscan')) {
                    threatColor = 'text-yellow-400';
                    bgColor = 'bg-yellow-600/20';
                  } else if (threatLabel.includes('benign')) {
                    threatColor = 'text-green-400';
                    bgColor = 'bg-green-600/20';
                  }
                  
                  return (
                    <div key={idx} className={`${bgColor} border border-dark-border rounded p-3`}>
                      <div className="flex items-center justify-between mb-2">
                        <span className={`font-semibold ${threatColor}`}>
                          {pred.predicted_label}
                        </span>
                        <span className={`text-sm ${threatColor}`}>
                          {(pred.confidence * 100).toFixed(1)}% confidence
                        </span>
                      </div>
                      
                      {pred.top_predictions && pred.top_predictions.length > 0 && (
                        <div className="mt-2 space-y-1">
                          <div className="text-xs text-gray-400">Top Predictions:</div>
                          {pred.top_predictions.slice(0, 3).map((topPred, i) => (
                            <div key={i} className="flex justify-between text-xs">
                              <span className="text-gray-300">{topPred.label}</span>
                              <span className="text-gray-400">
                                {(topPred.probability * 100).toFixed(1)}%
                              </span>
                            </div>
                          ))}
                        </div>
                      )}
                      
                      {pred.recommendations && pred.recommendations.length > 0 && (
                        <div className="mt-3 pt-3 border-t border-dark-border">
                          <div className="text-xs text-gray-400 mb-2 flex items-center gap-1">
                            <AlertTriangle size={12} />
                            Recommendations:
                          </div>
                          <ul className="space-y-1">
                            {pred.recommendations.map((rec, i) => (
                              <li key={i} className="text-xs text-gray-300 flex items-start gap-2">
                                <CheckCircle2 size={10} className="text-green-400 mt-0.5 flex-shrink-0" />
                                <span>{rec}</span>
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            ) : (
              !isAnalyzing && (
                <div className="text-xs text-gray-500 py-2">
                  No ML analysis available. Click "Analyze with ML" to get threat predictions.
                </div>
              )
            )}
          </div>

          {/* CVE List */}
          <div>
            <label className="text-sm text-gray-400 mb-2 block">
              CVEs ({loading ? 'Loading...' : cves.length})
            </label>
            {cves.length > 0 ? (
              <div className="space-y-2">
                {cves.map((cve) => (
                  <div
                    key={cve.id}
                    className="bg-dark-bg border border-dark-border rounded p-3"
                  >
                    <div className="flex justify-between items-start">
                      <div>
                        <p className="text-white font-mono font-semibold">{cve.cveId}</p>
                        <p className="text-gray-400 text-sm mt-1">
                          {cve.description || 'No description available'}
                        </p>
                        {cve.severity && (
                          <span
                            className={`inline-block mt-2 px-2 py-0.5 rounded text-xs ${
                              cve.severity === 'CRITICAL' || cve.severity === 'HIGH'
                                ? 'bg-red-600 text-white'
                                : cve.severity === 'MEDIUM'
                                ? 'bg-orange-500 text-white'
                                : 'bg-yellow-500 text-black'
                            }`}
                          >
                            {cve.severity}
                          </span>
                        )}
                      </div>
                      {cve.score && (
                        <span className="text-gray-400 text-sm">Score: {cve.score}</span>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-gray-500 text-sm">No CVEs found</p>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

