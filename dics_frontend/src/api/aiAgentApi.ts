import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090';

const aiAgentApi = axios.create({
  baseURL: `${API_BASE_URL}/api/ai-agent`,
  headers: {
    'Content-Type': 'application/json',
  },
});

export interface ThreatReport {
  report_id: string;
  generated_at: string;
  event_id: string;
  event_timestamp: string;
  device: {
    id: number;
    ip?: string;
    mac?: string;
    vendor?: string;
    model?: string;
    location?: string;
    firmware?: string;
  };
  attack_type: string;
  severity: 'critical' | 'high' | 'medium' | 'low' | 'info';
  ml_risk_score: number;
  ml_confidence: number;
  adjusted_risk_score: number;
  source_ips: string[];
  indicators: Record<string, any>;
  triage_action: 'auto_mitigate' | 'escalate' | 'monitor' | 'ignore';
  decision_reasoning: string[];
  risk_factors: Record<string, any>;
  orchestrator_status: string;
  actions_executed: Array<{
    action_type: string;
    target: string;
    success: boolean;
    details: Record<string, any>;
    executed_at: string;
  }>;
  playbook_used?: string;
  recommended_actions: string[];
  follow_up_required: boolean;
  processing_time_ms?: number;
  agent_version: string;
}

export interface AgentStatus {
  agent_name: string;
  agent_version: string;
  status: string;
  uptime_seconds: number;
  alerts_processed: number;
  last_alert_at?: string;
  orchestrator_healthy: boolean;
  decision_engine: {
    tracked_devices: number;
    tracked_ips: number;
    recent_blocks: number;
  };
  reports: {
    total: number;
    by_severity: Record<string, number>;
    by_action: Record<string, number>;
  };
}

export interface ReportListResponse {
  count: number;
  reports: ThreatReport[];
}

export const aiAgentApiClient = {
  /**
   * Get AI Agent status and statistics
   */
  async getStatus(): Promise<AgentStatus> {
    const response = await aiAgentApi.get<AgentStatus>('/status');
    return response.data;
  },

  /**
   * List threat reports with optional filters
   */
  async getThreatReports(params?: {
    limit?: number;
    offset?: number;
    severity?: string;
    action?: string;
    attack_type?: string;
  }): Promise<ReportListResponse> {
    const response = await aiAgentApi.get<ReportListResponse>('/reports', { params });
    return response.data;
  },

  /**
   * Get a specific threat report by ID
   */
  async getThreatReportById(reportId: string): Promise<ThreatReport> {
    const response = await aiAgentApi.get<ThreatReport>(`/reports/${reportId}`);
    return response.data;
  },

  /**
   * Get threat report by event ID
   */
  async getThreatReportByEventId(eventId: string): Promise<ThreatReport> {
    const response = await aiAgentApi.get<ThreatReport>(`/reports/event/${eventId}`);
    return response.data;
  },

  /**
   * Get AI Agent statistics
   */
  async getStatistics(): Promise<Record<string, any>> {
    const response = await aiAgentApi.get('/stats');
    return response.data;
  },

  /**
   * Get AI Agent configuration
   */
  async getConfiguration(): Promise<Record<string, any>> {
    const response = await aiAgentApi.get('/config');
    return response.data;
  },

  /**
   * Check if AI Agent is healthy
   */
  async checkHealth(): Promise<boolean> {
    try {
      const response = await aiAgentApi.get<{ status: string; available: boolean }>('/health');
      return response.data.available;
    } catch {
      return false;
    }
  },
};

export default aiAgentApiClient;

