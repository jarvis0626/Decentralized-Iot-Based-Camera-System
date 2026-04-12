import { apiClient } from './client';

export type MLPredictionRequest = {
  device_id: string;
  ip_address?: string;
  vendor?: string;
  model?: string;
  firmware_version?: string;
  firmware_age_days?: number;
  open_ports: number;
  cve_count: number;
  risk_score?: number;
  max_cvss_score?: number;
  port_list?: number[];
  network_flows?: number;
  bytes_sent?: number;
  bytes_received?: number;
  packets_sent?: number;
  packets_received?: number;
  duration_seconds?: number;
  protocol?: string;
  service?: string;
};

export type MLPredictionResponse = {
  success: boolean;
  message: string;
  predictions: Array<{
    predicted_label: string;
    confidence: number;
    top_predictions: Array<{
      label: string;
      probability: number;
    }>;
    recommendations: string[];
  }>;
  timestamp: number;
};

export type MLHealthResponse = {
  status: string;
  model_available: boolean;
  model_name?: string;
  service_url?: string;
  last_check?: string;
  last_success?: string;
  metadata?: {
    version?: string;
    state?: string;
  };
  last_error?: string;
  timestamp: number;
};

export type MLStatusResponse = {
  model_available: boolean;
  status?: string;
  timestamp: number;
};

export type MLRefreshResponse = {
  success: boolean;
  model_available: boolean;
  status: string;
  message: string;
  timestamp: number;
};

export type MLMetadataResponse = {
  model_name: string;
  service_url: string;
  available: boolean;
  model_metadata?: {
    name: string;
    version: string;
    state: string;
    last_updated: string;
  };
  health_status: {
    last_check: string;
    last_success: string;
    last_error: string;
  };
  timestamp: number;
};

// PCAP Analysis Types
export type PcapAnalysisResponse = {
  pcap: string;
  flows: number;
  pipeline: 'twin' | 'ml_only' | 'ml_only_fallback';
  summary: {
    total_flows: number;
    threats_detected: number;
    suspicious_warnings: number;
    threat_rate: number;
    pipeline_decisions: {
      suricata_trusted: number;
      ml_verified: number;
      fusion_combined: number;
      agreements: number;
      suricata_overrode_ml: number;
      ml_overrode_suricata: number;
    };
    label_distribution: Record<string, number>;
    suricata_available: boolean;
  };
  suricata_metadata?: {
    total_alerts: number;
    total_flows: number;
    dns_queries: number;
    http_requests: number;
    tls_handshakes: number;
    files_detected: number;
    unique_signatures: number;
    severity_breakdown: Record<string, number>;
  };
  detections: Array<{
    flow: number;
    label: string;
    confidence: number;
    sources: {
      ml: string;
      suricata: string;
      reason: string;
    };
    alert_count: number;
  }>;
  threats?: Array<any>;
  truncated?: boolean;
  errors?: string[];
};

export type PcapThreatsResponse = {
  pcap: string;
  total_flows: number;
  threat_count: number;
  threats: Array<{
    flow: number;
    label: string;
    confidence: number;
    sources: {
      ml: string;
      suricata: string;
      reason: string;
    };
    alert_count: number;
  }>;
  summary: PcapAnalysisResponse['summary'];
  suricata_alerts: number;
};

export type PipelineStatusResponse = {
  zeek: {
    available: boolean;
    path: string;
  };
  ml_model: {
    available: boolean;
    model: string;
  };
  suricata: {
    available: boolean;
    info: string;
  };
  rtsp_capture: {
    available: boolean;
    tool: string;
  };
  twin_pipeline: boolean;
};

// Monitoring Types
export type MonitoringStartResponse = {
  status: string;
  rtsp_url: string;
  session_id: string;
  capture_duration?: number;
  message: string;
};

export type MonitoringStatusResponse = {
  active: boolean;
  rtsp_url?: string;
  interface?: string;
  capture_duration?: number;
  session_id?: string;
  last_analysis?: string;
  current_stage?: 'capturing' | 'analyzing' | 'idle';
  threat_counts: {
    c2: number;
    ddos: number;
    portscan: number;
    malware: number;
  };
  total_flows: number;
  cumulative_flows: number;
  has_threats: boolean;
  detected_threat_types: string[];
  alerts: Array<{
    type: string;
    count: number;
    threshold: number;
    timestamp: string;
  }>;
  last_summary?: PcapAnalysisResponse['summary'];
  last_error?: string;
  current_pcap?: string;
};

