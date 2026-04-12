import { useState, useEffect } from 'react';
import { aiAgentApiClient, type ThreatReport, type AgentStatus } from '../api/aiAgentApi';
import {
  Brain,
  Shield,
  AlertTriangle,
  CheckCircle2,
  XCircle,
  Clock,
  Activity,
  RefreshCw,
  Filter,
  Search,
  ExternalLink,
  Zap,
  Eye,
  Ban,
  UserCheck,
} from 'lucide-react';

export function AIAgent() {
  const [agentStatus, setAgentStatus] = useState<AgentStatus | null>(null);
  const [reports, setReports] = useState<ThreatReport[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedReport, setSelectedReport] = useState<ThreatReport | null>(null);
  
  // Filters
  const [severityFilter, setSeverityFilter] = useState<string>('all');
  const [actionFilter, setActionFilter] = useState<string>('all');
  const [attackTypeFilter, setAttackTypeFilter] = useState<string>('all');

  useEffect(() => {
    loadData();
    
    // Poll every 10 seconds for real-time updates
    const interval = setInterval(loadData, 10000);
    
    return () => clearInterval(interval);
  }, [severityFilter, actionFilter, attackTypeFilter]);

  const loadData = async () => {
    try {
      setError(null);
      const [status, reportsData] = await Promise.all([
        aiAgentApiClient.getStatus().catch(() => null),
        aiAgentApiClient.getThreatReports({
          limit: 100,
          severity: severityFilter !== 'all' ? severityFilter : undefined,
          action: actionFilter !== 'all' ? actionFilter : undefined,
          attack_type: attackTypeFilter !== 'all' ? attackTypeFilter : undefined,
        }).catch(() => ({ count: 0, reports: [] })),
      ]);
      
      setAgentStatus(status);
      setReports(reportsData.reports || []);
    } catch (err: any) {
      setError(err.message || 'Failed to load AI Agent data');
      console.error('AI Agent error:', err);
    } finally {
      setLoading(false);
    }
  };

  const getSeverityColor = (severity: string) => {
    switch (severity) {
      case 'critical': return 'text-red-400 bg-red-500/10 border-red-500/50';
      case 'high': return 'text-orange-400 bg-orange-500/10 border-orange-500/50';
      case 'medium': return 'text-yellow-400 bg-yellow-500/10 border-yellow-500/50';
      case 'low': return 'text-blue-400 bg-blue-500/10 border-blue-500/50';
      default: return 'text-gray-400 bg-gray-500/10 border-gray-500/50';
    }
  };

  const getActionIcon = (action: string) => {
    switch (action) {
      case 'auto_mitigate': return <Zap className="text-red-400" size={16} />;
      case 'escalate': return <AlertTriangle className="text-orange-400" size={16} />;
      case 'monitor': return <Eye className="text-yellow-400" size={16} />;
      case 'ignore': return <Ban className="text-gray-400" size={16} />;
      default: return <Activity className="text-gray-400" size={16} />;
    }
  };

  const formatDate = (dateString: string) => {
    return new Date(dateString).toLocaleString();
  };

  if (loading && !agentStatus) {
    return (
      <div className="flex items-center justify-center h-64">
        <RefreshCw className="animate-spin text-blue-400" size={32} />
      </div>
    );
  }

  if (!agentStatus) {
    return (
      <div className="bg-dark-surface border border-red-500/50 rounded-lg p-8 text-center">
        <XCircle className="mx-auto text-red-400 mb-4" size={48} />
        <h3 className="text-xl font-semibold text-red-400 mb-2">AI Agent Unavailable</h3>
        <p className="text-gray-400 mb-4">
          The AI Agent service is not running or not reachable.
        </p>
        <p className="text-sm text-gray-500">
          Make sure the AI Agent is started on port 8002.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold text-white mb-2">AI Agent</h1>
          <p className="text-gray-400">Intelligent threat triage and automated response</p>
        </div>
        <button
          onClick={loadData}
          className="flex items-center gap-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 rounded-lg text-white transition-colors"
        >
          <RefreshCw className={loading ? 'animate-spin' : ''} size={18} />
          Refresh
        </button>
      </div>

      {/* Status Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <div className="flex items-center justify-between mb-2">
            <Activity className="text-blue-400" size={20} />
            <span className={`px-2 py-1 rounded text-xs font-medium ${
              agentStatus.status === 'running' 
                ? 'bg-green-500/20 text-green-400' 
                : 'bg-red-500/20 text-red-400'
            }`}>
              {agentStatus.status}
            </span>
          </div>
          <h3 className="text-2xl font-bold text-white">{agentStatus.alerts_processed}</h3>
          <p className="text-sm text-gray-400">Alerts Processed</p>
        </div>

        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <div className="flex items-center justify-between mb-2">
            <Clock className="text-yellow-400" size={20} />
          </div>
          <h3 className="text-2xl font-bold text-white">
            {Math.floor(agentStatus.uptime_seconds / 3600)}h {Math.floor((agentStatus.uptime_seconds % 3600) / 60)}m
          </h3>
          <p className="text-sm text-gray-400">Uptime</p>
        </div>

        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <div className="flex items-center justify-between mb-2">
            <Shield className="text-purple-400" size={20} />
            <span className={`px-2 py-1 rounded text-xs font-medium ${
              agentStatus.orchestrator_healthy 
                ? 'bg-green-500/20 text-green-400' 
                : 'bg-red-500/20 text-red-400'
            }`}>
              {agentStatus.orchestrator_healthy ? 'Connected' : 'Disconnected'}
            </span>
          </div>
          <h3 className="text-2xl font-bold text-white">{agentStatus.reports?.total || 0}</h3>
          <p className="text-sm text-gray-400">Total Reports</p>
        </div>

        <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
          <div className="flex items-center justify-between mb-2">
            <Brain className="text-green-400" size={20} />
          </div>
          <h3 className="text-2xl font-bold text-white">{agentStatus.decision_engine?.tracked_devices || 0}</h3>
          <p className="text-sm text-gray-400">Tracked Devices</p>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
        <div className="flex items-center gap-4 flex-wrap">
          <Filter className="text-gray-400" size={18} />
          <select
            value={severityFilter}
            onChange={(e) => setSeverityFilter(e.target.value)}
            className="bg-dark-bg border border-dark-border rounded px-3 py-2 text-white text-sm"
          >
            <option value="all">All Severities</option>
            <option value="critical">Critical</option>
            <option value="high">High</option>
            <option value="medium">Medium</option>
            <option value="low">Low</option>
            <option value="info">Info</option>
          </select>
          <select
            value={actionFilter}
            onChange={(e) => setActionFilter(e.target.value)}
            className="bg-dark-bg border border-dark-border rounded px-3 py-2 text-white text-sm"
          >
            <option value="all">All Actions</option>
            <option value="auto_mitigate">Auto Mitigate</option>
            <option value="escalate">Escalate</option>
            <option value="monitor">Monitor</option>
            <option value="ignore">Ignore</option>
          </select>
          <select
            value={attackTypeFilter}
            onChange={(e) => setAttackTypeFilter(e.target.value)}
            className="bg-dark-bg border border-dark-border rounded px-3 py-2 text-white text-sm"
          >
            <option value="all">All Attack Types</option>
            <option value="c2_communication">C&C Communication</option>
            <option value="botnet_activity">Botnet Activity</option>
            <option value="ddos">DDoS</option>
            <option value="malware">Malware</option>
            <option value="port_scan">Port Scan</option>
          </select>
        </div>
      </div>

      {/* Reports Table */}
      <div className="bg-dark-surface border border-dark-border rounded-lg overflow-hidden">
        <div className="p-6 border-b border-dark-border">
          <h2 className="text-xl font-semibold text-white">Threat Reports ({reports.length})</h2>
        </div>
        
        {reports.length === 0 ? (
          <div className="p-12 text-center">
            <Shield className="mx-auto text-gray-500 mb-4" size={48} />
            <p className="text-gray-400">No threat reports found</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead className="bg-dark-bg border-b border-dark-border">
                <tr>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Time</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Event ID</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Attack Type</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Severity</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Risk Score</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Action</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Device</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-400 uppercase">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-dark-border">
                {reports.map((report) => (
                  <tr key={report.report_id} className="hover:bg-dark-bg/50 transition-colors">
                    <td className="px-6 py-4 text-sm text-gray-400">
                      {formatDate(report.event_timestamp)}
                    </td>
                    <td className="px-6 py-4 text-sm text-white font-mono">
                      {report.event_id.substring(0, 12)}...
                    </td>
                    <td className="px-6 py-4 text-sm text-white">
                      {report.attack_type.replace(/_/g, ' ').toUpperCase()}
                    </td>
                    <td className="px-6 py-4">
                      <span className={`px-2 py-1 rounded text-xs font-medium border ${getSeverityColor(report.severity)}`}>
                        {report.severity.toUpperCase()}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-sm text-white">
                      {(report.adjusted_risk_score * 100).toFixed(1)}%
                    </td>
                    <td className="px-6 py-4">
                      <div className="flex items-center gap-2">
                        {getActionIcon(report.triage_action)}
                        <span className="text-sm text-gray-400 capitalize">
                          {report.triage_action.replace(/_/g, ' ')}
                        </span>
                      </div>
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-400">
                      {report.device.ip || `ID: ${report.device.id}`}
                    </td>
                    <td className="px-6 py-4">
                      <button
                        onClick={() => setSelectedReport(report)}
                        className="text-blue-400 hover:text-blue-300 text-sm flex items-center gap-1"
                      >
                        <Eye size={14} />
                        View
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Report Detail Modal */}
      {selectedReport && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
          <div className="bg-dark-surface border border-dark-border rounded-lg max-w-4xl w-full max-h-[90vh] overflow-y-auto">
            <div className="p-6 border-b border-dark-border flex items-center justify-between">
              <h2 className="text-2xl font-bold text-white">Threat Report Details</h2>
              <button
                onClick={() => setSelectedReport(null)}
                className="text-gray-400 hover:text-white"
              >
                <XCircle size={24} />
              </button>
            </div>
            
            <div className="p-6 space-y-6">
              {/* Overview */}
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <p className="text-sm text-gray-400 mb-1">Event ID</p>
                  <p className="text-white font-mono">{selectedReport.event_id}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-400 mb-1">Report ID</p>
                  <p className="text-white font-mono">{selectedReport.report_id}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-400 mb-1">Attack Type</p>
                  <p className="text-white">{selectedReport.attack_type.replace(/_/g, ' ').toUpperCase()}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-400 mb-1">Severity</p>
                  <span className={`px-3 py-1 rounded text-sm font-medium border ${getSeverityColor(selectedReport.severity)}`}>
                    {selectedReport.severity.toUpperCase()}
                  </span>
                </div>
              </div>

              {/* Risk Scores */}
              <div className="grid grid-cols-3 gap-4">
                <div className="bg-dark-bg rounded p-4">
                  <p className="text-sm text-gray-400 mb-1">ML Risk Score</p>
                  <p className="text-2xl font-bold text-white">{(selectedReport.ml_risk_score * 100).toFixed(1)}%</p>
                </div>
                <div className="bg-dark-bg rounded p-4">
                  <p className="text-sm text-gray-400 mb-1">Adjusted Risk</p>
                  <p className="text-2xl font-bold text-orange-400">{(selectedReport.adjusted_risk_score * 100).toFixed(1)}%</p>
                </div>
                <div className="bg-dark-bg rounded p-4">
                  <p className="text-sm text-gray-400 mb-1">Confidence</p>
                  <p className="text-2xl font-bold text-blue-400">{(selectedReport.ml_confidence * 100).toFixed(1)}%</p>
                </div>
              </div>

              {/* Decision */}
              <div className="bg-dark-bg rounded p-4">
                <h3 className="text-lg font-semibold text-white mb-3">AI Decision</h3>
                <div className="flex items-center gap-3 mb-3">
                  {getActionIcon(selectedReport.triage_action)}
                  <span className="text-white font-medium capitalize">
                    {selectedReport.triage_action.replace(/_/g, ' ')}
                  </span>
                </div>
                <div className="space-y-2">
                  <p className="text-sm text-gray-400">Reasoning:</p>
                  <ul className="list-disc list-inside space-y-1">
                    {selectedReport.decision_reasoning?.map((reason, idx) => (
                      <li key={idx} className="text-sm text-gray-300">{reason}</li>
                    ))}
                  </ul>
                </div>
              </div>

              {/* Device Info */}
              <div className="bg-dark-bg rounded p-4">
                <h3 className="text-lg font-semibold text-white mb-3">Device Information</h3>
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <p className="text-sm text-gray-400 mb-1">Device ID</p>
                    <p className="text-white">{selectedReport.device.id}</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-400 mb-1">IP Address</p>
                    <p className="text-white">{selectedReport.device.ip || 'Unknown'}</p>
                  </div>
                  {selectedReport.device.vendor && (
                    <div>
                      <p className="text-sm text-gray-400 mb-1">Vendor</p>
                      <p className="text-white">{selectedReport.device.vendor}</p>
                    </div>
                  )}
                  {selectedReport.device.model && (
                    <div>
                      <p className="text-sm text-gray-400 mb-1">Model</p>
                      <p className="text-white">{selectedReport.device.model}</p>
                    </div>
                  )}
                </div>
              </div>

              {/* Source IPs */}
              {selectedReport.source_ips && selectedReport.source_ips.length > 0 && (
                <div className="bg-dark-bg rounded p-4">
                  <h3 className="text-lg font-semibold text-white mb-3">Source IPs</h3>
                  <div className="flex flex-wrap gap-2">
                    {selectedReport.source_ips.map((ip, idx) => (
                      <span key={idx} className="px-3 py-1 bg-red-500/20 text-red-400 rounded text-sm font-mono">
                        {ip}
                      </span>
                    ))}
                  </div>
                </div>
              )}

              {/* Actions Executed */}
              {selectedReport.actions_executed && selectedReport.actions_executed.length > 0 && (
                <div className="bg-dark-bg rounded p-4">
                  <h3 className="text-lg font-semibold text-white mb-3">Actions Executed</h3>
                  <div className="space-y-2">
                    {selectedReport.actions_executed.map((action, idx) => (
                      <div key={idx} className="flex items-center justify-between p-3 bg-dark-surface rounded">
                        <div className="flex items-center gap-3">
                          {action.success ? (
                            <CheckCircle2 className="text-green-400" size={18} />
                          ) : (
                            <XCircle className="text-red-400" size={18} />
                          )}
                          <div>
                            <p className="text-white font-medium">{action.action_type}</p>
                            <p className="text-sm text-gray-400">Target: {action.target}</p>
                          </div>
                        </div>
                        <span className={`px-2 py-1 rounded text-xs ${
                          action.success 
                            ? 'bg-green-500/20 text-green-400' 
                            : 'bg-red-500/20 text-red-400'
                        }`}>
                          {action.success ? 'Success' : 'Failed'}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

