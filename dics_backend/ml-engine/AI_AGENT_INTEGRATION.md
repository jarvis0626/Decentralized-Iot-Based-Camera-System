# AI Agent Integration

## Overview

The ML Engine is now integrated with the DICS AI Agent (`cctv-orchestrator/ai_agent`). When threats are detected during continuous monitoring, the ML Engine automatically sends alerts to the AI Agent for intelligent triage and automated response.

## How It Works

### 1. Threat Detection
The ML Engine detects threats in 6 categories:
- **C&C** (Command & Control) - Device communicating with attacker's server
- **Botnet** - Device infected with bot malware (Okiru, Mirai, Gafgyt)
- **DDoS** - Denial of Service attacks
- **PortScan** - Network scanning/reconnaissance
- **Malware** - Generic malicious activity
- **Benign** - Normal traffic (not sent to AI Agent)

### 2. Risk Score Calculation
Risk scores are calculated based on:
- **Base Risk** (by threat severity):
  - Botnet: **0.90** (Critical - device infected)
  - C&C: **0.85** (Critical - device compromised)
  - DDoS: **0.75** (High - service disruption)
  - Malware: **0.70** (High - malicious activity)
  - PortScan: **0.50** (Medium - reconnaissance)

- **Confidence Multiplier** (by detection count):
  - More detections = higher confidence
  - Example: 5+ Botnet detections = 95% confidence

### 3. Alert Generation
When a threat exceeds its threshold, the ML Engine:
1. Calculates risk score and confidence
2. Extracts source IPs from the fusion result
3. Creates an MLAlert payload
4. Sends it to the AI Agent at `http://127.0.0.1:8002/ml/alert`

### 4. AI Agent Triage
The AI Agent processes each alert and makes one of four decisions:

| Decision | Criteria | Action |
|----------|----------|--------|
| **AUTO_MITIGATE** | Risk ≥ 0.75 AND Confidence ≥ 0.80 | Immediate blocking via orchestrator |
| **ESCALATE** | Risk ≥ 0.92 (critical) | Human review required |
| **MONITOR** | Risk ≥ 0.35 (medium) | Log and observe |
| **IGNORE** | Risk < 0.35 | No action |

### 5. Attack Type Weights
The AI Agent applies severity weights to attack types:

| Attack Type | Weight | Reason |
|-------------|--------|--------|
| `botnet_activity` | 1.5x | Most critical - device infected |
| `c2_communication` | 1.4x | Critical - device compromised |
| `ddos` | 1.3x | High - service disruption |
| `malware` | 1.3x | High - malicious activity |
| `port_scan` | 0.8x | Medium - reconnaissance |

## Configuration

### AI Agent URL
Default: `http://127.0.0.1:8002`

To change:
```python
# In ai_agent_client.py
AI_AGENT_URL = "http://your-ai-agent:8002"
```

Or via environment variable:
```bash
export AI_AGENT_URL="http://your-ai-agent:8002"
```

### Threat Thresholds
Thresholds for sending alerts to AI Agent:

```python
THREAT_THRESHOLDS = {
    "c2": 3,       # 3+ C&C threats = alert
    "botnet": 2,   # 2+ Botnet threats = alert (critical)
    "ddos": 5,     # 5+ DDoS threats = alert
    "portscan": 10,  # 10+ PortScan threats = alert
    "malware": 3   # 3+ Malware threats = alert
}
```

## API Response

The monitoring status endpoint now includes AI Agent information:

```json
{
  "active": true,
  "threat_counts": {
    "c2": 5,
    "botnet": 2,
    "ddos": 0,
    "portscan": 0,
    "malware": 0
  },
  "ai_agent_responses": [
    {
      "threat_type": "Botnet",
      "report_id": "550e8400-e29b-41d4-a716-446655440000",
      "action": "auto_mitigate",
      "severity": "critical"
    }
  ],
  "ai_agent_available": true
}
```

## Files Modified

### New Files
- `dics_backend/ml-engine/ai_agent_client.py` - AI Agent integration client

### Modified Files
- `dics_backend/ml-engine/api.py` - Added alert sending to monitoring loop
- `cctv-orchestrator/ai_agent/config.py` - Added new attack types and weights
- `dics_backend/ml-engine/requirements.txt` - Added `requests` library

## Testing

### 1. Start AI Agent
```bash
cd cctv-orchestrator
uvicorn ai_agent.main:app --host 0.0.0.0 --port 8002 --reload
```

### 2. Start ML Engine
```bash
cd dics_backend/ml-engine
uvicorn api:app --host 0.0.0.0 --port 8000 --reload
```

### 3. Start Monitoring
```bash
curl -X POST "http://localhost:8000/monitor/start?rtsp_url=rtsp://camera:554/stream"
```

### 4. Check AI Agent Responses
```bash
# Check monitoring status (includes AI Agent responses)
curl http://localhost:8000/monitor/status

# Check AI Agent reports
curl http://localhost:8002/api/reports
```

## Risk Score Examples

### Botnet Detection (Critical)
- **Detections**: 3 Botnet flows
- **Base Risk**: 0.90 (Botnet)
- **Confidence**: 0.90 (3 detections)
- **Final Risk**: 0.90 × 0.90 = **0.81**
- **AI Agent Decision**: AUTO_MITIGATE (if confidence ≥ 0.80)

### C&C Detection (Critical)
- **Detections**: 5 C&C flows
- **Base Risk**: 0.85 (C&C)
- **Confidence**: 0.90 (5 detections)
- **Final Risk**: 0.85 × 0.90 = **0.77**
- **AI Agent Decision**: AUTO_MITIGATE (if confidence ≥ 0.80)

### PortScan Detection (Medium)
- **Detections**: 15 PortScan flows
- **Base Risk**: 0.50 (PortScan)
- **Confidence**: 0.75 (15 detections)
- **Final Risk**: 0.50 × 0.75 = **0.38**
- **AI Agent Decision**: MONITOR (0.35 ≤ risk < 0.75)

## Troubleshooting

### AI Agent Not Available
If the AI Agent is not running or unreachable:
- ML Engine will log a warning but continue monitoring
- Alerts will not be sent (no errors thrown)
- Check `ai_agent_available: false` in monitoring status

### Check AI Agent Health
```bash
curl http://localhost:8002/health
```

### View AI Agent Logs
AI Agent logs show:
- Alert received from ML Engine
- Decision made (AUTO_MITIGATE, ESCALATE, etc.)
- Actions executed via orchestrator
- Report generated

## Next Steps

1. **Orchestrator Integration**: Ensure orchestrator is running to execute mitigation actions
2. **Blockchain Storage**: AI Agent can store threat reports in blockchain (if configured)
3. **Custom Weights**: Adjust attack type weights in `cctv-orchestrator/ai_agent/config.py`
4. **Threshold Tuning**: Adjust threat thresholds in `api.py` based on your network

---

**Integration Complete** ✅

The ML Engine now automatically forwards threats to the AI Agent for intelligent triage and response!

