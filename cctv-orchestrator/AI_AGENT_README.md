# DICS AI Agent

**AI-powered threat detection and response agent for the Decentralized IoT CCTV Security Framework**

## Overview

The AI Agent is the "brain" layer of DICS, sitting between the ML model and the orchestrator. It receives alerts from the ML system, makes intelligent decisions about how to respond, executes prevention actions through the orchestrator, generates threat reports, and stores them immutably in the blockchain.

## Architecture

```
┌─────────────┐     ┌─────────────────────────────────────────────────────┐     ┌──────────────┐
│             │     │                    AI AGENT                         │     │              │
│  ML Model   │────▶│  ┌───────────┐  ┌────────────┐  ┌────────────────┐ │────▶│ Orchestrator │
│             │     │  │ Decision  │  │  Report    │  │   Blockchain   │ │     │   (nftables) │
│  (alerts)   │     │  │  Engine   │  │ Generator  │  │   Connector    │ │     │              │
└─────────────┘     │  └───────────┘  └────────────┘  └────────────────┘ │     └──────────────┘
                    │                                                     │
                    │  ┌───────────┐  ┌────────────┐  ┌────────────────┐ │     ┌──────────────┐
                    │  │  Storage  │  │   Admin    │  │   Escalation   │ │────▶│  Blockchain  │
                    │  │   (DB)    │  │   APIs     │  │   Handler      │ │     │   Storage    │
                    │  └───────────┘  └────────────┘  └────────────────┘ │     └──────────────┘
                    └─────────────────────────────────────────────────────┘
```

## Features

### 1. ML Alert Processing
- Receives alerts from ML model via `/ml/alert` endpoint
- Validates and enriches alert data
- Tracks event correlation across devices and IPs

### 2. Intelligent Decision Making
The Decision Engine analyzes alerts and makes one of four decisions:

| Decision | Criteria | Action |
|----------|----------|--------|
| **AUTO_BLOCK** | High risk (≥0.8) + High confidence (≥0.85) | Immediate blocking via orchestrator |
| **ESCALATE** | Medium-high risk (0.6-0.8) OR high risk with low confidence | Create escalation for human approval |
| **MONITOR** | Medium risk (≥0.5) | Log for monitoring, no blocking |
| **IGNORE** | Low risk (<0.3) OR whitelisted IPs | No action taken |

The decision engine considers:
- Original risk score and confidence from ML
- Attack type severity weights (DDoS=1.2x, data exfiltration=1.3x, etc.)
- IP reputation and history
- Device correlation (multiple alerts from same device)
- Coordinated attack patterns (same attack on multiple devices)
- Whitelist checking

### 3. Orchestrator Integration
- Sends blocking commands to the orchestrator
- Handles retry logic with exponential backoff
- Monitors orchestrator health

### 4. Threat Report Generation
Each processed alert generates a comprehensive report containing:
- Original event details
- AI decision with reasoning
- Actions performed
- Firewall changes
- Timestamps
- Blockchain references

### 5. Blockchain Storage
- Stores report hashes in blockchain for immutability
- Provides verification capabilities
- Maintains audit trail

### 6. Admin APIs
- List and filter threat reports
- View blockchain transactions
- Monitor agent metrics
- Debug decision engine state

## Installation

```bash
# Navigate to project directory
cd D:\Projects\cctv-orchestrator

# Install dependencies
pip install -r requirements.txt
```

## Running the AI Agent

### Start the Orchestrator (if not running)
```bash
uvicorn app.main:app --host 0.0.0.0 --port 8001 --reload
```

### Start the AI Agent
```bash
uvicorn ai_agent.main:app --host 0.0.0.0 --port 8002 --reload
```

## Configuration

Configuration can be set via environment variables or `agent_config.yml`:

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `ORCHESTRATOR_URL` | Orchestrator base URL | `http://127.0.0.1:8001` |
| `AUTO_BLOCK_MIN_RISK` | Minimum risk for auto-block | `0.8` |
| `BLOCKCHAIN_ENABLED` | Enable blockchain storage | `true` |
| `AGENT_DB_URL` | Database connection URL | `sqlite:///ai_agent.db` |
| `AGENT_LOG_LEVEL` | Logging level | `INFO` |
| `WHITELIST_IPS` | Comma-separated whitelist | `127.0.0.1` |

## API Endpoints

### ML Alert Input
```
POST /ml/alert
```
Receive and process an ML alert.

**Request Body:**
```json
{
  "event_id": "abc123",
  "timestamp": "2025-11-30T06:40:00Z",
  "attack_type": "brute_force",
  "risk_score": 0.92,
  "confidence": 0.98,
  "src_ips": ["198.51.100.5"],
  "device": {
    "id": 10005,
    "ip": "10.0.0.5"
  },
  "evidence": {},
  "metadata": {}
}
```

**Response:**
```json
{
  "status": "processed",
  "event_id": "abc123",
  "decision": {
    "decision_type": "auto_block",
    "adjusted_risk_score": 0.92,
    "reasoning": ["Applied attack type weight 1.0 for 'brute_force'", ...],
    "requires_human_approval": false
  },
  "report_id": "550e8400-e29b-41d4-a716-446655440000",
  "blockchain_tx_id": "tx_abc123def456",
  "message": "Alert processed: auto_block"
}
```

### Escalation Management
```
GET /api/escalations              # List pending escalations
POST /api/escalations/{id}/approve # Approve with ?approver=admin&reason=...
POST /api/escalations/{id}/deny    # Deny with ?approver=admin&reason=...
```

