# ai_agent/agent.py
"""
DICS AI Agent - Main Coordinator
Orchestrates threat processing pipeline: Ingest -> Triage -> Mitigate -> Report
"""
import logging
import time
from datetime import datetime
from typing import Optional

from .models import MLAlert, ThreatReport, AlertResponse, TriageAction
from .config import get_config
from .decision_engine import get_decision_engine
from .orchestrator_client import get_orchestrator_client
from .report_generator import get_report_generator
from .storage import save_report, get_report, list_reports, get_stats
from .email_service import get_email_service

logger = logging.getLogger("ai_agent")


class AIAgent:
    """
    Main AI Agent that processes ML alerts through the full pipeline:
    
    1. Receive ML alert
    2. AI decision engine performs triage
    3. For AUTO_MITIGATE: Call orchestrator to execute actions
    4. Generate comprehensive threat report
    5. Return report
    """
    
    def __init__(self):
        self.config = get_config()
        self.decision_engine = get_decision_engine()
        self.orchestrator = get_orchestrator_client()
        self.report_generator = get_report_generator()
        self.email_service = get_email_service()
        
        self._start_time = datetime.utcnow()
        self._alerts_processed = 0
        self._last_alert_time: Optional[datetime] = None
        
        logger.info("AI Agent initialized: %s v%s", 
                   self.config.agent_name, self.config.agent_version)
    
    def process_alert(self, alert: MLAlert) -> AlertResponse:
        """
        Process an ML alert through the full pipeline.
        Returns AlertResponse with the generated ThreatReport.
        """
        start_time = time.time()
        self._alerts_processed += 1
        self._last_alert_time = datetime.utcnow()
        
        logger.info(
            "Processing alert: event=%s attack=%s risk=%.2f confidence=%.2f ips=%s",
            alert.event_id, alert.attack_type, alert.risk_score, 
            alert.confidence, alert.src_ips
        )
        
        try:
            # Step 1: AI Decision Engine - Triage
            decision = self.decision_engine.analyze(alert)
            
            logger.info(
                "Decision: action=%s severity=%s adjusted_risk=%.2f",
                decision.action.value, decision.severity.value, decision.adjusted_risk_score
            )
            
            # Step 2: Execute based on decision
            from .models import OrchestratorOutcome, MitigationAction
            
            if decision.action == TriageAction.AUTO_MITIGATE:
                # Send to orchestrator for mitigation
                success, outcome = self.orchestrator.send_alert(alert, decision)
                
                if success and outcome.status == "executed":
                    self.decision_engine.record_block()  # Track for rate limiting
                    
            elif decision.action == TriageAction.ESCALATE:
                # Create escalation - orchestrator handles approval flow
                success, outcome = self.orchestrator.send_alert(alert, decision)
                
            elif decision.action == TriageAction.MONITOR:
                # Log but don't send to orchestrator
                outcome = OrchestratorOutcome(
                    status="monitored",
                    actions=[MitigationAction(
                        action_type="log",
                        target="monitoring_system",
                        success=True,
                        details={"level": "detailed"}
                    )]
                )
                
            else:  # IGNORE
                outcome = OrchestratorOutcome(
                    status="ignored",
                    actions=[]
                )
            
            # Step 3: Generate threat report
            processing_time = (time.time() - start_time) * 1000
            report = self.report_generator.generate(
                alert, decision, outcome, processing_time
            )
            
            # Step 4: Save report
            save_report(report)
            
            logger.info(
                "Alert processed in %.1fms: report=%s action=%s",
                processing_time, report.report_id, decision.action.value
            )
            
            return AlertResponse(
                status="processed",
                event_id=alert.event_id,
                triage_action=decision.action,
                severity=decision.severity,
                report_id=report.report_id,
                message=f"Threat processed: {decision.action.value}",
                report=report
            )
            
        except Exception as e:
            logger.exception("Error processing alert %s", alert.event_id)
            
            from .models import SeverityLevel
            return AlertResponse(
                status="error",
                event_id=alert.event_id,
                triage_action=TriageAction.ESCALATE,
                severity=SeverityLevel.HIGH,
                report_id="",
                message=f"Processing error: {str(e)}",
                report=None
            )
    
    def get_status(self) -> dict:
        """Get agent status"""
        uptime = (datetime.utcnow() - self._start_time).total_seconds()
        
        return {
            "agent_name": self.config.agent_name,
            "agent_version": self.config.agent_version,
            "status": "running",
            "uptime_seconds": round(uptime, 1),
            "alerts_processed": self._alerts_processed,
            "last_alert_at": self._last_alert_time.isoformat() if self._last_alert_time else None,
            "orchestrator_healthy": self.orchestrator.is_healthy(),
            "decision_engine": self.decision_engine.get_stats(),
            "reports": get_stats(),
        }


# Singleton
_agent: AIAgent = None

def get_agent() -> AIAgent:
    global _agent
    if _agent is None:
        _agent = AIAgent()
    return _agent
