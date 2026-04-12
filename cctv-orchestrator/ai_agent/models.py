# ai_agent/models.py
"""
Pydantic models for the AI Agent
"""
from pydantic import BaseModel, Field
from typing import List, Dict, Any, Optional
from enum import Enum
from datetime import datetime
import uuid


# ============================================================================
# Input Models (from ML Model)
# ============================================================================

class DeviceInfo(BaseModel):
    """CCTV/IoT device information"""
    id: int
    ip: Optional[str] = None
    mac: Optional[str] = None
    vendor: Optional[str] = None
    model: Optional[str] = None
    location: Optional[str] = None
    firmware: Optional[str] = None


class MLAlert(BaseModel):
    """Alert received from the ML threat detection model"""
    event_id: str
    timestamp: str
    attack_type: str
    risk_score: float = Field(ge=0.0, le=1.0)
    confidence: float = Field(ge=0.0, le=1.0)
    src_ips: List[str] = []
    device: DeviceInfo
    evidence: Dict[str, Any] = {}
    metadata: Dict[str, Any] = {}


# ============================================================================
# Decision Models
# ============================================================================

class TriageAction(str, Enum):
    """Triage decisions made by the AI Agent"""
    AUTO_MITIGATE = "auto_mitigate"   # High-risk: immediate action
    MONITOR = "monitor"                # Medium-risk: log and observe
    ESCALATE = "escalate"              # Critical: needs human review
    IGNORE = "ignore"                  # Low-risk: no action needed


class SeverityLevel(str, Enum):
    """Threat severity classification"""
    CRITICAL = "critical"
    HIGH = "high"
    MEDIUM = "medium"
    LOW = "low"
    INFO = "info"


class AIDecision(BaseModel):
    """Decision made by the AI decision engine"""
    decision_id: str = Field(default_factory=lambda: str(uuid.uuid4()))
    action: TriageAction
    severity: SeverityLevel
    original_risk_score: float
    adjusted_risk_score: float
    confidence: float
    reasoning: List[str] = []
    risk_factors: Dict[str, Any] = {}
    timestamp: str = Field(default_factory=lambda: datetime.utcnow().isoformat() + "Z")


# ============================================================================
# Action & Outcome Models
# ============================================================================

class MitigationAction(BaseModel):
    """Action taken by the orchestrator"""
    action_type: str  # block_ip, notify, isolate_device, etc.
    target: str       # IP, device ID, etc.
    success: bool
    details: Dict[str, Any] = {}
    error: Optional[str] = None
    executed_at: str = Field(default_factory=lambda: datetime.utcnow().isoformat() + "Z")


class OrchestratorOutcome(BaseModel):
    """Response from the orchestrator"""
    status: str  # executed, approval_requested, no_playbook, failed
    playbook_id: Optional[str] = None
    proposal_id: Optional[str] = None
    actions: List[MitigationAction] = []
    raw_response: Dict[str, Any] = {}


# ============================================================================
# Threat Report Model (Main Output)
# ============================================================================

class ThreatReport(BaseModel):
    """
    Complete Threat Report - Main output of the AI Agent
    Contains all information about a processed threat
    """
    # Report Identification
    report_id: str = Field(default_factory=lambda: str(uuid.uuid4()))
    generated_at: str = Field(default_factory=lambda: datetime.utcnow().isoformat() + "Z")
    
    # Event Information
    event_id: str
    event_timestamp: str
    
    # Device Information
    device: DeviceInfo
    
    # Threat Summary
    attack_type: str
    severity: SeverityLevel
    ml_risk_score: float
    ml_confidence: float
    adjusted_risk_score: float
    
    # Attack Indicators
    source_ips: List[str]
    indicators: Dict[str, Any] = {}  # evidence, patterns, etc.
    
    # AI Decision
    triage_action: TriageAction
    decision_reasoning: List[str]
    risk_factors: Dict[str, Any] = {}
    
    # Orchestrator Actions
    orchestrator_status: str
    actions_executed: List[MitigationAction] = []
    playbook_used: Optional[str] = None
    
    # Recommendations
    recommended_actions: List[str] = []
    follow_up_required: bool = False
    
    # Metadata
    processing_time_ms: Optional[float] = None
    agent_version: str = "2.0.0"


# ============================================================================
# API Response Models
# ============================================================================

class AlertResponse(BaseModel):
    """Response after processing an ML alert"""
    status: str  # processed, error
    event_id: str
    triage_action: TriageAction
    severity: SeverityLevel
    report_id: str
    message: str
    report: Optional[ThreatReport] = None


class ReportListResponse(BaseModel):
    """Response for listing reports"""
    count: int
    reports: List[ThreatReport]