export type MonitoringStopResponse = {
  status: string;
  message: string;
};

// ============================================================
// Vulnerability Mapping Types
// ============================================================

export type VulnerabilityPrediction = {
  type: string;
  probability: number;
  description: string;
};

export type SeverityPrediction = {
  level: string;
  probability: number;
};

export type ExploitPrediction = {
  type: string;
  probability: number;
  risk_level: string;
  requires_auth: boolean;
};

export type KnownVulnerability = {
  cve_id: string;
  vulnerability_type: string;
  severity: string;
  cvss_score: number;
  description: string;
  exploit_type: string;
  remediation: string;
  year_discovered: number;
};

export type DefaultCredential = {
  username: string;
  password: string;
  model_pattern: string;
};

export type SecurityRecommendation = {
  priority: string;
  action: string;
  reason: string;
  details: string;
};

export type VulnerabilityPredictionResponse = {
  device: {
    manufacturer: string;
    model: string;
    firmware: string | null;
    open_ports: number[];
  };
  risk_assessment: {
    risk_score: number;
    risk_level: string;
    vulnerable: boolean;
  };
  ml_predictions: {
    vulnerability_types: VulnerabilityPrediction[];
    severity_levels: SeverityPrediction[];
    exploit_types: ExploitPrediction[];
  };
  known_vulnerabilities: KnownVulnerability[];
  default_credentials: DefaultCredential[];
  recommendations: SecurityRecommendation[];
  error?: string;
  message?: string;
};

export type VulnerabilityDatabaseResponse = {
  total: number;
  vulnerabilities: Array<{
    manufacturer: string;
    model_series: string;
    firmware_version: string;
    cve_id: string;
    vulnerability_type: string;
    severity: string;
    cvss_score: number;
    description: string;
    exploit_type: string;
    affected_ports: number[];
    remediation: string;
    year_discovered: number;
  }>;
  manufacturers: string[];
  severity_levels: string[];
};

export type ManufacturerInfo = {
  name: string;
  vulnerability_count: number;
  model_series: string[];
  severities: {
    Critical: number;
    High: number;
    Medium: number;
    Low: number;
  };
};

export type ManufacturersResponse = {
  total_manufacturers: number;
  manufacturers: ManufacturerInfo[];
};

export type CredentialsResponse = {
  total: number;
  credentials: Array<{
    manufacturer: string;
    username: string;
    password: string;
    model_pattern: string;
  }>;
  warning: string;
  manufacturers: string[];
};

export type VulnerabilityTypesResponse = {
  vulnerability_types: Record<string, string>;
  exploit_types: Record<string, { risk_level: string; requires_auth: boolean }>;
};

export type TrainModelResponse = {
  status: string;
  message: string;
  metrics: {
    vuln_type_accuracy: number;
    severity_accuracy: number;
    exploit_accuracy: number;
    samples_trained: number;
    unique_cves: number;
  };
};

