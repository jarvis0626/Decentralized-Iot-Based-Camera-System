# ai_agent/main.py
"""
DICS AI Agent - FastAPI Application
REST API for ML alert ingestion and threat report retrieval
"""
import logging
from typing import Optional
from contextlib import asynccontextmanager

from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware

from .models import (
    MLAlert, AlertResponse, ThreatReport, ReportListResponse,
    TriageAction, SeverityLevel, DeviceInfo
)
from .agent import get_agent
from .storage import get_report, get_report_by_event, list_reports, get_stats
from .orchestrator_client import get_orchestrator_client
from .config import get_config

# Logging
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s | %(name)s | %(levelname)s | %(message)s"
)
logger = logging.getLogger("ai_agent.api")


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Startup and shutdown events"""
    logger.info("Starting DICS AI Agent...")
    agent = get_agent()
    
    # Check orchestrator connectivity
    orch = get_orchestrator_client()
    if orch.check_health():
        logger.info("Orchestrator connection: OK")
    else:
        logger.warning("Orchestrator connection: FAILED - mitigation will not work")
    
    yield
    
    logger.info("Shutting down AI Agent...")
    orch.close()


app = FastAPI(
    title="DICS AI Agent",
    description="AI-driven threat triage and response for IoT CCTV Security",
    version="2.0.0",
    lifespan=lifespan
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


# ============================================================================
# Health & Status Endpoints
# ============================================================================

@app.get("/health")
def health():
    """Health check"""
    return {"status": "ok"}


@app.get("/status")
def status():
    """Get agent status and statistics"""
    return get_agent().get_status()


# ============================================================================
# ML Alert Endpoints
# ============================================================================

@app.post("/ml/alert", response_model=AlertResponse)
def process_ml_alert(alert: MLAlert):
    """
    Process an ML threat alert.
    
    The AI Agent will:
    1. Analyze the alert using AI-driven triage
    2. Execute mitigation actions for high-risk threats
    3. Generate a comprehensive threat report
    
    Returns the full ThreatReport in the response.
    """
    agent = get_agent()
    return agent.process_alert(alert)


@app.post("/api/alerts", response_model=AlertResponse)
def process_alert_legacy(alert: MLAlert):
    """Legacy endpoint (same as /ml/alert)"""
    return process_ml_alert(alert)


# ============================================================================
# Report Endpoints
# ============================================================================

@app.get("/api/reports", response_model=ReportListResponse)
def get_reports(
    limit: int = Query(50, ge=1, le=200),
    offset: int = Query(0, ge=0),
    severity: Optional[str] = Query(None, description="Filter by severity"),
    action: Optional[str] = Query(None, description="Filter by triage action"),
    attack_type: Optional[str] = Query(None, description="Filter by attack type")
):
    """
    List threat reports with optional filters.
    
    Filters:
    - severity: critical, high, medium, low, info
    - action: auto_mitigate, monitor, escalate, ignore
    - attack_type: brute_force, ddos, unauthorized_access, etc.
    """
    reports = list_reports(
        limit=limit,
        offset=offset,
        severity=severity,
        triage_action=action,
        attack_type=attack_type
    )
    return ReportListResponse(count=len(reports), reports=reports)


@app.get("/api/reports/{report_id}", response_model=ThreatReport)
def get_report_by_id(report_id: str):
    """Get a specific threat report by ID"""
    report = get_report(report_id)
    if not report:
        raise HTTPException(status_code=404, detail="Report not found")
    return report


@app.get("/api/reports/event/{event_id}", response_model=ThreatReport)
def get_report_by_event_id(event_id: str):
    """Get a threat report by event ID"""
    report = get_report_by_event(event_id)
    if not report:
        raise HTTPException(status_code=404, detail="Report not found")
    return report


# ============================================================================
# Admin Endpoints
# ============================================================================

@app.get("/api/stats")
def get_statistics():
    """Get report statistics"""
    return get_stats()


@app.get("/api/config")
def get_current_config():
    """Get current agent configuration (sanitized)"""
    config = get_config()
    return {
        "agent_name": config.agent_name,
        "agent_version": config.agent_version,
        "thresholds": config.thresholds.dict(),
        "attack_weights": config.attack_weights,
        "rate_limit": config.rate_limit.dict(),
        "whitelist_ips": config.whitelist_ips,
        "orchestrator_url": config.orchestrator_url,
    }


@app.get("/api/orchestrator/status")
def orchestrator_status():
    """Check orchestrator connection status"""
    orch = get_orchestrator_client()
    status = orch.get_status()
    status["health_check"] = orch.check_health()
    return status


# ============================================================================
# Demo/Test Endpoint
# ============================================================================

@app.post("/api/demo/simulate")
def simulate_alert(
    attack_type: str = Query("brute_force"),
    risk_score: float = Query(0.85),
    confidence: float = Query(0.90),
    src_ip: str = Query("198.51.100.5"),
    device_id: int = Query(10001)
):
    """
    Simulate an ML alert for testing.
    Creates a synthetic alert and processes it through the full pipeline.
    """
    import uuid
    from datetime import datetime
    
    alert = MLAlert(
        event_id=f"demo-{uuid.uuid4().hex[:8]}",
        timestamp=datetime.utcnow().isoformat() + "Z",
        attack_type=attack_type,
        risk_score=risk_score,
        confidence=confidence,
        src_ips=[src_ip],
        device=DeviceInfo(
            id=device_id,
            ip="10.0.0." + str(device_id % 255),
            vendor="DemoVendor",
            model="TestCam-1000"
        ),
        evidence={"simulated": True, "test_mode": True}
    )
    
    response = get_agent().process_alert(alert)
    
    return {
        "status": "simulated",
        "input": {
            "attack_type": attack_type,
            "risk_score": risk_score,
            "confidence": confidence,
            "src_ip": src_ip,
        },
        "result": response.dict()
    }


# ============================================================================
# Run: uvicorn ai_agent.main:app --host 0.0.0.0 --port 8002 --reload
# Or: python main.py (when run from ai_agent directory)
# ============================================================================
if __name__ == "__main__":
    import uvicorn
    print("Starting DICS AI Agent...")
    print("   - POST /ml/alert: Process ML threat alerts")
    print("   - GET  /api/reports: List threat reports")
    print("   - GET  /status: Agent status")
    print("   - GET  /health: Health check")
    uvicorn.run("ai_agent.main:app", host="0.0.0.0", port=8002, reload=True)
