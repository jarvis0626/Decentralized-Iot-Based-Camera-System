# ai_agent/report_generator.py
"""
Threat Report Generator
Creates comprehensive threat reports from processed alerts
"""
import logging
from typing import List, Dict, Optional
from datetime import datetime

from .models import (
    MLAlert, AIDecision, OrchestratorOutcome, 
    ThreatReport, MitigationAction, TriageAction, SeverityLevel
)

logger = logging.getLogger("ai_agent.report")


class ReportGenerator:
    """
    Generates comprehensive threat reports including:
    - Device information
    - Threat summary
    - Attack indicators
    - AI decision reasoning
    - Actions executed
    - Recommendations
    """
    
    def __init__(self):
        self._report_count = 0
    
    def generate(
        self,
        alert: MLAlert,
        decision: AIDecision,
        outcome: OrchestratorOutcome,
        processing_time_ms: Optional[float] = None
    ) -> ThreatReport:
        """Generate a complete threat report"""
        self._report_count += 1
        
        # Build indicators from evidence
        indicators = self._build_indicators(alert)
        
        # Generate recommendations
        recommendations = self._generate_recommendations(alert, decision, outcome)
        
        # Determine if follow-up required
        follow_up = self._needs_follow_up(decision, outcome)
        
        report = ThreatReport(
            # Event info
            event_id=alert.event_id,
            event_timestamp=alert.timestamp,
            
            # Device info
            device=alert.device,
            
            # Threat summary
            attack_type=alert.attack_type,
            severity=decision.severity,
            ml_risk_score=alert.risk_score,
            ml_confidence=alert.confidence,
            adjusted_risk_score=decision.adjusted_risk_score,
            
            # Attack indicators
            source_ips=alert.src_ips,
            indicators=indicators,
            
            # AI Decision
            triage_action=decision.action,
            decision_reasoning=decision.reasoning,
            risk_factors=decision.risk_factors,
            
            # Orchestrator actions
            orchestrator_status=outcome.status,
            actions_executed=outcome.actions,
            playbook_used=outcome.playbook_id,
            
            # Recommendations
            recommended_actions=recommendations,
            follow_up_required=follow_up,
            
            # Metadata
            processing_time_ms=processing_time_ms,
        )
        
        logger.info(
            "Generated report %s: event=%s severity=%s action=%s",
            report.report_id, alert.event_id, decision.severity.value, decision.action.value
        )
        
        return report
    
    def _build_indicators(self, alert: MLAlert) -> Dict:
        """Extract attack indicators from evidence"""
        indicators = {
            "source_ip_count": len(alert.src_ips),
            "attack_category": self._categorize_attack(alert.attack_type),
        }
        
        # Add evidence details
        evidence = alert.evidence
        if evidence:
            if "failed_attempts" in evidence:
                indicators["failed_login_attempts"] = evidence["failed_attempts"]
            if "port_scan_count" in evidence:
                indicators["ports_scanned"] = evidence["port_scan_count"]
            if "payload_size" in evidence:
                indicators["payload_size_bytes"] = evidence["payload_size"]
            if "request_rate" in evidence:
                indicators["requests_per_second"] = evidence["request_rate"]
            if "patterns" in evidence:
                indicators["detected_patterns"] = evidence["patterns"]
        
        # Add device context
        if alert.device.vendor:
            indicators["device_vendor"] = alert.device.vendor
        if alert.device.location:
            indicators["device_location"] = alert.device.location
        
        return indicators
    
    def _categorize_attack(self, attack_type: str) -> str:
        """Categorize attack type"""
        categories = {
            "brute_force": "Authentication Attack",
            "credential_stuffing": "Authentication Attack",
            "ddos": "Denial of Service",
            "unauthorized_access": "Intrusion Attempt",
            "data_exfiltration": "Data Breach",
            "malware": "Malicious Software",
            "port_scan": "Reconnaissance",
            "reconnaissance": "Reconnaissance",
        }
        return categories.get(attack_type, "Unknown")
    
    def _generate_recommendations(
        self, 
        alert: MLAlert, 
        decision: AIDecision, 
        outcome: OrchestratorOutcome
    ) -> List[str]:
        """Generate post-incident recommendations"""
        recommendations = []
        
        # Based on attack type
        if alert.attack_type == "brute_force":
            recommendations.extend([
                "Review and strengthen authentication policies",
                "Implement account lockout mechanisms",
                "Enable multi-factor authentication for device access",
                "Audit failed login attempts across all devices",
            ])
        elif alert.attack_type == "ddos":
            recommendations.extend([
                "Review network traffic patterns for anomalies",
                "Consider implementing rate limiting at network edge",
                "Update DDoS mitigation rules",
                "Assess bandwidth capacity and failover options",
            ])
        elif alert.attack_type == "unauthorized_access":
            recommendations.extend([
                "Audit device access logs",
                "Review and update access control lists",
                "Check for compromised credentials",
                "Verify device firmware is up to date",
            ])
        elif alert.attack_type == "data_exfiltration":
            recommendations.extend([
                "Immediate forensic investigation required",
                "Identify scope of potential data breach",
                "Review outbound network connections",
                "Consider incident response team engagement",
            ])
        elif alert.attack_type == "malware":
            recommendations.extend([
                "Isolate affected device from network",
                "Perform full malware scan",
                "Check for lateral movement indicators",
                "Update device firmware and security patches",
            ])
        elif alert.attack_type in ["port_scan", "reconnaissance"]:
            recommendations.extend([
                "Monitor source IP for further activity",
                "Review firewall rules and port exposure",
                "Consider honeypot deployment for intelligence",
            ])
        
        # Based on severity
        if decision.severity in [SeverityLevel.CRITICAL, SeverityLevel.HIGH]:
            recommendations.insert(0, "PRIORITY: Escalate to security team immediately")
        
        # Based on outcome
        if outcome.status == "approval_requested":
            recommendations.insert(0, "ACTION REQUIRED: Review and approve pending mitigation")
        elif outcome.status == "failed":
            recommendations.insert(0, "WARNING: Mitigation failed - manual intervention needed")
        elif outcome.status == "no_playbook":
            recommendations.append("Consider creating playbook for this attack type")
        
        # Based on device
        if alert.device.vendor:
            recommendations.append(f"Check {alert.device.vendor} security advisories")
        
        return recommendations
    
    def _needs_follow_up(self, decision: AIDecision, outcome: OrchestratorOutcome) -> bool:
        """Determine if follow-up is required"""
        if decision.severity in [SeverityLevel.CRITICAL, SeverityLevel.HIGH]:
            return True
        if decision.action == TriageAction.ESCALATE:
            return True
        if outcome.status in ["failed", "approval_requested"]:
            return True
        return False
    
    def get_stats(self) -> Dict:
        """Get generator statistics"""
        return {"reports_generated": self._report_count}


# Singleton
_generator: ReportGenerator = None

def get_report_generator() -> ReportGenerator:
    global _generator
    if _generator is None:
        _generator = ReportGenerator()
    return _generator