export const mlApi = {
  /**
   * Get ML service health status (comprehensive)
   */
  getHealth: async (): Promise<MLHealthResponse> => {
    const response = await apiClient.get<MLHealthResponse>('/api/ml/health');
    return response.data;
  },

  /**
   * Get ML model status (lightweight, for frequent polling)
   */
  getStatus: async (): Promise<MLStatusResponse> => {
    const response = await apiClient.get<MLStatusResponse>('/api/ml/status');
    return response.data;
  },

  /**
   * Refresh ML model status (forces immediate health check)
   */
  refresh: async (): Promise<MLRefreshResponse> => {
    const response = await apiClient.post<MLRefreshResponse>('/api/ml/refresh');
    return response.data;
  },

  /**
   * Get detailed model metadata
   */
  getMetadata: async (): Promise<MLMetadataResponse> => {
    const response = await apiClient.get<MLMetadataResponse>('/api/ml/metadata');
    return response.data;
  },

  /**
   * Predict threat/vulnerability for a device
   */
  predict: async (request: MLPredictionRequest): Promise<MLPredictionResponse> => {
    const response = await apiClient.post<MLPredictionResponse>('/api/ml/predict', request);
    return response.data;
  },

  // ============================================================
  // PCAP Analysis Endpoints
  // ============================================================

  /**
   * Analyze a PCAP file using the twin pipeline (Zeek + ML + Suricata)
   */
  analyzePcap: async (file: File, detail: boolean = false): Promise<PcapAnalysisResponse> => {
    const formData = new FormData();
    formData.append('file', file);
    const response = await apiClient.post<PcapAnalysisResponse>(
      `/api/pcap/analyze?detail=${detail}`,
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
      }
    );
    return response.data;
  },

  /**
   * Get only threats from PCAP analysis (non-benign flows)
   */
  getPcapThreats: async (file: File): Promise<PcapThreatsResponse> => {
    const formData = new FormData();
    formData.append('file', file);
    const response = await apiClient.post<PcapThreatsResponse>(
      '/api/pcap/threats',
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
      }
    );
    return response.data;
  },

  /**
   * Get pipeline status (Zeek, ML, Suricata, RTSP capture)
   */
  getPipelineStatus: async (): Promise<PipelineStatusResponse> => {
    const response = await apiClient.get<PipelineStatusResponse>('/api/pcap/status');
    return response.data;
  },

  // ============================================================
  // Continuous Monitoring Endpoints
  // ============================================================

  /**
   * Start continuous monitoring of an RTSP stream
   */
  startMonitoring: async (rtspUrl: string, interfaceName?: string): Promise<MonitoringStartResponse> => {
    const params = new URLSearchParams({ rtsp_url: rtspUrl });
    if (interfaceName) {
      params.append('interface', interfaceName);
    }
    // Duration is now fixed at backend (30s default) - removed from frontend
    const response = await apiClient.post<MonitoringStartResponse>(
      `/api/monitoring/start?${params.toString()}`
    );
    return response.data;
  },

  /**
   * Stop continuous monitoring
   */
  stopMonitoring: async (): Promise<MonitoringStopResponse> => {
    const response = await apiClient.post<MonitoringStopResponse>('/api/monitoring/stop');
    return response.data;
  },

  /**
   * Get current monitoring status and threat counts
   */
  getMonitoringStatus: async (): Promise<MonitoringStatusResponse> => {
    const response = await apiClient.get<MonitoringStatusResponse>('/api/monitoring/status');
    return response.data;
  },

  // ============================================================
  // Vulnerability Mapping Endpoints
  // ============================================================

  /**
   * Predict vulnerabilities for a CCTV device
   */
  predictVulnerabilities: async (
    manufacturer: string,
    model: string,
    firmware?: string,
    openPorts?: number[]
  ): Promise<VulnerabilityPredictionResponse> => {
    const params = new URLSearchParams({
      manufacturer,
      model,
    });
    if (firmware) {
      params.append('firmware', firmware);
    }
    if (openPorts && openPorts.length > 0) {
      params.append('open_ports', openPorts.join(','));
    }
    const response = await apiClient.post<VulnerabilityPredictionResponse>(
      `/api/vulnerability/predict?${params.toString()}`
    );
    return response.data;
  },

  /**
   * Get vulnerability database
   */
  getVulnerabilityDatabase: async (
    manufacturer?: string,
    severity?: string
  ): Promise<VulnerabilityDatabaseResponse> => {
    const params = new URLSearchParams();
    if (manufacturer) {
      params.append('manufacturer', manufacturer);
    }
    if (severity) {
      params.append('severity', severity);
    }
    const url = params.toString() ? `/api/vulnerability/database?${params.toString()}` : '/api/vulnerability/database';
    const response = await apiClient.get<VulnerabilityDatabaseResponse>(url);
    return response.data;
  },

  /**
   * Get supported manufacturers
   */
  getManufacturers: async (): Promise<ManufacturersResponse> => {
    const response = await apiClient.get<ManufacturersResponse>('/api/vulnerability/manufacturers');
    return response.data;
  },

  /**
   * Get default credentials database
   */
  getDefaultCredentials: async (manufacturer?: string): Promise<CredentialsResponse> => {
    const url = manufacturer
      ? `/api/vulnerability/credentials?manufacturer=${encodeURIComponent(manufacturer)}`
      : '/api/vulnerability/credentials';
    const response = await apiClient.get<CredentialsResponse>(url);
    return response.data;
  },

  /**
   * Get vulnerability types and descriptions
   */
  getVulnerabilityTypes: async (): Promise<VulnerabilityTypesResponse> => {
    const response = await apiClient.get<VulnerabilityTypesResponse>('/api/vulnerability/types');
    return response.data;
  },

  /**
   * Train/retrain vulnerability prediction model
   */
  trainVulnerabilityModel: async (augmentFactor: number = 15): Promise<TrainModelResponse> => {
    const response = await apiClient.post<TrainModelResponse>(
      `/api/vulnerability/train?augment_factor=${augmentFactor}`
    );
    return response.data;
  },
};