### Threat Reports
```
GET /api/reports                  # List reports (with filters)
GET /api/reports/{report_id}      # Get specific report
GET /api/reports/event/{event_id} # Get report by event ID
```

### Blockchain
```
GET /api/blockchain/status        # Blockchain connection status
GET /api/blockchain/transactions  # Recent transactions
GET /api/blockchain/transaction/{tx_id}  # Specific transaction
POST /api/blockchain/verify       # Verify report integrity
```

### Admin/Debug
```
GET /health                       # Health check
GET /status                       # Agent status
GET /api/admin/metrics            # Detailed metrics
GET /api/admin/config             # Current configuration
GET /api/admin/orchestrator       # Orchestrator status
GET /api/admin/decision-engine    # Decision engine state
POST /api/admin/recovery          # Trigger state recovery
```

### Testing
```
POST /api/test/simulate-alert     # Simulate an alert for testing
```

## Threat Report Schema

```json
{
  "report_id": "uuid",
  "event_id": "string",
  "timestamp": "ISO8601",
  "generated_at": "ISO8601",
  
  "attack_type": "string",
  "original_risk_score": 0.0-1.0,
  "confidence": 0.0-1.0,
  "src_ips": ["ip1", "ip2"],
  "device": { "id": 123, "ip": "10.0.0.1", ... },
  
  "decision": {
    "decision_id": "uuid",
    "decision_type": "auto_block|monitor|escalate|ignore",
    "original_risk_score": 0.0-1.0,
    "adjusted_risk_score": 0.0-1.0,
    "confidence": 0.0-1.0,
    "reasoning": ["reason1", "reason2"],
    "factors": { "attack_weight": 1.0, ... },
    "recommended_actions": ["block_ips", "notify"],
    "requires_human_approval": false
  },
  
  "actions_performed": [
    {
      "action_type": "send_to_orchestrator",
      "success": true,
      "details": {},
      "executed_at": "ISO8601"
    }
  ],
  
  "firewall_changes": [
    { "action": "block", "ip": "198.51.100.5", "timestamp": "ISO8601" }
  ],
  
  "orchestrator_response": { "status": "executed", "playbook_id": "..." },
  "overall_status": "success|partial_failure|failed|pending_approval",
  
  "blockchain_tx_id": "tx_...",
  "blockchain_hash": "sha256...",
  
  "metadata": { "agent_version": "1.0.0", ... }
}
```

## Testing

### Run Unit Tests
```bash
pytest tests/test_decision_engine.py -v
pytest tests/test_agent.py -v
pytest tests/test_api.py -v
```

### Run E2E Test
```bash
# Ensure both services are running first
python tests/test_e2e.py
```

### Manual Testing
```bash
# Simulate a high-risk alert
curl -X POST "http://localhost:8002/api/test/simulate-alert?attack_type=brute_force&risk_score=0.9&confidence=0.95"

# Send a real ML alert
curl -X POST "http://localhost:8002/ml/alert" \
  -H "Content-Type: application/json" \
  -d '{
    "event_id": "test-001",
    "timestamp": "2025-11-30T10:00:00Z",
    "attack_type": "brute_force",
    "risk_score": 0.92,
    "confidence": 0.95,
    "src_ips": ["198.51.100.5"],
    "device": {"id": 10005, "ip": "10.0.0.5"}
  }'
```

## Database

The AI Agent uses SQLite by default with three tables:

1. **threat_reports** - Stores all generated threat reports
2. **escalations** - Tracks pending human approvals
3. **agent_metrics** - Records operational metrics

Database location: `ai_agent.db` (configurable)

## Blockchain Integration

The current implementation uses a simulated blockchain for development. For production, integrate with:

- **Ethereum**: Use web3.py to connect to an Ethereum node
- **Hyperledger**: Connect to Hyperledger Fabric network
- **Custom Chain**: Implement your own chain protocol

The blockchain stores:
- Report hash (SHA-256)
- Report ID and event ID
- Attack type and decision
- Timestamp

## Improvement Suggestions

### 1. Enhanced Decision Making
- Add reinforcement learning for threshold optimization
- Implement time-based risk decay
- Add geographic IP analysis

### 2. Better Correlation
- Implement sliding window event clustering
- Add ML-based anomaly correlation
- Cross-device attack pattern recognition

### 3. Explainability
- Generate natural language explanations
- Visual decision tree traces
- Confidence scoring explanations

### 4. Access Control
- Role-based access for escalations
- Multi-factor authentication
- Audit logging for admin actions

### 5. High Availability
- Redis-based distributed caching
- Database replication
- Load balancing for multiple agents

## Folder Structure

```
cctv-orchestrator/
├── ai_agent/
│   ├── __init__.py          # Package initialization
│   ├── main.py              # FastAPI application
│   ├── models.py            # Pydantic models
│   ├── config.py            # Configuration management
│   ├── agent.py             # Main agent coordinator
│   ├── decision_engine.py   # Decision logic
│   ├── orchestrator_connector.py  # Orchestrator HTTP client
│   ├── blockchain.py        # Blockchain integration
│   ├── report_generator.py  # Report creation
│   └── storage.py           # Database operations
├── tests/
│   ├── test_decision_engine.py
│   ├── test_agent.py
│   ├── test_api.py
│   └── test_e2e.py
├── app/                     # Existing orchestrator
├── playbooks/
├── agent_config.yml         # Agent configuration
├── requirements.txt
└── AI_AGENT_README.md       # This file
```

## Support

For issues or questions, refer to the main DICS documentation or contact the development team.

---

**DICS AI Agent v1.0.0** - Part of the Decentralized IoT CCTV Security Framework





