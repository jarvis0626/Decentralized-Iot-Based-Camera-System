import { useState, useEffect } from 'react';
import { StatCard } from '../components/StatCard';
import { mlApi, deviceApi } from '../api';
import type { Device, MLRiskPrediction, VulnerabilityPrediction, AnomalyDetection } from '../types';
import type { MLPredictionResponse, MonitoringStatusResponse, PcapAnalysisResponse } from '../api/ml';
import {
  Brain,
  TrendingUp,
  AlertTriangle,
  RefreshCw,
  Play,
  CheckCircle2,
  XCircle,
  Clock,
  Activity,
  FileText,
  Radio,
} from 'lucide-react';
import {
  LineChart,
  Line,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  Legend,
  ResponsiveContainer,
  CartesianGrid,
} from 'recharts';

export function Analytics() {
  const [modelStatus, setModelStatus] = useState<boolean | null>(null);
  const [modelVersion, setModelVersion] = useState<string>('v2.0.0');
  const [inferenceRunning, setInferenceRunning] = useState(false);
  const [devices, setDevices] = useState<Device[]>([]);
  const [mlPredictions, setMlPredictions] = useState<MLRiskPrediction[]>([]);
  const [vulnerabilityPredictions, setVulnerabilityPredictions] = useState<VulnerabilityPrediction[]>([]);
  const [anomalies, setAnomalies] = useState<AnomalyDetection[]>([]);
  const [avgConfidence, setAvgConfidence] = useState<number>(0);
  const [error, setError] = useState<string | null>(null);
  const [lastInferenceTime, setLastInferenceTime] = useState<Date | null>(null);
  const [monitoringStatus, setMonitoringStatus] = useState<MonitoringStatusResponse | null>(null);
  const [pipelineStatus, setPipelineStatus] = useState<any>(null);

  useEffect(() => {
    // Load all data on mount and when component becomes visible again
    const loadAllData = async () => {
      // Check monitoring status FIRST, then model status (so we know if monitoring is active)
      await checkMonitoringStatus();
      await checkModelStatus();
      // Load other data in parallel
      await Promise.all([
        loadDevices(),
        checkPipelineStatus()
      ]);
    };
    
    loadAllData();
    
    // Poll status every 5 seconds for real-time updates
    // Check monitoring status FIRST, then model status (so we know if monitoring is active)
    const statusInterval = setInterval(async () => {
      await checkMonitoringStatus(); // Check first to update monitoringStatus
      checkModelStatus(); // Then check model status (will use updated monitoringStatus)
      checkPipelineStatus();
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

  const checkMonitoringStatus = async () => {
    try {
      const status = await mlApi.getMonitoringStatus();
      setMonitoringStatus(status);
    } catch (err) {
      console.error('Failed to check monitoring status:', err);
    }
  };

  const checkPipelineStatus = async () => {
    try {
      const status = await mlApi.getPipelineStatus();
      setPipelineStatus(status);
    } catch (err) {
      console.error('Failed to check pipeline status:', err);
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
      // Try to get metadata for version info if we haven't already
      if (!modelVersion) {
        try {
          const metadata = await mlApi.getMetadata();
          if (metadata.model_metadata?.version) {
            setModelVersion(`v${metadata.model_metadata.version}`);
          } else {
            setModelVersion('v1.0.0');
          }
        } catch {
          setModelVersion('v1.0.0');
        }
      }
      return;
    }

    try {
      const status = await mlApi.getStatus();
      setModelStatus(status.model_available);
      if (status.model_available) {
        // Try to get metadata for version info
        try {
          const metadata = await mlApi.getMetadata();
          if (metadata.model_metadata?.version) {
            setModelVersion(`v${metadata.model_metadata.version}`);
          } else {
            setModelVersion('v1.0.0');
          }
        } catch {
          setModelVersion('v1.0.0');
        }
      }
    } catch (err) {
      // Only mark as unavailable if monitoring is NOT active AND not in progress
      if (!isMonitoringActive && !isInProgress) {
      setModelStatus(false);
      }
      console.error('Failed to check model status:', err);
    }
  };

  const loadDevices = async () => {
    try {
      const data = await deviceApi.getAll();
      setDevices(data);
    } catch (err) {
      console.error('Failed to load devices:', err);
    }
  };

  const handleCheckModel = async () => {
    setError(null);
    try {
      // Use refresh endpoint to force immediate check
      const response = await mlApi.refresh();
      setModelStatus(response.model_available);
      if (response.model_available) {
        // Fetch metadata for version
        try {
          const metadata = await mlApi.getMetadata();
          if (metadata.model_metadata?.version) {
            setModelVersion(`v${metadata.model_metadata.version}`);
          }
        } catch {
          // Ignore metadata errors
        }
      }
    } catch (err) {
      setModelStatus(false);
      console.error('Failed to refresh model status:', err);
    }
  };

  const handleRunInference = async () => {
    if (!modelStatus) {
      setError('ML Engine is not available. Please start FastAPI ML Engine on port 8000.');
      return;
    }

    setInferenceRunning(true);
    setError(null);
    const predictions: MLRiskPrediction[] = [];
    const vulnerabilities: VulnerabilityPrediction[] = [];
    const detectedAnomalies: AnomalyDetection[] = [];
    let totalConfidence = 0;
    let successCount = 0;

    try {
      // Run ML prediction for each device
      for (const device of devices.slice(0, 10)) { // Limit to first 10 devices for performance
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
            max_cvss_score: 0.0, // Would need to calculate from CVEs
            port_list: device.ports?.map(p => p.port) || [],
          });

          if (prediction.success && prediction.predictions.length > 0) {
            const pred = prediction.predictions[0];
            const classicalScore = device.riskScore || 0;
            const confidence = pred.confidence;
            
            // Convert ML prediction to risk score based on threat type and confidence
            let mlScore = confidence * 100;
            const threatLabel = pred.predicted_label.toLowerCase();
            if (threatLabel.includes('ddos') || threatLabel.includes('c&c') || threatLabel.includes('botnet')) {
              mlScore = Math.min(100, 70 + (confidence * 30)); // High threat: 70-100
            } else if (threatLabel.includes('portscan') || threatLabel.includes('scan')) {
              mlScore = Math.min(100, 50 + (confidence * 30)); // Medium threat: 50-80
            } else if (threatLabel.includes('benign') || threatLabel === 'safe') {
              mlScore = confidence * 30; // Low threat: 0-30
            } else {
              mlScore = 40 + (confidence * 40); // Unknown threat: 40-80
            }

            predictions.push({
              deviceId: device.id || 0,
              classicalRiskScore: classicalScore,
              mlPredictedRiskScore: mlScore,
              confidence: confidence,
              modelVersion: modelVersion,
            });

            totalConfidence += confidence;
            successCount++;

            // Detect anomalies (high confidence threats)
            if (confidence >= 0.7 && pred.predicted_label !== 'Benign') {
              detectedAnomalies.push({
                timestamp: new Date().toISOString(),
                anomalyScore: confidence,
                deviceId: device.id || 0,
                description: `${pred.predicted_label} detected with ${(confidence * 100).toFixed(1)}% confidence`,
              });
            }

            // Extract vulnerability predictions from top predictions
            pred.top_predictions.slice(0, 3).forEach((topPred, idx) => {
              if (topPred.probability >= 0.5 && topPred.label !== 'Benign') {
                vulnerabilities.push({
                  cveId: `CVE-2024-${topPred.label.substring(0, 4).toUpperCase()}`,
                  predictedProbability: topPred.probability,
                  predictedDate: new Date().toISOString().split('T')[0],
                });
              }
            });
          }
        } catch (err: any) {
          console.error(`Failed to predict for device ${device.id}:`, err);
          // Continue with other devices
        }
      }

      setMlPredictions(predictions);
      setVulnerabilityPredictions(vulnerabilities.slice(0, 10)); // Limit to top 10
      setAnomalies(detectedAnomalies);
      setAvgConfidence(successCount > 0 ? totalConfidence / successCount : 0);
      setLastInferenceTime(new Date());

      if (predictions.length === 0) {
        setError('No predictions were generated. Check device data and model availability.');
      }
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Failed to run inference');
      console.error('Inference error:', err);
    } finally {
      setInferenceRunning(false);
    }
  };

  const comparisonData = mlPredictions.length > 0
    ? mlPredictions.map((p) => ({
        device: `Device ${p.deviceId}`,
        classical: p.classicalRiskScore,
        ml: p.mlPredictedRiskScore,
      }))
    : [];

  const vulnerabilityData = vulnerabilityPredictions.map((v) => ({
    cve: v.cveId,
    probability: v.predictedProbability * 100,
  }));

  const anomalyData = anomalies.map((a) => ({
    time: new Date(a.timestamp).toLocaleTimeString(),
    score: a.anomalyScore * 100,
  }));

  return (
    <div className="space-y-6">
      {/* Persistent Monitoring Banner - Only show when actively monitoring */}
      {(monitoringStatus?.active || monitoringStatus?.current_stage) && (
        <div className={`p-4 rounded-lg border ${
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
                    <>Npcap is capturing RTSP stream packets (30s cycle)</>
                  )}
                  {monitoringStatus?.current_stage === 'analyzing' && (
                    <>Processing captured packets with Zeek, ML, and Suricata</>
                  )}
                  {monitoringStatus?.current_stage === 'starting' && (
                    <>Initializing RTSP capture and monitoring setup...</>
                  )}
                  {monitoringStatus?.active && !monitoringStatus?.current_stage && (
                    <>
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

      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-3xl font-bold text-white">AI Analytics</h1>
          <p className="text-gray-400 mt-1">
            PCAP Analysis & Continuous Monitoring Statistics
          </p>
        </div>
        <div className="flex gap-3">
          {/* Persistent Monitoring Active Indicator */}
          {(monitoringStatus?.active || monitoringStatus?.current_stage) && (
            <div className={`inline-flex items-center gap-2 px-4 py-2 rounded-lg border animate-pulse ${
              monitoringStatus?.active 
                ? 'bg-green-600/20 border-green-500/50 text-green-400' 
                : 'bg-yellow-600/20 border-yellow-500/50 text-yellow-400'
            }`}>
              <Activity size={18} className="animate-pulse" />
              <span className="font-medium">
                {monitoringStatus?.active ? 'Monitoring Active' : 'Processing...'}
              </span>
              <div className={`w-2 h-2 rounded-full animate-pulse ${monitoringStatus?.active ? 'bg-green-400' : 'bg-yellow-400'}`}></div>
            </div>
          )}
          {/* Model Status Indicator */}
          <div
            className={`inline-flex items-center gap-2 px-4 py-2 rounded-lg ${
              modelStatus
                ? 'bg-green-600/20 border border-green-500/50 text-green-400'
                : (monitoringStatus?.current_stage === 'capturing' || monitoringStatus?.current_stage === 'analyzing' || monitoringStatus?.active)
                ? 'bg-yellow-600/20 border border-yellow-500/50 text-yellow-400'
                : 'bg-gray-600/20 border border-gray-500/50 text-gray-400'
            }`}
            title={
              modelStatus 
                ? 'Model is available' 
                : monitoringStatus?.current_stage === 'capturing'
                ? 'Scanning network traffic...'
                : monitoringStatus?.current_stage === 'analyzing'
                ? 'Analyzing captured traffic...'
                : monitoringStatus?.active
                ? 'Model is processing captured traffic'
                : 'Model is not available'
            }
          >
            {modelStatus ? (
              <>
                <CheckCircle2 size={18} />
                Model Ready
              </>
            ) : monitoringStatus?.current_stage === 'capturing' ? (
              <>
                <Clock size={18} className="animate-spin" />
                Scanning...
              </>
            ) : monitoringStatus?.current_stage === 'analyzing' ? (
              <>
                <Clock size={18} className="animate-spin" />
                Analyzing...
              </>
            ) : monitoringStatus?.active ? (
              <>
                <Clock size={18} className="animate-spin" />
                Processing
              </>
            ) : (
              <>
                <XCircle size={18} />
                Model Unavailable
              </>
            )}
          </div>
          <button
            onClick={handleCheckModel}
            className="inline-flex items-center gap-2 px-4 py-2 bg-purple-600 hover:bg-purple-700 text-white rounded-lg transition-colors"
            title="Refresh ML model status"
          >
            <RefreshCw size={18} />
            Refresh Status
          </button>
          <button
            onClick={handleRunInference}
            disabled={inferenceRunning || !modelStatus || devices.length === 0}
            className="inline-flex items-center gap-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
            title={!modelStatus ? 'Model not available' : devices.length === 0 ? 'No devices found' : 'Run ML inference on all devices'}
          >
            {inferenceRunning ? (
              <>
                <Clock className="animate-spin" size={18} />
                Running...
              </>
            ) : (
              <>
                <Play size={18} />
                Run Inference
              </>
            )}
          </button>
        </div>
      </div>

      {/* Error Message */}
      {error && (
        <div className="bg-red-500/10 border border-red-500/50 rounded-lg p-4">
          <div className="flex items-center gap-2 text-red-400">
            <XCircle size={20} />
            <span className="font-medium">Error</span>
          </div>
          <p className="text-red-300 mt-2 text-sm">{error}</p>
        </div>
      )}

      {/* Stats */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-6">
        <StatCard
          title="ML Engine Status"
          value={modelStatus ? 'Ready' : 'Offline'}
          icon={<Brain size={24} className={modelStatus ? 'text-purple-500' : 'text-gray-500'} />}
          subtitle={modelStatus ? 'FastAPI ML Engine v2.0' : 'Start ML Engine on port 8000'}
        />
        <StatCard
          title="Monitoring Status"
          value={monitoringStatus?.active ? (
            <span className="flex items-center gap-2">
              <span>Active</span>
              <div className="w-2 h-2 bg-green-400 rounded-full animate-pulse"></div>
            </span>
          ) : 'Inactive'}
          icon={<Activity size={24} className={monitoringStatus?.active ? 'text-green-500 animate-pulse' : 'text-gray-500'} />}
          subtitle={monitoringStatus?.active 
            ? `${monitoringStatus.total_flows} flows analyzed • ${monitoringStatus.cumulative_flows} total` 
            : 'No active monitoring'}
        />
        <StatCard
          title="Threats Detected"
          value={monitoringStatus?.active 
            ? (monitoringStatus.threat_counts.c2 + 
               monitoringStatus.threat_counts.ddos + 
               monitoringStatus.threat_counts.portscan + 
               monitoringStatus.threat_counts.malware)
            : 0}
          icon={<AlertTriangle size={24} className="text-red-500" />}
          subtitle={monitoringStatus?.active 
            ? 'C&C, DDoS, PortScan, Malware' 
            : 'Start monitoring to detect threats'}
        />
        <StatCard
          title="Pipeline Status"
          value={pipelineStatus?.twin_pipeline ? 'Twin Pipeline' : 'ML Only'}
          icon={<Radio size={24} className={pipelineStatus?.twin_pipeline ? 'text-green-500' : 'text-yellow-500'} />}
          subtitle={pipelineStatus?.twin_pipeline 
            ? 'Zeek + ML + Suricata' 
            : 'Zeek + ML (Suricata unavailable)'}
        />
      </div>

      {/* Monitoring Threat Counts */}
      {monitoringStatus?.active && (
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <h2 className="text-lg font-semibold text-white mb-4">
            Real-Time Threat Detection
          </h2>
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={[
              { name: 'C&C', value: monitoringStatus.threat_counts.c2 },
              { name: 'DDoS', value: monitoringStatus.threat_counts.ddos },
              { name: 'PortScan', value: monitoringStatus.threat_counts.portscan },
              { name: 'Malware', value: monitoringStatus.threat_counts.malware },
            ]}>
              <CartesianGrid strokeDasharray="3 3" stroke="#334155" />
              <XAxis dataKey="name" stroke="#9ca3af" />
              <YAxis stroke="#9ca3af" />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Bar dataKey="value" fill="#ef4444" name="Threats Detected" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}

      {/* ML vs Classical Risk Score Comparison (if available) */}
      {comparisonData.length > 0 && (
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">
          ML Predicted Risk vs Classical Risk Score
        </h2>
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={comparisonData}>
              <CartesianGrid strokeDasharray="3 3" stroke="#334155" />
              <XAxis dataKey="device" stroke="#9ca3af" />
              <YAxis stroke="#9ca3af" domain={[0, 100]} />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Legend />
              <Bar dataKey="classical" fill="#f59e0b" name="Classical Score" />
              <Bar dataKey="ml" fill="#8b5cf6" name="ML Predicted" />
            </BarChart>
          </ResponsiveContainer>
          </div>
        )}

      {/* Vulnerability Prediction Chart */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">
          Vulnerability Prediction Probability
        </h2>
        {vulnerabilityData.length > 0 ? (
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={vulnerabilityData}>
              <CartesianGrid strokeDasharray="3 3" stroke="#334155" />
              <XAxis dataKey="cve" stroke="#9ca3af" />
              <YAxis stroke="#9ca3af" domain={[0, 100]} />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#1e293b',
                  border: '1px solid #334155',
                  color: '#fff',
                }}
              />
              <Bar dataKey="probability" fill="#ef4444" name="Probability %" />
            </BarChart>
          </ResponsiveContainer>
        ) : (
          <div className="flex items-center justify-center h-[300px] text-gray-400">
            <p>No vulnerability predictions available. Run inference to generate predictions.</p>
          </div>
        )}
      </div>

      {/* Anomaly Detection Timeline */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <h2 className="text-lg font-semibold text-white mb-4">
          Anomaly Detection Timeline
        </h2>
        {anomalyData.length > 0 ? (
          <>
            <ResponsiveContainer width="100%" height={300}>
              <LineChart data={anomalyData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#334155" />
                <XAxis dataKey="time" stroke="#9ca3af" />
                <YAxis stroke="#9ca3af" domain={[0, 100]} />
                <Tooltip
                  contentStyle={{
                    backgroundColor: '#1e293b',
                    border: '1px solid #334155',
                    color: '#fff',
                  }}
                />
                <Line
                  type="monotone"
                  dataKey="score"
                  stroke="#ef4444"
                  strokeWidth={2}
                  name="Anomaly Score %"
                />
              </LineChart>
            </ResponsiveContainer>
            <div className="mt-4 space-y-2">
              {anomalies.map((anomaly, idx) => (
                <div
                  key={idx}
                  className="bg-dark-bg border border-dark-border rounded p-3"
                >
                  <div className="flex justify-between items-start">
                    <div>
                      <p className="text-white font-semibold">{anomaly.description}</p>
                      <p className="text-gray-400 text-sm mt-1">
                        Device {anomaly.deviceId} •{' '}
                        {new Date(anomaly.timestamp).toLocaleString()}
                      </p>
                    </div>
                    <span className="text-red-400 font-semibold">
                      {(anomaly.anomalyScore * 100).toFixed(1)}%
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </>
        ) : (
          <div className="flex items-center justify-center h-[300px] text-gray-400">
            <p>No anomalies detected. Run inference to scan for threats.</p>
          </div>
        )}
      </div>

      {/* Info Note */}
      {!monitoringStatus?.active && (
        <div className="bg-blue-900/20 border border-blue-600 rounded-lg p-4">
          <p className="text-blue-300 text-sm">
            <strong>Getting Started:</strong> Go to <strong>ML Threat Detection → Continuous Monitoring</strong> to start 
            real-time threat detection on RTSP streams, or use <strong>PCAP Analysis</strong> to analyze captured network traffic.
          </p>
        </div>
      )}
    </div>
  );
}

