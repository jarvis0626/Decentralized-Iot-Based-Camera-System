// TypeScript types derived from backend DTOs and models

export interface PortInfo {
  port: number;
  protocol: string;
  service: string;
  banner: string;
}

export interface Device {
  id: number;
  ip: string;
  vendor?: string;
  manufacturer?: string;
  model?: string;
  firmwareVersion?: string;
  serialNumber?: string;
  macAddress?: string;
  rtspUrl?: string;
  firmwareAgeDays?: number;
  cveCount?: number;
  riskScore?: number;
  riskLevel?: 'LOW' | 'MEDIUM' | 'HIGH' | 'Low' | 'Medium' | 'High';
  approved?: boolean;
  geoLat?: number;
  geoLon?: number;
  firstSeen?: string;
  lastSeen?: string;
  ports?: PortInfo[];
  cveIds?: string[];
  snapshots?: string[];
  blockchainStatus?: 'pending' | 'confirmed' | 'rejected';
  source?: string;
}

export interface ShodanDeviceRecord {
  id?: string;
  device_id?: string;
  job_id?: string;
  ip: string;
  source?: string;
  raw_shodan?: any;
  ports?: number[];
  banners?: Record<string, string>;
  vendor?: string;
  product?: string;
  model?: string;
  cpe?: string;
  asn?: string;
  isp?: string;
  lat?: number;
  lon?: number;
  country?: string;
  city?: string;
  first_seen?: string;
  last_seen?: string;
  threat_score?: number;
  cve_list?: string[];
  merged?: boolean;
}

export interface ScanJobStatus {
  job_id: string;
  status: string;
  total_found: number;
  processed: number;
  cidr: string;
  query?: string;
  merge_with_global?: boolean;
  max_results?: number;
  last_error?: string;
}

export interface Cve {
  id: number;
  cveId: string;
  score?: number;
  description?: string;
  severity?: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW' | 'UNKNOWN';
  publishedDate?: string;
  vendor?: string;
  product?: string;
  device?: Device;
}

export interface Alert {
  id: number;
  ip: string;
  attackType: string;
  confidence: number;
  acknowledged: boolean;
  timestamp: string;
  device?: Device;
}

export interface SummaryDto {
  totalDevices: number;
  highRiskCount: number;
  totalCves: number;
}

// WhatsApp Alert Request
export interface WhatsAppAlertRequest {
  phoneNumber: string;
  message: string;
}

// Blockchain types (placeholder)
export interface BlockchainNode {
  id: string;
  address: string;
  reputation: number;
  lastSeen: string;
}

export interface BlockchainBlock {
  hash: string;
  canonical: string;
  timestamp: string;
  nonce: string;
}

export interface DeviceReputation {
  deviceId: number;
  trustScore: number;
  peerVotes: number;
  lastUpdated: string;
}

// ML Analytics types (placeholder)
export interface MLRiskPrediction {
  deviceId: number;
  classicalRiskScore: number;
  mlPredictedRiskScore: number;
  confidence: number;
  modelVersion: string;
}

export interface VulnerabilityPrediction {
  cveId: string;
  predictedProbability: number;
  predictedDate: string;
}

export interface AnomalyDetection {
  timestamp: string;
  anomalyScore: number;
  deviceId: number;
  description: string;
}

// CIDR Intelligence types
export interface ServiceInfo {
  port: number;
  service?: string;
  version?: string;
}

export interface CveInfo {
  cveId: string;
  severity?: string;
  description?: string;
}

export interface IpExposureData {
  ip: string;
  country?: string;
  city?: string;
  region?: string;
  isp?: string;
  asn?: string;
  organization?: string;
  openPorts?: number[];
  services?: ServiceInfo[];
  cves?: CveInfo[];
  riskScore?: number;
  riskLevel?: string;
  coordinates?: {
    lat: number;
    lon: number;
  };
}

export interface CidrIntelligenceResult {
  totalIpsAnalyzed: number;
  results: IpExposureData[];
}

export interface CidrIntelligenceRequest {
  cidrRanges: string[];
  maxIpsPerRange?: number;
  ports?: string;
  scanDelayMs?: number;
}

