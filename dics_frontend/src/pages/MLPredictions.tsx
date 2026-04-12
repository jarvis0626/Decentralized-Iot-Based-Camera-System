import { useState, useEffect } from 'react';
import { Brain, AlertTriangle, CheckCircle2, XCircle, Clock, RefreshCw, Upload, Play, Square, Activity, Shield, Key, Search, Target, Database } from 'lucide-react';
import { mlApi } from '../api/ml';
import { deviceApi } from '../api/devices';
import type { 
  PcapAnalysisResponse,
  PipelineStatusResponse,
  MonitoringStatusResponse,
  VulnerabilityPredictionResponse,
  ManufacturerInfo
} from '../api/ml';
import type { Device } from '../types';

type TabType = 'monitoring' | 'pcap' | 'vulnerability';

export function MLPredictions() {
  const [activeTab, setActiveTab] = useState<TabType>('monitoring');
  
  // Model status
  const [modelStatus, setModelStatus] = useState<boolean | null>(null);
  
  // PCAP analysis state
  const [pcapLoading, setPcapLoading] = useState(false);
  const [pcapFile, setPcapFile] = useState<File | null>(null);
  const [pcapResult, setPcapResult] = useState<PcapAnalysisResponse | null>(null);
  const [pcapError, setPcapError] = useState<string | null>(null);
  const [pipelineStatus, setPipelineStatus] = useState<PipelineStatusResponse | null>(null);
  const [showDetail, setShowDetail] = useState(false);
  
  // Monitoring state
  const [monitoringStatus, setMonitoringStatus] = useState<MonitoringStatusResponse | null>(null);
  const [monitoringLoading, setMonitoringLoading] = useState(false);
  const [rtspUrl, setRtspUrl] = useState('');
  const [interfaceName, setInterfaceName] = useState('');
  const [selectedDeviceId, setSelectedDeviceId] = useState<number | null>(null);
  const [availableDevices, setAvailableDevices] = useState<Array<{id: number, ip: string, vendor?: string, model?: string, rtspUrl?: string}>>([]);
  const [devicesLoading, setDevicesLoading] = useState(false);

  // Vulnerability Mapping state
  const [vulnLoading, setVulnLoading] = useState(false);
  const [vulnResult, setVulnResult] = useState<VulnerabilityPredictionResponse | null>(null);
  const [vulnError, setVulnError] = useState<string | null>(null);
  const [manufacturers, setManufacturers] = useState<ManufacturerInfo[]>([]);
  const [selectedVulnDeviceId, setSelectedVulnDeviceId] = useState<number | null>(null);
  const [vulnFormData, setVulnFormData] = useState({
    manufacturer: '',
    model: '',
    firmware: '',
    openPorts: ''
  });

  // Load devices and check model status on mount
  useEffect(() => {
    const loadAllData = async () => {
      // Check monitoring status FIRST, then model status (so we know if monitoring is active)
      await checkMonitoringStatus();
      await checkModelStatus();
      await checkPipelineStatus();
      await loadDevices();
    };
    
    loadAllData();
    loadManufacturers();
    
    // Poll status every 5 seconds for real-time updates
    // Always check monitoring status even when on other tabs to keep it running
    // Check monitoring status FIRST, then model status (so we know if monitoring is active)
    const statusInterval = setInterval(async () => {
      await checkMonitoringStatus(); // Check first to update monitoringStatus
      checkModelStatus(); // Then check model status (will use updated monitoringStatus)
    }, 5000);
    
    // Reload data when page becomes visible (user navigates back)
    const handleVisibilityChange = () => {
      if (!document.hidden) {
        loadAllData();
      }
    };
    
    document.addEventListener('visibilitychange', handleVisibilityChange);
    
    return () => {
      clearInterval(statusInterval);
      document.removeEventListener('visibilitychange', handleVisibilityChange);
    };
  }, []);

  const loadManufacturers = async () => {
    try {
      const data = await mlApi.getManufacturers();
      if (data && data.manufacturers) {
        setManufacturers(data.manufacturers);
      } else {
        console.error('Invalid manufacturers response:', data);
        setManufacturers([]);
      }
    } catch (err) {
      console.error('Failed to load manufacturers:', err);
      setManufacturers([]);
    }
  };

  const loadDevices = async () => {
    setDevicesLoading(true);
    try {
      const devices = await deviceApi.getAll();
      setAvailableDevices(devices.map(d => ({
        id: d.id!,
        ip: d.ip,
        vendor: d.vendor,
        model: d.model,
        rtspUrl: d.rtspUrl
      })));
    } catch (err) {
      console.error('Failed to load devices:', err);
    } finally {
      setDevicesLoading(false);
    }
  };

  const handleDeviceSelect = (deviceId: number | null) => {
    setSelectedDeviceId(deviceId);
    if (deviceId) {
      const device = availableDevices.find(d => d.id === deviceId);
      if (device) {
        // Use RTSP URL if available, otherwise construct from IP
        if (device.rtspUrl) {
          setRtspUrl(device.rtspUrl);
        } else {
          // Construct default RTSP URL
          setRtspUrl(`rtsp://${device.ip}:554/stream`);
        }
      }
    } else {
      setRtspUrl('');
    }
  };

  const handleVulnPredict = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!vulnFormData.manufacturer || !vulnFormData.model) {
      setVulnError('Manufacturer and Model are required');
      return;
    }

    setVulnLoading(true);
    setVulnError(null);

    try {
      const openPorts = vulnFormData.openPorts
        ? vulnFormData.openPorts.split(',').map(p => parseInt(p.trim())).filter(p => !isNaN(p))
        : undefined;

      const result = await mlApi.predictVulnerabilities(
        vulnFormData.manufacturer,
        vulnFormData.model,
        vulnFormData.firmware || undefined,
        openPorts
      );
      
      // Validate response structure to prevent render crashes
      console.log('Vulnerability prediction result:', result);
      
      // Ensure required fields exist with defaults to prevent render crashes
      const safeResult = {
        ...result,
        device: result.device || { manufacturer: vulnFormData.manufacturer, model: vulnFormData.model, firmware: null, open_ports: [] },
        risk_assessment: result.risk_assessment || { risk_score: 0, risk_level: 'Unknown', vulnerable: false },
        ml_predictions: {
          vulnerability_types: result.ml_predictions?.vulnerability_types || [],
          severity_levels: result.ml_predictions?.severity_levels || [],
          exploit_types: result.ml_predictions?.exploit_types || [],
        },
        known_vulnerabilities: Array.isArray(result.known_vulnerabilities) ? result.known_vulnerabilities : [],
        default_credentials: Array.isArray(result.default_credentials) ? result.default_credentials : [],
        recommendations: Array.isArray(result.recommendations) ? result.recommendations : [],
      };
      
      setVulnResult(safeResult);
    } catch (err: any) {
      console.error('Vulnerability prediction error:', err);
      setVulnError(err.response?.data?.message || err.message || 'Failed to predict vulnerabilities');
    } finally {
      setVulnLoading(false);
    }
  };

  const handleVulnInputChange = (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    const { name, value } = e.target;
    setVulnFormData(prev => ({ ...prev, [name]: value }));
  };

  const handleVulnDeviceSelect = (deviceId: number | null) => {
    setSelectedVulnDeviceId(deviceId);
    if (deviceId) {
      const device = availableDevices.find(d => d.id === deviceId);
      if (device) {
        // Auto-fill form with device data
        setVulnFormData({
          manufacturer: device.vendor || '',
          model: device.model || '',
          firmware: '', // Firmware not always available
          openPorts: '' // Will need to get from device.ports if available
        });
      }
    } else {
      // Clear form
      setVulnFormData({
        manufacturer: '',
        model: '',
        firmware: '',
        openPorts: ''
      });
    }
  };

  const checkModelStatus = async () => {
    // First, check monitoring status to see if monitoring is active
    // This ensures we have the latest monitoring state before checking model status
    let currentMonitoringStatus = monitoringStatus;
    if (!currentMonitoringStatus) {
      try {
        const monitoring = await mlApi.getMonitoringStatus();
        currentMonitoringStatus = monitoring;
        setMonitoringStatus(monitoring);
      } catch (err) {
        // If we can't get monitoring status, continue with existing state
      }
    }

    // If monitoring is active OR in any stage (capturing, analyzing), skip the status check and assume available
    // The engine is clearly working if monitoring is running (even during capture/analysis)
    const isMonitoringActive = currentMonitoringStatus?.active === true;
    const isInProgress = currentMonitoringStatus?.current_stage && 
                         (currentMonitoringStatus.current_stage === 'capturing' || 
                          currentMonitoringStatus.current_stage === 'analyzing');
    
    if (isMonitoringActive || isInProgress) {
      // Engine is definitely working - don't check status, just set to available
      setModelStatus(true);
      return;
    }

    try {
      const status = await mlApi.getStatus();
      setModelStatus(status.model_available);
    } catch (err) {
      // Only mark as unavailable if monitoring is NOT active AND not in progress
      if (!isMonitoringActive && !isInProgress) {
        setModelStatus(false);
      }
      console.error('Failed to check model status:', err);
    }
  };

  const handleRefreshStatus = async () => {
    try {
      const response = await mlApi.refresh();
      setModelStatus(response.model_available);
    } catch (err) {
      setModelStatus(false);
      console.error('Failed to refresh model status:', err);
    }
  };

  const getThreatColor = (label: string) => {
    const labelLower = label.toLowerCase();
    if (labelLower.includes('benign') || labelLower === 'safe') {
      return 'text-green-400';
    } else if (labelLower.includes('portscan') || labelLower.includes('scan')) {
      return 'text-yellow-400';
    } else if (labelLower.includes('ddos') || labelLower.includes('c&c') || labelLower.includes('botnet')) {
      return 'text-red-400';
    }
    return 'text-orange-400';
  };

  const getConfidenceColor = (confidence: number) => {
    if (confidence >= 0.8) return 'text-red-400';
    if (confidence >= 0.6) return 'text-yellow-400';
    return 'text-green-400';
  };

  // PCAP Analysis Functions
  const checkPipelineStatus = async () => {
    try {
      const status = await mlApi.getPipelineStatus();
      setPipelineStatus(status);
    } catch (err) {
      console.error('Failed to check pipeline status:', err);
    }
  };

  const handlePcapFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      setPcapFile(file);
      setPcapResult(null);
      setPcapError(null);
    }
  };

  const handleAnalyzePcap = async () => {
    if (!pcapFile) {
      setPcapError('Please select a PCAP file');
      return;
    }

    setPcapLoading(true);
    setPcapError(null);
    setPcapResult(null);

    try {
      const result = await mlApi.analyzePcap(pcapFile, showDetail);
      setPcapResult(result);
    } catch (err: any) {
      setPcapError(err.response?.data?.message || err.message || 'Failed to analyze PCAP file');
    } finally {
      setPcapLoading(false);
    }
  };

  // Monitoring Functions
  const checkMonitoringStatus = async () => {
    try {
      const status = await mlApi.getMonitoringStatus();
      setMonitoringStatus(status);
    } catch (err) {
      console.error('Failed to check monitoring status:', err);
    }
  };

  const handleStartMonitoring = async () => {
    if (!rtspUrl.trim()) {
      setPcapError('Please select a device or enter an RTSP URL');
      return;
    }

    setMonitoringLoading(true);
    setPcapError(null);
    // Immediately set model status to true when starting monitoring
    // This prevents showing "Unavailable" during the initial capture phase
    setModelStatus(true);

    try {
      // Start monitoring without duration (backend will use default)
      await mlApi.startMonitoring(rtspUrl, interfaceName || undefined);
      // Check monitoring status first to get the current stage
      await checkMonitoringStatus();
      // Model status check will now see monitoring is active and keep it as true
      await checkModelStatus();
    } catch (err: any) {
      setPcapError(err.response?.data?.message || err.message || 'Failed to start monitoring');
      // Only set to false if there was an error AND monitoring didn't start
      // Re-check monitoring status to see if it actually started
      await checkMonitoringStatus();
      if (!monitoringStatus?.active && !monitoringStatus?.current_stage) {
        setModelStatus(false);
      }
    } finally {
      setMonitoringLoading(false);
    }
  };

  const handleStopMonitoring = async () => {
    setMonitoringLoading(true);
    setPcapError(null);

    try {
      await mlApi.stopMonitoring();
      await checkMonitoringStatus();
    } catch (err: any) {
      setPcapError(err.response?.data?.message || err.message || 'Failed to stop monitoring');
    } finally {
      setMonitoringLoading(false);
    }
  };

  return (
    <div className="p-8 ml-64">
      <div className="max-w-6xl mx-auto">
        {/* Persistent Monitoring Banner - Only show when actively monitoring */}
        {(monitoringStatus?.active || monitoringStatus?.current_stage) && (
          <div className={`mb-6 p-4 rounded-lg border ${
            monitoringStatus?.active && !monitoringStatus?.current_stage
              ? 'bg-green-600/20 border-green-500/50' 
              : 'bg-yellow-600/20 border-yellow-500/50 animate-pulse'
          }`}>
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-3">
                <Activity className={`${monitoringStatus?.current_stage ? 'animate-pulse' : ''} ${monitoringStatus?.active && !monitoringStatus?.current_stage ? 'text-green-400' : 'text-yellow-400'}`} size={24} />
                <div>
                  <div className={`font-semibold text-lg ${monitoringStatus?.active && !monitoringStatus?.current_stage ? 'text-green-400' : 'text-yellow-400'}`}>
                    {monitoringStatus?.current_stage === 'capturing' 
                      ? '🔍 Scanning Network Traffic...' 
                      : monitoringStatus?.current_stage === 'analyzing'
                        ? '⚙️ Analyzing Captured Traffic...'
                        : monitoringStatus?.current_stage === 'starting'
                          ? '🚀 Starting Monitoring...'
                          : 'Continuous Monitoring Active'}
                  </div>
                  <div className={`text-sm ${monitoringStatus?.active && !monitoringStatus?.current_stage ? 'text-green-300' : 'text-yellow-300'}`}>
                    {monitoringStatus?.current_stage === 'capturing' && (
                      <>Npcap is capturing RTSP stream packets ({monitoringStatus?.capture_duration || 30}s cycle)</>
                    )}
                    {monitoringStatus?.current_stage === 'analyzing' && (
                      <>Processing captured packets with Zeek, ML, and Suricata</>
                    )}
                    {monitoringStatus?.current_stage === 'starting' && (
                      <>Initializing RTSP capture and monitoring setup...</>
                    )}
                    {monitoringStatus?.active && !monitoringStatus?.current_stage && (
                      <>
                        {monitoringStatus.rtsp_url && <>Stream: {monitoringStatus.rtsp_url} • </>}
                        {monitoringStatus.total_flows || 0} flows analyzed • 
                        {(monitoringStatus.threat_counts?.c2 || 0) + (monitoringStatus.threat_counts?.ddos || 0) + 
                         (monitoringStatus.threat_counts?.portscan || 0) + (monitoringStatus.threat_counts?.malware || 0)} threats detected
                      </>
                    )}
                  </div>
                </div>
              </div>
              <div className="flex items-center gap-2">
                <div className={`w-3 h-3 rounded-full ${monitoringStatus?.current_stage ? 'animate-pulse' : ''} ${monitoringStatus?.active && !monitoringStatus?.current_stage ? 'bg-green-400' : 'bg-yellow-400'}`}></div>
                <span className={`font-medium ${monitoringStatus?.active && !monitoringStatus?.current_stage ? 'text-green-400' : 'text-yellow-400'}`}>
                  {monitoringStatus?.current_stage === 'capturing' ? 'SCANNING' :
                   monitoringStatus?.current_stage === 'analyzing' ? 'ANALYZING' :
                   monitoringStatus?.current_stage === 'starting' ? 'STARTING' :
                   'LIVE'}
                </span>
              </div>
            </div>
          </div>
        )}

        {/* Header */}
        <div className="mb-8">
          <div className="flex items-center gap-3 mb-2">
            <Brain className="text-purple-500" size={32} />
            <h1 className="text-3xl font-bold text-white">ML Threat Detection</h1>
          </div>
          <p className="text-gray-400">
            AI-powered vulnerability and threat detection using machine learning
          </p>
        </div>

        {/* Tabs */}
        <div className="mb-6 flex gap-2 border-b border-dark-border">
          <button
            onClick={() => setActiveTab('monitoring')}
            className={`px-4 py-2 font-medium transition-colors ${
              activeTab === 'monitoring'
                ? 'text-purple-400 border-b-2 border-purple-400'
                : 'text-gray-400 hover:text-gray-300'
            }`}
          >
            Continuous Monitoring
          </button>
          <button
            onClick={() => setActiveTab('pcap')}
            className={`px-4 py-2 font-medium transition-colors ${
              activeTab === 'pcap'
                ? 'text-purple-400 border-b-2 border-purple-400'
                : 'text-gray-400 hover:text-gray-300'
            }`}
          >
            PCAP Analysis
          </button>
          <button
            onClick={() => setActiveTab('vulnerability')}
            className={`px-4 py-2 font-medium transition-colors flex items-center gap-2 ${
              activeTab === 'vulnerability'
                ? 'text-orange-400 border-b-2 border-orange-400'
                : 'text-gray-400 hover:text-gray-300'
            }`}
          >
            <Shield size={16} />
            Vulnerability Mapping
          </button>
        </div>

            {/* Model Status */}
        <div className={`mb-6 p-4 rounded-lg border ${
          modelStatus 
            ? 'bg-green-500/10 border-green-500/50' 
            : (monitoringStatus?.active || monitoringStatus?.current_stage === 'capturing' || monitoringStatus?.current_stage === 'analyzing')
            ? 'bg-yellow-500/10 border-yellow-500/50'
            : 'bg-red-500/10 border-red-500/50'
        }`}>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              {modelStatus ? (
                <>
                  <CheckCircle2 className="text-green-400" size={20} />
                  <span className="text-green-400 font-medium">ML Engine Available</span>
                  <span className="text-gray-400 text-sm ml-2">
                    (PCAP Analysis & Continuous Monitoring)
                  </span>
                </>
              ) : (monitoringStatus?.current_stage === 'capturing') ? (
                <>
                  <Clock className="text-yellow-400 animate-spin" size={20} />
                  <span className="text-yellow-400 font-medium">🔍 Scanning Network Traffic (RTSP Capture)...</span>
                  <span className="text-gray-400 text-sm ml-2">
                    (Npcap is capturing RTSP stream packets)
                  </span>
                </>
              ) : (monitoringStatus?.current_stage === 'analyzing') ? (
                <>
                  <Clock className="text-yellow-400 animate-spin" size={20} />
                  <span className="text-yellow-400 font-medium">Analyzing Captured Traffic...</span>
                  <span className="text-gray-400 text-sm ml-2">
                    (Processing captured packets)
                  </span>
                </>
              ) : (monitoringStatus?.active) ? (
                <>
                  <Clock className="text-yellow-400 animate-spin" size={20} />
                  <span className="text-yellow-400 font-medium">ML Engine Processing</span>
                  <span className="text-gray-400 text-sm ml-2">
                    (Currently analyzing captured traffic)
                  </span>
                </>
              ) : (
                <>
                  <XCircle className="text-red-400" size={20} />
                  <span className="text-red-400 font-medium">ML Engine Unavailable</span>
                  <span className="text-gray-400 text-sm ml-2">
                    (Start FastAPI ML Engine on port 8000)
                  </span>
                </>
              )}
            </div>
            <div className="flex items-center gap-3">
              {/* Persistent Monitoring Active Indicator */}
              {(monitoringStatus?.active || monitoringStatus?.current_stage) && (
                <div className={`inline-flex items-center gap-2 px-3 py-1.5 rounded-lg animate-pulse border ${
                  monitoringStatus?.active 
                    ? 'bg-green-600/20 border-green-500/50 text-green-400' 
                    : 'bg-yellow-600/20 border-yellow-500/50 text-yellow-400'
                }`}>
                  <Activity size={16} className="animate-pulse" />
                  <span className="text-sm font-medium">
                    {monitoringStatus?.active ? 'Monitoring Active' : 'Processing...'}
                  </span>
                </div>
              )}
              <button
                onClick={handleRefreshStatus}
                className="inline-flex items-center gap-2 px-3 py-1.5 bg-purple-600/20 hover:bg-purple-600/30 text-purple-300 rounded-lg transition-colors text-sm"
                title="Refresh ML model status"
              >
                <RefreshCw size={16} />
                Refresh
              </button>
            </div>
          </div>
        </div>

        {/* Error Message */}
        {pcapError && (
          <div className="mb-6 p-4 bg-red-500/10 border border-red-500/50 rounded-lg">
            <div className="flex items-center gap-2 text-red-400">
              <XCircle size={20} />
              <span className="font-medium">Error</span>
            </div>
            <p className="text-red-300 mt-2">{pcapError}</p>
          </div>
        )}

        {/* PCAP Analysis Tab */}
        {activeTab === 'pcap' && (
          <div className="space-y-6">
            {/* Pipeline Status */}
            {pipelineStatus && (
              <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                <h3 className="text-lg font-semibold text-white mb-4">Pipeline Status</h3>
                <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                  <div className={`p-3 rounded-lg ${pipelineStatus.zeek.available ? 'bg-green-500/10 border border-green-500/50' : 'bg-red-500/10 border border-red-500/50'}`}>
                    <div className="text-sm text-gray-400">Zeek</div>
                    <div className={`font-semibold ${pipelineStatus.zeek.available ? 'text-green-400' : 'text-red-400'}`}>
                      {pipelineStatus.zeek.available ? 'Available' : 'Unavailable'}
                    </div>
                  </div>
                  <div className={`p-3 rounded-lg ${pipelineStatus.ml_model.available ? 'bg-green-500/10 border border-green-500/50' : 'bg-red-500/10 border border-red-500/50'}`}>
                    <div className="text-sm text-gray-400">ML Model</div>
                    <div className={`font-semibold ${pipelineStatus.ml_model.available ? 'text-green-400' : 'text-red-400'}`}>
                      {pipelineStatus.ml_model.available ? 'Available' : 'Unavailable'}
                    </div>
                  </div>
                  <div className={`p-3 rounded-lg ${pipelineStatus.suricata.available ? 'bg-green-500/10 border border-green-500/50' : 'bg-red-500/10 border border-red-500/50'}`}>
                    <div className="text-sm text-gray-400">Suricata</div>
                    <div className={`font-semibold ${pipelineStatus.suricata.available ? 'text-green-400' : 'text-red-400'}`}>
                      {pipelineStatus.suricata.available ? 'Available' : 'Unavailable'}
                    </div>
                  </div>
                  <div className={`p-3 rounded-lg ${pipelineStatus.rtsp_capture.available ? 'bg-green-500/10 border border-green-500/50' : 'bg-red-500/10 border border-red-500/50'}`}>
                    <div className="text-sm text-gray-400">RTSP Capture</div>
                    <div className={`font-semibold ${pipelineStatus.rtsp_capture.available ? 'text-green-400' : 'text-red-400'}`}>
                      {pipelineStatus.rtsp_capture.available ? 'Available' : 'Unavailable'}
                    </div>
                  </div>
                </div>
                <div className="mt-4 pt-4 border-t border-dark-border">
                  <div className="text-sm text-gray-400">Twin Pipeline:</div>
                  <div className={`font-semibold ${pipelineStatus.twin_pipeline ? 'text-green-400' : 'text-yellow-400'}`}>
                    {pipelineStatus.twin_pipeline ? 'Enabled (Zeek + ML + Suricata)' : 'ML Only (Fallback)'}
                  </div>
                </div>
              </div>
            )}

            {/* PCAP Upload Form */}
            <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
              <h2 className="text-xl font-semibold text-white mb-6">PCAP File Analysis</h2>
              
              <div className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-300 mb-2">
                    Select PCAP File
                  </label>
                  <input
                    type="file"
                    accept=".pcap,.pcapng"
                    onChange={handlePcapFileChange}
                    className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-purple-500"
                  />
                  {pcapFile && (
                    <p className="mt-2 text-sm text-gray-400">
                      Selected: {pcapFile.name} ({(pcapFile.size / 1024 / 1024).toFixed(2)} MB)
                    </p>
                  )}
                </div>

                <div className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    id="showDetail"
                    checked={showDetail}
                    onChange={(e) => setShowDetail(e.target.checked)}
                    className="w-4 h-4 text-purple-600 bg-dark-bg border-dark-border rounded focus:ring-purple-500"
                  />
                  <label htmlFor="showDetail" className="text-sm text-gray-300">
                    Show detailed results (all flows, not just threats)
                  </label>
                </div>

                <button
                  onClick={handleAnalyzePcap}
                  disabled={pcapLoading || !pcapFile}
                  className="w-full py-3 bg-purple-600 hover:bg-purple-700 text-white font-medium rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                >
                  {pcapLoading ? (
                    <>
                      <Clock className="animate-spin" size={20} />
                      Analyzing...
                    </>
                  ) : (
                    <>
                      <Upload size={20} />
                      Analyze PCAP
                    </>
                  )}
                </button>
              </div>
            </div>

            {/* PCAP Results */}
            {pcapResult && (
              <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                <h3 className="text-lg font-semibold text-white mb-4">Analysis Results</h3>
                
                {/* Summary */}
                <div className="mb-6 p-4 bg-dark-bg rounded-lg">
                  <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                    <div>
                      <div className="text-sm text-gray-400">Total Flows</div>
                      <div className="text-xl font-semibold text-white">{pcapResult.summary.total_flows}</div>
                    </div>
                    <div>
                      <div className="text-sm text-gray-400">Threats Detected</div>
                      <div className="text-xl font-semibold text-red-400">{pcapResult.summary.threats_detected}</div>
                    </div>
                    <div>
                      <div className="text-sm text-gray-400">Suspicious</div>
                      <div className="text-xl font-semibold text-yellow-400">{pcapResult.summary.suspicious_warnings}</div>
                    </div>
                    <div>
                      <div className="text-sm text-gray-400">Threat Rate</div>
                      <div className="text-xl font-semibold text-orange-400">
                        {(pcapResult.summary.threat_rate * 100).toFixed(1)}%
                      </div>
                    </div>
                  </div>
                </div>

                {/* Detections */}
                {pcapResult.detections && pcapResult.detections.length > 0 && (
                  <div className="space-y-2">
                    <h4 className="text-md font-semibold text-white mb-2">Detected Threats</h4>
                    <div className="space-y-2 max-h-96 overflow-y-auto">
                      {pcapResult.detections.map((detection, idx) => (
                        <div key={idx} className="p-3 bg-dark-bg rounded-lg border border-dark-border">
                          <div className="flex items-center justify-between mb-2">
                            <span className={`font-semibold ${getThreatColor(detection.label)}`}>
                              {detection.label}
                            </span>
                            <span className={`text-sm ${getConfidenceColor(detection.confidence)}`}>
                              {(detection.confidence * 100).toFixed(1)}%
                            </span>
                          </div>
                          <div className="text-xs text-gray-400">
                            Flow #{detection.flow} • {detection.sources.reason}
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {/* Continuous Monitoring Tab */}
        {activeTab === 'monitoring' && (
          <div className="space-y-6">
            {/* Monitoring Control */}
            <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
              <h2 className="text-xl font-semibold text-white mb-6">RTSP Stream Monitoring</h2>
              
              <div className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-300 mb-2">
                    Select Device (or enter RTSP URL manually)
                  </label>
                  <select
                    value={selectedDeviceId || ''}
                    onChange={(e) => handleDeviceSelect(e.target.value ? parseInt(e.target.value) : null)}
                    disabled={monitoringStatus?.active === true || devicesLoading}
                    className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-purple-500 disabled:opacity-50 disabled:cursor-not-allowed"
                  >
                    <option value="">-- Select a device --</option>
                    {availableDevices.map(device => (
                      <option key={device.id} value={device.id}>
                        {device.ip} - {device.vendor || 'Unknown'} {device.model || ''}
                      </option>
                    ))}
                  </select>
                  {devicesLoading && (
                    <p className="text-xs text-gray-400 mt-1">Loading devices...</p>
                  )}
                  {availableDevices.length === 0 && !devicesLoading && (
                    <p className="text-xs text-gray-400 mt-1">No devices found. Scan devices first.</p>
                  )}
                </div>

                <div>
                  <label className="block text-sm font-medium text-gray-300 mb-2">
                    RTSP Stream URL *
                  </label>
                  <input
                    type="text"
                    value={rtspUrl}
                    onChange={(e) => setRtspUrl(e.target.value)}
                    placeholder="rtsp://user:pass@192.168.1.100:554/stream"
                    disabled={monitoringStatus?.active === true}
                    className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-purple-500 disabled:opacity-50 disabled:cursor-not-allowed"
                  />
                  <p className="text-xs text-gray-500 mt-1">
                    Auto-filled when device is selected, or enter manually
                  </p>
                </div>

                <div>
                  <label className="block text-sm font-medium text-gray-300 mb-2">
                    Network Interface (Optional)
                  </label>
                  <input
                    type="text"
                    value={interfaceName}
                    onChange={(e) => setInterfaceName(e.target.value)}
                    placeholder="Auto-detect if empty"
                    disabled={monitoringStatus?.active === true}
                    className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-purple-500 disabled:opacity-50 disabled:cursor-not-allowed"
                  />
                </div>

                <div className="flex gap-3">
                  <button
                    onClick={handleStartMonitoring}
                    disabled={monitoringLoading || !rtspUrl.trim() || (monitoringStatus?.active === true)}
                    className="flex-1 py-3 bg-green-600 hover:bg-green-700 text-white font-medium rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                  >
                    <Play size={20} />
                    Start Monitoring
                  </button>
                  <button
                    onClick={handleStopMonitoring}
                    disabled={monitoringLoading || !monitoringStatus?.active}
                    className="flex-1 py-3 bg-red-600 hover:bg-red-700 text-white font-medium rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                  >
                    <Square size={20} />
                    Stop Monitoring
                  </button>
                </div>
              </div>
            </div>

            {/* Monitoring Status */}
            {monitoringStatus && (
              <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                <div className="flex items-center justify-between mb-4">
                  <h3 className="text-lg font-semibold text-white flex items-center gap-2">
                    <Activity className="text-purple-500" size={20} />
                    Monitoring Status
                  </h3>
                  {(monitoringStatus.active || monitoringStatus.current_stage) && (
                    <div className={`inline-flex items-center gap-2 px-3 py-1.5 rounded-lg border ${
                      monitoringStatus.active 
                        ? 'bg-green-600/20 border-green-500/50 text-green-400' 
                        : 'bg-yellow-600/20 border-yellow-500/50 text-yellow-400'
                    }`}>
                      <div className={`w-2 h-2 rounded-full animate-pulse ${monitoringStatus.active ? 'bg-green-400' : 'bg-yellow-400'}`}></div>
                      <span className="text-sm font-medium">{monitoringStatus.active ? 'LIVE' : 'PROCESSING'}</span>
                    </div>
                  )}
                </div>
                
                <div className={`p-4 rounded-lg mb-4 ${
                  monitoringStatus.active || monitoringStatus.current_stage 
                    ? 'bg-green-500/10 border border-green-500/50' 
                    : 'bg-gray-500/10 border border-gray-500/50'
                }`}>
                  <div className="flex items-center gap-2 mb-2">
                    {monitoringStatus.active ? (
                      <>
                        <CheckCircle2 className="text-green-400" size={20} />
                        <span className="text-green-400 font-medium">Scanning Active</span>
                      </>
                    ) : monitoringStatus.current_stage === 'capturing' || monitoringStatus.current_stage === 'analyzing' ? (
                      <>
                        <Clock className="text-yellow-400 animate-spin" size={20} />
                        <span className="text-yellow-400 font-medium">Begin Scanning...</span>
                      </>
                    ) : (
                      <>
                        <XCircle className="text-gray-400" size={20} />
                        <span className="text-gray-400 font-medium">Inactive</span>
                      </>
                    )}
                  </div>
                  {monitoringStatus.rtsp_url && (
                    <div className="text-sm text-gray-300 mt-2">
                      <span className="text-gray-400">Stream:</span> {monitoringStatus.rtsp_url}
                    </div>
                  )}
                  {monitoringStatus.capture_duration && (
                    <div className="text-sm text-gray-300 mt-2">
                      <span className="text-gray-400">Duration:</span> {monitoringStatus.capture_duration}s per cycle
                    </div>
                  )}
                  {monitoringStatus.current_stage && (
                    <div className="text-sm text-gray-300 mt-1">
                      <span className="text-gray-400">Stage:</span> {monitoringStatus.current_stage}
                    </div>
                  )}
                </div>

                {monitoringStatus.active && (
                  <>
                    {/* Threat Counts */}
                    <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-4">
                      <div className="p-3 bg-red-500/10 border border-red-500/50 rounded-lg">
                        <div className="text-sm text-gray-400">C&C</div>
                        <div className="text-xl font-semibold text-red-400">
                          {monitoringStatus.threat_counts.c2}
                        </div>
                      </div>
                      <div className="p-3 bg-red-500/10 border border-red-500/50 rounded-lg">
                        <div className="text-sm text-gray-400">DDoS</div>
                        <div className="text-xl font-semibold text-red-400">
                          {monitoringStatus.threat_counts.ddos}
                        </div>
                      </div>
                      <div className="p-3 bg-yellow-500/10 border border-yellow-500/50 rounded-lg">
                        <div className="text-sm text-gray-400">PortScan</div>
                        <div className="text-xl font-semibold text-yellow-400">
                          {monitoringStatus.threat_counts.portscan}
                        </div>
                      </div>
                      <div className="p-3 bg-orange-500/10 border border-orange-500/50 rounded-lg">
                        <div className="text-sm text-gray-400">Malware</div>
                        <div className="text-xl font-semibold text-orange-400">
                          {monitoringStatus.threat_counts.malware}
                        </div>
                      </div>
                    </div>

                    {/* Flow Stats */}
                    <div className="grid grid-cols-2 gap-4 mb-4">
                      <div className="p-3 bg-dark-bg rounded-lg">
                        <div className="text-sm text-gray-400">Current Flows</div>
                        <div className="text-lg font-semibold text-white">
                          {monitoringStatus.total_flows}
                        </div>
                      </div>
                      <div className="p-3 bg-dark-bg rounded-lg">
                        <div className="text-sm text-gray-400">Cumulative Flows</div>
                        <div className="text-lg font-semibold text-white">
                          {monitoringStatus.cumulative_flows}
                        </div>
                      </div>
                    </div>

                    {/* Alerts */}
                    {monitoringStatus.alerts && monitoringStatus.alerts.length > 0 && (
                      <div className="mt-4 pt-4 border-t border-dark-border">
                        <h4 className="text-md font-semibold text-white mb-2">Recent Alerts</h4>
                        <div className="space-y-2">
                          {monitoringStatus.alerts.map((alert, idx) => (
                            <div key={idx} className="p-3 bg-red-500/10 border border-red-500/50 rounded-lg">
                              <div className="flex items-center justify-between">
                                <span className="text-red-400 font-medium">{alert.type}</span>
                                <span className="text-sm text-gray-400">
                                  {alert.count} detected (threshold: {alert.threshold})
                                </span>
                              </div>
                              <div className="text-xs text-gray-400 mt-1">{alert.timestamp}</div>
                            </div>
                          ))}
                        </div>
                      </div>
                    )}
                  </>
                )}
              </div>
            )}
          </div>
        )}

        {/* Vulnerability Mapping Tab */}
        {activeTab === 'vulnerability' && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Input Form */}
            <div className="lg:col-span-1">
              <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                <div className="flex items-center gap-2 mb-6">
                  <Shield className="text-orange-400" size={24} />
                  <h2 className="text-xl font-semibold text-white">
                    CCTV Vulnerability Scanner
                  </h2>
                </div>

                <form onSubmit={handleVulnPredict} className="space-y-4">
                  {/* Device Selector */}
                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Select Device (optional)
                    </label>
                    <select
                      value={selectedVulnDeviceId || ''}
                      onChange={(e) => handleVulnDeviceSelect(e.target.value ? parseInt(e.target.value) : null)}
                      disabled={vulnLoading || devicesLoading}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-orange-500 disabled:opacity-50 disabled:cursor-not-allowed"
                    >
                      <option value="">-- Select a device --</option>
                      {availableDevices.map(device => (
                        <option key={device.id} value={device.id}>
                          {device.ip} - {device.vendor || 'Unknown'} {device.model || ''}
                        </option>
                      ))}
                    </select>
                    {devicesLoading && (
                      <p className="text-xs text-gray-400 mt-1">Loading devices...</p>
                    )}
                    {availableDevices.length === 0 && !devicesLoading && (
                      <p className="text-xs text-gray-400 mt-1">No devices found. Scan devices first.</p>
                    )}
                    {selectedVulnDeviceId && (
                      <p className="text-xs text-green-400 mt-1">✓ Device data auto-filled</p>
                    )}
                  </div>

                  {/* Manufacturer */}
                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Manufacturer *
                    </label>
                    <select
                      name="manufacturer"
                      value={vulnFormData.manufacturer}
                      onChange={handleVulnInputChange}
                      required
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-orange-500"
                    >
                      <option value="">-- Select Manufacturer --</option>
                      {manufacturers.map((m) => (
                        <option key={m.name} value={m.name}>
                          {m.name} ({m.vulnerability_count} CVEs)
                        </option>
                      ))}
                      <option value="Other">Other</option>
                    </select>
                  </div>

                  {/* Model */}
                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Model *
                    </label>
                    <input
                      type="text"
                      name="model"
                      value={vulnFormData.model}
                      onChange={handleVulnInputChange}
                      required
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-orange-500"
                      placeholder="DS-2CD2142FWD-I"
                    />
                    {vulnFormData.manufacturer && manufacturers.find(m => m.name === vulnFormData.manufacturer)?.model_series && (
                      <p className="text-xs text-gray-400 mt-1">
                        Known series: {manufacturers.find(m => m.name === vulnFormData.manufacturer)?.model_series.slice(0, 3).join(', ')}...
                      </p>
                    )}
                  </div>

                  {/* Firmware */}
                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Firmware Version
                    </label>
                    <input
                      type="text"
                      name="firmware"
                      value={vulnFormData.firmware}
                      onChange={handleVulnInputChange}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-orange-500"
                      placeholder="V5.4.5 (optional)"
                    />
                  </div>

                  {/* Open Ports */}
                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Open Ports
                    </label>
                    <input
                      type="text"
                      name="openPorts"
                      value={vulnFormData.openPorts}
                      onChange={handleVulnInputChange}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-orange-500"
                      placeholder="80, 443, 554 (comma separated)"
                    />
                    <p className="text-xs text-gray-400 mt-1">
                      Common: 80 (HTTP), 443 (HTTPS), 554 (RTSP), 23 (Telnet)
                    </p>
                  </div>

                  {vulnError && (
                    <div className="p-3 bg-red-500/10 border border-red-500/50 rounded-lg">
                      <p className="text-red-400 text-sm">{vulnError}</p>
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={vulnLoading || !vulnFormData.manufacturer || !vulnFormData.model}
                    className="w-full px-4 py-3 bg-orange-600 hover:bg-orange-700 disabled:bg-gray-600 disabled:cursor-not-allowed text-white font-medium rounded-lg transition-colors flex items-center justify-center gap-2"
                  >
                    {vulnLoading ? (
                      <>
                        <Clock className="animate-spin" size={20} />
                        Analyzing...
                      </>
                    ) : (
                      <>
                        <Search size={20} />
                        Scan for Vulnerabilities
                      </>
                    )}
                  </button>
                </form>

                {/* Manufacturer Stats */}
                <div className="mt-6 pt-4 border-t border-dark-border">
                  <h3 className="text-sm font-medium text-gray-400 mb-3">Database Coverage</h3>
                  <div className="space-y-2">
                    {manufacturers.length > 0 ? (
                      manufacturers.slice(0, 5).map((m) => (
                        <div key={m.name} className="flex items-center justify-between text-sm">
                          <span className="text-gray-300">{m.name}</span>
                          <div className="flex items-center gap-2">
                            {m.severities && (
                              <span className={`px-2 py-0.5 rounded text-xs ${
                                (m.severities.Critical || 0) > 0 ? 'bg-red-500/20 text-red-400' : 'bg-gray-500/20 text-gray-400'
                              }`}>
                                {m.severities.Critical || 0} Critical
                              </span>
                            )}
                            <span className="text-gray-500">{m.vulnerability_count || 0} total</span>
                          </div>
                        </div>
                      ))
                    ) : (
                      <p className="text-xs text-gray-500">Loading manufacturers...</p>
                    )}
                  </div>
                </div>
              </div>
            </div>

            {/* Results */}
            <div className="lg:col-span-2">
              {vulnResult?.error ? (
                <div className="bg-dark-surface border border-red-500/50 rounded-lg p-6 text-center">
                  <XCircle className="mx-auto text-red-400 mb-4" size={48} />
                  <h3 className="text-xl font-semibold text-red-400 mb-2">Prediction Failed</h3>
                  <p className="text-gray-400 mb-2">{vulnResult.message || 'An error occurred while analyzing the device.'}</p>
                  <p className="text-xs text-gray-500">{vulnResult.error}</p>
                </div>
              ) : vulnResult && vulnResult.risk_assessment ? (
                <div className="space-y-6">
                  {/* Risk Assessment Card */}
                  <div className={`bg-dark-surface border rounded-lg p-6 ${
                    vulnResult.risk_assessment?.risk_level === 'Critical' ? 'border-red-500' :
                    vulnResult.risk_assessment?.risk_level === 'High' ? 'border-orange-500' :
                    vulnResult.risk_assessment?.risk_level === 'Medium' ? 'border-yellow-500' :
                    'border-green-500'
                  }`}>
                    <div className="flex items-center justify-between mb-4">
                      <h3 className="text-xl font-semibold text-white">Risk Assessment</h3>
                      <div className={`px-4 py-2 rounded-full text-sm font-bold ${
                        vulnResult.risk_assessment?.risk_level === 'Critical' ? 'bg-red-500/20 text-red-400' :
                        vulnResult.risk_assessment?.risk_level === 'High' ? 'bg-orange-500/20 text-orange-400' :
                        vulnResult.risk_assessment?.risk_level === 'Medium' ? 'bg-yellow-500/20 text-yellow-400' :
                        vulnResult.risk_assessment?.risk_level === 'Low' ? 'bg-blue-500/20 text-blue-400' :
                        'bg-green-500/20 text-green-400'
                      }`}>
                        {vulnResult.risk_assessment?.risk_level || 'Unknown'} Risk
                      </div>
                    </div>

                    <div className="grid grid-cols-3 gap-4">
                      <div className="text-center p-4 bg-dark-bg rounded-lg">
                        <div className="text-3xl font-bold text-white mb-1">
                          {vulnResult.risk_assessment?.risk_score ?? 0}
                        </div>
                        <div className="text-sm text-gray-400">Risk Score /100</div>
                      </div>
                      <div className="text-center p-4 bg-dark-bg rounded-lg">
                        <div className="text-3xl font-bold text-red-400 mb-1">
                          {vulnResult.known_vulnerabilities?.length || 0}
                        </div>
                        <div className="text-sm text-gray-400">Known CVEs</div>
                      </div>
                      <div className="text-center p-4 bg-dark-bg rounded-lg">
                        <div className="text-3xl font-bold text-orange-400 mb-1">
                          {vulnResult.default_credentials?.length || 0}
                        </div>
                        <div className="text-sm text-gray-400">Default Creds</div>
                      </div>
                    </div>

                    {/* Progress bar for risk */}
                    <div className="mt-4">
                      <div className="w-full bg-dark-bg rounded-full h-3">
                        <div
                          className={`h-3 rounded-full transition-all ${
                            (vulnResult.risk_assessment?.risk_score ?? 0) >= 80 ? 'bg-red-500' :
                            (vulnResult.risk_assessment?.risk_score ?? 0) >= 60 ? 'bg-orange-500' :
                            (vulnResult.risk_assessment?.risk_score ?? 0) >= 40 ? 'bg-yellow-500' :
                            (vulnResult.risk_assessment?.risk_score ?? 0) >= 20 ? 'bg-blue-500' :
                            'bg-green-500'
                          }`}
                          style={{ width: `${vulnResult.risk_assessment?.risk_score ?? 0}%` }}
                        ></div>
                      </div>
                    </div>
                  </div>

                  {/* Known Vulnerabilities */}
                  {vulnResult.known_vulnerabilities && vulnResult.known_vulnerabilities.length > 0 && (
                    <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                      <div className="flex items-center gap-2 mb-4">
                        <Database className="text-red-400" size={20} />
                        <h3 className="text-lg font-semibold text-white">Known Vulnerabilities</h3>
                      </div>
                      <div className="space-y-3">
                        {vulnResult.known_vulnerabilities.map((vuln, idx) => (
                          <div key={idx} className={`p-4 rounded-lg border ${
                            vuln.severity === 'Critical' ? 'bg-red-500/10 border-red-500/50' :
                            vuln.severity === 'High' ? 'bg-orange-500/10 border-orange-500/50' :
                            vuln.severity === 'Medium' ? 'bg-yellow-500/10 border-yellow-500/50' :
                            'bg-blue-500/10 border-blue-500/50'
                          }`}>
                            <div className="flex items-start justify-between mb-2">
                              <div>
                                <a
                                  href={`https://nvd.nist.gov/vuln/detail/${vuln.cve_id}`}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="text-blue-400 hover:text-blue-300 font-medium"
                                >
                                  {vuln.cve_id}
                                </a>
                                <span className={`ml-2 px-2 py-0.5 rounded text-xs ${
                                  vuln.severity === 'Critical' ? 'bg-red-500/20 text-red-400' :
                                  vuln.severity === 'High' ? 'bg-orange-500/20 text-orange-400' :
                                  vuln.severity === 'Medium' ? 'bg-yellow-500/20 text-yellow-400' :
                                  'bg-blue-500/20 text-blue-400'
                                }`}>
                                  {vuln.severity}
                                </span>
                              </div>
                              <span className="text-sm text-gray-400">CVSS: {vuln.cvss_score}</span>
                            </div>
                            <p className="text-sm text-gray-300 mb-2">{vuln.description}</p>
                            <div className="flex flex-wrap gap-2 text-xs">
                              <span className="px-2 py-1 bg-purple-500/20 text-purple-400 rounded">
                                {vuln.vulnerability_type}
                              </span>
                              <span className="px-2 py-1 bg-orange-500/20 text-orange-400 rounded">
                                {vuln.exploit_type}
                              </span>
                              <span className="px-2 py-1 bg-gray-500/20 text-gray-400 rounded">
                                {vuln.year_discovered}
                              </span>
                            </div>
                            <div className="mt-2 text-xs text-green-400">
                              <strong>Fix:</strong> {vuln.remediation}
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* ML Predictions */}
                  {vulnResult.ml_predictions?.vulnerability_types && vulnResult.ml_predictions.vulnerability_types.length > 0 && (
                    <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                      <div className="flex items-center gap-2 mb-4">
                        <Brain className="text-purple-400" size={20} />
                        <h3 className="text-lg font-semibold text-white">ML Predicted Vulnerabilities</h3>
                      </div>
                      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                        <div>
                          <h4 className="text-sm font-medium text-gray-400 mb-2">Vulnerability Types</h4>
                          {vulnResult.ml_predictions.vulnerability_types.map((pred, idx) => (
                            <div key={idx} className="flex items-center justify-between py-2 border-b border-dark-border">
                              <span className="text-gray-300">{pred.type}</span>
                              <span className={`text-sm ${
                                pred.probability > 0.7 ? 'text-red-400' :
                                pred.probability > 0.4 ? 'text-yellow-400' :
                                'text-gray-400'
                              }`}>
                                {(pred.probability * 100).toFixed(0)}%
                              </span>
                            </div>
                          ))}
                        </div>
                        <div>
                          <h4 className="text-sm font-medium text-gray-400 mb-2">Exploit Types</h4>
                          {vulnResult.ml_predictions?.exploit_types?.map((pred, idx) => (
                            <div key={idx} className="flex items-center justify-between py-2 border-b border-dark-border">
                              <div>
                                <span className="text-gray-300">{pred.type}</span>
                                <span className={`ml-2 text-xs px-1.5 py-0.5 rounded ${
                                  pred.risk_level === 'Critical' ? 'bg-red-500/20 text-red-400' :
                                  pred.risk_level === 'High' ? 'bg-orange-500/20 text-orange-400' :
                                  'bg-yellow-500/20 text-yellow-400'
                                }`}>
                                  {pred.risk_level}
                                </span>
                              </div>
                              <span className="text-sm text-gray-400">
                                {(pred.probability * 100).toFixed(0)}%
                              </span>
                            </div>
                          ))}
                        </div>
                      </div>
                    </div>
                  )}

                  {/* Default Credentials */}
                  {vulnResult.default_credentials && vulnResult.default_credentials.length > 0 && (
                    <div className="bg-dark-surface border border-red-500/50 rounded-lg p-6">
                      <div className="flex items-center gap-2 mb-4">
                        <Key className="text-red-400" size={20} />
                        <h3 className="text-lg font-semibold text-white">Known Default Credentials</h3>
                        <span className="text-xs text-red-400 bg-red-500/20 px-2 py-0.5 rounded">
                          Security Risk
                        </span>
                      </div>
                      <div className="bg-red-500/5 border border-red-500/30 rounded-lg p-3 mb-4">
                        <p className="text-sm text-red-300">
                          ⚠️ These credentials are commonly known and may grant unauthorized access if unchanged.
                        </p>
                      </div>
                      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                        {vulnResult.default_credentials.map((cred, idx) => (
                          <div key={idx} className="p-3 bg-dark-bg rounded-lg">
                            <div className="font-mono text-sm">
                              <span className="text-gray-400">Username:</span>{' '}
                              <span className="text-orange-400">{cred.username}</span>
                            </div>
                            <div className="font-mono text-sm">
                              <span className="text-gray-400">Password:</span>{' '}
                              <span className="text-orange-400">{cred.password || '(empty)'}</span>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Recommendations */}
                  {vulnResult.recommendations && vulnResult.recommendations.length > 0 && (
                    <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                      <div className="flex items-center gap-2 mb-4">
                        <Target className="text-green-400" size={20} />
                        <h3 className="text-lg font-semibold text-white">Security Recommendations</h3>
                      </div>
                      <div className="space-y-3">
                        {vulnResult.recommendations.map((rec, idx) => (
                          <div key={idx} className={`p-4 rounded-lg border ${
                            rec.priority === 'Critical' ? 'bg-red-500/10 border-red-500/50' :
                            rec.priority === 'High' ? 'bg-orange-500/10 border-orange-500/50' :
                            rec.priority === 'Medium' ? 'bg-yellow-500/10 border-yellow-500/50' :
                            'bg-blue-500/10 border-blue-500/50'
                          }`}>
                            <div className="flex items-center gap-2 mb-2">
                              <span className={`px-2 py-0.5 rounded text-xs font-medium ${
                                rec.priority === 'Critical' ? 'bg-red-500/20 text-red-400' :
                                rec.priority === 'High' ? 'bg-orange-500/20 text-orange-400' :
                                rec.priority === 'Medium' ? 'bg-yellow-500/20 text-yellow-400' :
                                'bg-blue-500/20 text-blue-400'
                              }`}>
                                {rec.priority}
                              </span>
                              <span className="text-white font-medium">{rec.action}</span>
                            </div>
                            <p className="text-sm text-gray-400 mb-1">{rec.reason}</p>
                            <p className="text-sm text-gray-300">{rec.details}</p>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              ) : (
                <div className="bg-dark-surface border border-dark-border rounded-lg p-12 text-center">
                  <Shield className="mx-auto text-gray-500 mb-4" size={64} />
                  <h3 className="text-xl font-semibold text-white mb-2">
                    CCTV Vulnerability Mapping
                  </h3>
                  <p className="text-gray-400 mb-4">
                    Enter a device manufacturer and model to scan for known vulnerabilities,
                    CVEs, default credentials, and get security recommendations.
                  </p>
                  <div className="text-sm text-gray-500">
                    <p>This tool uses an ML model trained on CVE data from major CCTV manufacturers:</p>
                    <p className="mt-2">
                      Hikvision • Dahua • TP-Link/Tapo • Axis • Foscam • Reolink • Amcrest
                    </p>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

