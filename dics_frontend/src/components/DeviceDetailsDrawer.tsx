import { X, Shield, Link2, Download, CheckCircle2, AlertTriangle, Server, MapPin, Clock, FileText, ExternalLink } from 'lucide-react';
import type { Device } from '../types';
import { apiClient } from '../api/client';
import { useState, useEffect } from 'react';

interface DeviceDetailsDrawerProps {
  device: Device | null;
  onClose: () => void;
  onVerify?: (deviceId: number) => void;
  onPredictRisk?: (deviceId: number) => void;
}

interface DeviceDetails {
  device: Device;
  cves: Array<{
    cveId: string;
    score: number;
    description: string;
  }>;
  mlAnalysis: {
    predictedLabel: string;
    confidence: number;
    riskScore: number;
  } | null;
  blockchainTimeline: Array<{
    timestamp: string;
    canonical_hash: string;
    tx_id?: string;
    blockchain_submitted_at?: string;
    segment_start?: string;
    segment_end?: string;
    producer_id?: string;
  }>;
  ports: Array<{
    port: number;
    protocol: string;
    service: string;
    banner?: string;
  }>;
  rawMetadata: any;
}

export function DeviceDetailsDrawer({ 
  device, 
  onClose, 
  onVerify,
  onPredictRisk 
}: DeviceDetailsDrawerProps) {
  const [details, setDetails] = useState<DeviceDetails | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<'overview' | 'cves' | 'blockchain' | 'raw' | 'timeline'>('overview');

  useEffect(() => {
    if (device?.id) {
      loadDeviceDetails();
    }
  }, [device?.id]);

  const loadDeviceDetails = async () => {
    if (!device?.id) return;
    
    setLoading(true);
    setError(null);
    try {
      // Use enhanced endpoint that returns device, cves, mlAnalysis, blockchainTimeline, ports, rawMetadata
      const response = await apiClient.get(`/api/device/${device.id}`);
      const data = response.data;
      
      // Transform response to match DeviceDetails interface
      const transformed: DeviceDetails = {
        device: data.device || device,
        cves: data.cves || [],
        mlAnalysis: data.mlAnalysis || null,
        blockchainTimeline: data.blockchainTimeline || [],
        ports: data.ports || [],
        rawMetadata: data.rawMetadata || data,
      };
      
      setDetails(transformed);
    } catch (err: any) {
      console.error('Failed to load device details:', err);
      setError(err.message || 'Failed to load device details');
    } finally {
      setLoading(false);
    }
  };

  const handleVerify = async () => {
    if (device?.id && onVerify) {
      onVerify(device.id);
      // Reload details after verification
      setTimeout(() => loadDeviceDetails(), 1000);
    }
  };

  const handlePredictRisk = async () => {
    if (device?.id && onPredictRisk) {
      onPredictRisk(device.id);
      // Reload details after prediction
      setTimeout(() => loadDeviceDetails(), 1000);
    }
  };

  const handleDownloadEvidence = () => {
    if (!details) return;
    
    const evidence = {
      device: details.device,
      cves: details.cves,
      mlAnalysis: details.mlAnalysis,
      blockchainTimeline: details.blockchainTimeline,
      ports: details.ports,
      metadata: details.rawMetadata,
      exportedAt: new Date().toISOString(),
      exportedBy: 'DICS Dashboard',
    };

    const blob = new Blob([JSON.stringify(evidence, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `device-${device?.ip?.replace(/\./g, '-')}-evidence-${Date.now()}.json`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  };

  const handleShowTimeline = () => {
    setActiveTab('timeline');
  };

  if (!device) return null;

  const riskScore = device.riskScore || 0;
  const riskColor = riskScore >= 75 ? '#ef4444' : riskScore >= 45 ? '#f59e0b' : '#10b981';

  return (
    <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/50 backdrop-blur-sm" onClick={onClose}>
      <div className="bg-dark-surface border border-dark-border rounded-t-lg sm:rounded-lg w-full sm:max-w-4xl max-h-[90vh] overflow-hidden flex flex-col" onClick={(e) => e.stopPropagation()}>
        {/* Header */}
        <div className="flex items-center justify-between p-6 border-b border-dark-border">
          <div className="flex items-center gap-3">
            <Server className="text-blue-500" size={24} />
            <div>
              <h2 className="text-xl font-bold text-white">{device.ip}</h2>
              <p className="text-sm text-gray-400">
                {device.vendor || 'Unknown'} {device.model || ''}
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 hover:bg-dark-bg rounded-lg transition-colors"
          >
            <X size={20} className="text-gray-400" />
          </button>
        </div>

        {/* Tabs */}
        <div className="flex border-b border-dark-border overflow-x-auto">
          {['overview', 'cves', 'blockchain', 'timeline', 'raw'].map((tab) => (
            <button
              key={tab}
              onClick={() => setActiveTab(tab as any)}
              className={`px-6 py-3 text-sm font-medium transition-colors whitespace-nowrap ${
                activeTab === tab
                  ? 'text-blue-400 border-b-2 border-blue-400'
                  : 'text-gray-400 hover:text-white'
              }`}
            >
              {tab.charAt(0).toUpperCase() + tab.slice(1)}
            </button>
          ))}
        </div>

        {/* Content */}
        <div className="flex-1 overflow-y-auto p-6">
          {loading && (
            <div className="text-center text-gray-400 py-8">Loading device details...</div>
          )}

          {error && (
            <div className="bg-red-900/20 border border-red-600 rounded-lg p-4 text-red-400 mb-4">
              {error}
              <button
                onClick={loadDeviceDetails}
                className="mt-2 text-sm underline hover:text-red-300"
              >
                Retry
              </button>
            </div>
          )}

          {!loading && !error && (
            <>
              {/* Overview Tab */}
              {activeTab === 'overview' && (
                <div className="space-y-6">
                  {/* Basic Info Grid */}
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="text-xs text-gray-500">IP Address</label>
                      <div className="text-white font-mono">{device.ip}</div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500">Risk Score</label>
                      <div className="text-white" style={{ color: riskColor }}>
                        {riskScore.toFixed(1)} ({device.riskLevel || 'Unknown'})
                      </div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500">Vendor</label>
                      <div className="text-white">{device.vendor || 'Unknown'}</div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500">Model</label>
                      <div className="text-white">{device.model || 'Unknown'}</div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500">Firmware Version</label>
                      <div className="text-white">{device.firmwareVersion || 'Unknown'}</div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500">Serial Number</label>
                      <div className="text-white">{device.serialNumber || 'Unknown'}</div>
                    </div>
                    {device.geoLat && device.geoLon && (
                      <>
                        <div>
                          <label className="text-xs text-gray-500 flex items-center gap-1">
                            <MapPin size={12} />
                            Latitude
                          </label>
                          <div className="text-white">{device.geoLat.toFixed(4)}</div>
                        </div>
                        <div>
                          <label className="text-xs text-gray-500 flex items-center gap-1">
                            <MapPin size={12} />
                            Longitude
                          </label>
                          <div className="text-white">{device.geoLon.toFixed(4)}</div>
                        </div>
                      </>
                    )}
                    <div>
                      <label className="text-xs text-gray-500">Source</label>
                      <div className="text-white">{device.source || 'Unknown'}</div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500">Blockchain Status</label>
                      <div className="text-white flex items-center gap-2">
                        {device.blockchainStatus === 'confirmed' ? (
                          <CheckCircle2 size={16} className="text-green-500" />
                        ) : (
                          <AlertTriangle size={16} className="text-yellow-500" />
                        )}
                        {device.blockchainStatus || 'pending'}
                      </div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500 flex items-center gap-1">
                        <Clock size={12} />
                        First Seen
                      </label>
                      <div className="text-white text-sm">
                        {device.firstSeen ? new Date(device.firstSeen).toLocaleString() : 'Unknown'}
                      </div>
                    </div>
                    <div>
                      <label className="text-xs text-gray-500 flex items-center gap-1">
                        <Clock size={12} />
                        Last Seen
                      </label>
                      <div className="text-white text-sm">
                        {device.lastSeen ? new Date(device.lastSeen).toLocaleString() : 'Unknown'}
                      </div>
                    </div>
                  </div>

                  {/* Ports */}
                  {details?.ports && details.ports.length > 0 && (
                    <div>
                      <h3 className="text-sm font-semibold text-white mb-2">Open Ports ({details.ports.length})</h3>
                      <div className="grid grid-cols-3 gap-2">
                        {details.ports.map((port, idx) => (
                          <div
                            key={idx}
                            className="bg-dark-bg border border-dark-border rounded p-2"
                          >
                            <div className="text-white font-mono text-sm">{port.port}/{port.protocol}</div>
                            <div className="text-xs text-gray-400">{port.service || 'Unknown'}</div>
                            {port.banner && (
                              <div className="text-xs text-gray-500 mt-1 truncate" title={port.banner}>
                                {port.banner.substring(0, 30)}...
                              </div>
                            )}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* ML Analysis */}
                  {details?.mlAnalysis && (
                    <div className="bg-dark-bg border border-dark-border rounded-lg p-4">
                      <h3 className="text-sm font-semibold text-white mb-2 flex items-center gap-2">
                        <Shield size={16} />
                        ML Risk Prediction
                      </h3>
                      <div className="grid grid-cols-2 gap-4">
                        <div>
                          <label className="text-xs text-gray-500">Predicted Label</label>
                          <div className="text-white">{details.mlAnalysis.predictedLabel}</div>
                        </div>
                        <div>
                          <label className="text-xs text-gray-500">Confidence</label>
                          <div className="text-white">
                            {(details.mlAnalysis.confidence * 100).toFixed(1)}%
                          </div>
                        </div>
                        <div>
                          <label className="text-xs text-gray-500">Risk Score</label>
                          <div className="text-white" style={{ color: riskColor }}>
                            {details.mlAnalysis.riskScore.toFixed(1)}
                          </div>
                        </div>
                      </div>
                    </div>
                  )}

                  {/* Action Buttons */}
                  <div className="flex gap-3 pt-4 border-t border-dark-border">
                    <button
                      onClick={handleVerify}
                      className="flex items-center gap-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-lg transition-colors"
                    >
                      <CheckCircle2 size={16} />
                      Verify Integrity
                    </button>
                    <button
                      onClick={handlePredictRisk}
                      className="flex items-center gap-2 px-4 py-2 bg-purple-600 hover:bg-purple-700 text-white rounded-lg transition-colors"
                    >
                      <Shield size={16} />
                      Predict Risk
                    </button>
                    <button
                      onClick={handleShowTimeline}
                      className="flex items-center gap-2 px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white rounded-lg transition-colors"
                    >
                      <Clock size={16} />
                      Show Timeline
                    </button>
                    <button
                      onClick={handleDownloadEvidence}
                      className="flex items-center gap-2 px-4 py-2 bg-green-600 hover:bg-green-700 text-white rounded-lg transition-colors"
                    >
                      <Download size={16} />
                      Export Metadata
                    </button>
                  </div>
                </div>
              )}

              {/* CVEs Tab */}
              {activeTab === 'cves' && (
                <div className="space-y-4">
                  {details?.cves && details.cves.length > 0 ? (
                    <>
                      <div className="text-sm text-gray-400 mb-4">
                        Found {details.cves.length} CVE{details.cves.length !== 1 ? 's' : ''}
                      </div>
                      {details.cves.map((cve, idx) => (
                        <div
                          key={idx}
                          className="bg-dark-bg border border-dark-border rounded-lg p-4"
                        >
                          <div className="flex items-center justify-between mb-2">
                            <div className="text-white font-mono">{cve.cveId}</div>
                            <div
                              className={`px-2 py-1 rounded text-xs ${
                                cve.score >= 7
                                  ? 'bg-red-900/30 text-red-400'
                                  : cve.score >= 4
                                  ? 'bg-yellow-900/30 text-yellow-400'
                                  : 'bg-green-900/30 text-green-400'
                              }`}
                            >
                              CVSS: {cve.score.toFixed(1)}
                            </div>
                          </div>
                          <div className="text-sm text-gray-400">{cve.description}</div>
                          <a
                            href={`https://cve.mitre.org/cgi-bin/cvename.cgi?name=${cve.cveId}`}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex items-center gap-1 mt-2 text-xs text-blue-400 hover:text-blue-300"
                          >
                            <ExternalLink size={12} />
                            View on CVE Database
                          </a>
                        </div>
                      ))}
                    </>
                  ) : (
                    <div className="text-center text-gray-400 py-8">No CVEs found</div>
                  )}
                </div>
              )}

              {/* Blockchain Tab */}
              {activeTab === 'blockchain' && (
                <div className="space-y-4">
                  {details?.blockchainTimeline && details.blockchainTimeline.length > 0 ? (
                    <>
                      <div className="text-sm text-gray-400 mb-4">
                        {details.blockchainTimeline.length} blockchain entr{details.blockchainTimeline.length !== 1 ? 'ies' : 'y'}
                      </div>
                      {details.blockchainTimeline.map((entry, idx) => (
                        <div
                          key={idx}
                          className="bg-dark-bg border border-dark-border rounded-lg p-4"
                        >
                          <div className="flex items-center gap-2 mb-2">
                            <Link2 size={16} className="text-blue-400" />
                            <div className="text-white font-mono text-sm">
                              {entry.tx_id || 'Pending'}
                            </div>
                            {entry.tx_id && (
                              <CheckCircle2 size={16} className="text-green-500" />
                            )}
                          </div>
                          <div className="text-xs text-gray-400 space-y-1">
                            <div className="font-mono break-all">
                              Hash: {entry.canonical_hash?.substring(0, 32)}...
                            </div>
                            {entry.blockchain_submitted_at && (
                              <div className="flex items-center gap-1">
                                <Clock size={12} />
                                Submitted: {new Date(entry.blockchain_submitted_at).toLocaleString()}
                              </div>
                            )}
                            {entry.producer_id && (
                              <div>Producer: {entry.producer_id}</div>
                            )}
                            {entry.segment_start && entry.segment_end && (
                              <div>
                                Segment: {new Date(entry.segment_start).toLocaleString()} - {new Date(entry.segment_end).toLocaleString()}
                              </div>
                            )}
                          </div>
                        </div>
                      ))}
                    </>
                  ) : (
                    <div className="text-center text-gray-400 py-8">No blockchain entries</div>
                  )}
                </div>
              )}

              {/* Timeline Tab */}
              {activeTab === 'timeline' && (
                <div className="space-y-4">
                  <div className="text-sm text-gray-400 mb-4">
                    Device discovery and update timeline
                  </div>
                  <div className="space-y-3">
                    {device.firstSeen && (
                      <div className="bg-dark-bg border border-dark-border rounded-lg p-4">
                        <div className="flex items-center gap-2 mb-1">
                          <CheckCircle2 size={16} className="text-green-500" />
                          <div className="text-white font-semibold">Device Discovered</div>
                        </div>
                        <div className="text-xs text-gray-400 flex items-center gap-1">
                          <Clock size={12} />
                          {new Date(device.firstSeen).toLocaleString()}
                        </div>
                        <div className="text-xs text-gray-500 mt-1">Source: {device.source || 'Unknown'}</div>
                      </div>
                    )}
                    {device.lastSeen && device.lastSeen !== device.firstSeen && (
                      <div className="bg-dark-bg border border-dark-border rounded-lg p-4">
                        <div className="flex items-center gap-2 mb-1">
                          <Clock size={16} className="text-blue-500" />
                          <div className="text-white font-semibold">Last Updated</div>
                        </div>
                        <div className="text-xs text-gray-400 flex items-center gap-1">
                          <Clock size={12} />
                          {new Date(device.lastSeen).toLocaleString()}
                        </div>
                      </div>
                    )}
                    {details?.blockchainTimeline && details.blockchainTimeline.map((entry, idx) => (
                      <div key={idx} className="bg-dark-bg border border-dark-border rounded-lg p-4">
                        <div className="flex items-center gap-2 mb-1">
                          <Link2 size={16} className="text-purple-500" />
                          <div className="text-white font-semibold">
                            Blockchain {entry.tx_id ? 'Confirmed' : 'Submitted'}
                          </div>
                        </div>
                        <div className="text-xs text-gray-400 flex items-center gap-1">
                          <Clock size={12} />
                          {entry.blockchain_submitted_at 
                            ? new Date(entry.blockchain_submitted_at).toLocaleString()
                            : new Date(entry.timestamp).toLocaleString()}
                        </div>
                        {entry.tx_id && (
                          <div className="text-xs text-gray-500 mt-1 font-mono">
                            TX ID: {entry.tx_id.substring(0, 16)}...
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Raw Metadata Tab */}
              {activeTab === 'raw' && (
                <div className="bg-dark-bg border border-dark-border rounded-lg p-4">
                  <div className="flex items-center justify-between mb-2">
                    <h3 className="text-sm font-semibold text-white flex items-center gap-2">
                      <FileText size={16} />
                      Raw Metadata JSON
                    </h3>
                    <button
                      onClick={handleDownloadEvidence}
                      className="text-xs text-blue-400 hover:text-blue-300 flex items-center gap-1"
                    >
                      <Download size={12} />
                      Download
                    </button>
                  </div>
                  <pre className="text-xs text-gray-300 overflow-auto max-h-96 bg-black/30 p-3 rounded">
                    {JSON.stringify(details?.rawMetadata || device, null, 2)}
                  </pre>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
