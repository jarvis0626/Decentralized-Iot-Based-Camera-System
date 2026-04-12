# tests/test_ai_agent.py
"""
Unit and Integration Tests for the DICS AI Agent

=== HOW TO RUN ===

In PowerShell:
    cd D:\Projects\cctv-orchestrator
    .\.venv\Scripts\activate
    pytest tests/test_ai_agent.py -v

In Git Bash:
    cd /d/Projects/cctv-orchestrator
    source .venv/Scripts/activate
    pytest tests/test_ai_agent.py -v
"""
import pytest
import os
import time

# Set test database BEFORE importing modules
os.environ["AI_AGENT_DB"] = "test_ai_agent.db"

from ai_agent.models import MLAlert, DeviceInfo, TriageAction, SeverityLevel
from ai_agent.decision_engine import DecisionEngine
from ai_agent.config import AgentConfig, DecisionThresholds, set_config
from ai_agent.report_generator import ReportGenerator


@pytest.fixture(autouse=True)
def setup_and_cleanup():
    """Setup test config and cleanup after"""
    # Delete old test DB if exists
    if os.path.exists("test_ai_agent.db"):
        try:
            os.remove("test_ai_agent.db")
        except:
            pass
    
    # Setup config
    config = AgentConfig(
        thresholds=DecisionThresholds(
            auto_mitigate_min_risk=0.75,
            auto_mitigate_min_confidence=0.80,
            escalate_min_risk=0.92,
            monitor_min_risk=0.35,
            ignore_max_risk=0.30
        ),
        whitelist_ips=["10.10.10.10", "127.0.0.1"],
        attack_weights={
            "brute_force": 1.0,
            "ddos": 1.2,
            "reconnaissance": 1.0,  # Changed to 1.0 for testing
            "port_scan": 1.0,       # Changed to 1.0 for testing
            "data_exfiltration": 1.0,
            "default": 1.0
        }
    )
    set_config(config)
    
    # Initialize storage
    from ai_agent import storage
    storage.init_db()
    
    yield
    
    # Cleanup
    time.sleep(0.1)  # Allow file handles to close
    if os.path.exists("test_ai_agent.db"):
        try:
            os.remove("test_ai_agent.db")
        except:
            pass


# ============================================================================
# Decision Engine Tests
# ============================================================================

class TestDecisionEngine:
    """Tests for the AI decision engine"""
    
    def test_high_risk_auto_mitigate(self):
        """High risk (0.85) + high confidence (0.90) = AUTO_MITIGATE"""
        engine = DecisionEngine()
        engine.clear_state()
        
        alert = MLAlert(
            event_id="test-001",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.85,
            confidence=0.90,
            src_ips=["198.51.100.5"],
            device=DeviceInfo(id=1001, ip="10.0.0.1")
        )
        
        decision = engine.analyze(alert)
        
        assert decision.action == TriageAction.AUTO_MITIGATE, \
            f"Expected AUTO_MITIGATE, got {decision.action} for risk={alert.risk_score}"
        assert decision.severity in [SeverityLevel.HIGH, SeverityLevel.CRITICAL]
    
    def test_critical_risk_escalate(self):
        """Very high risk (0.95) = ESCALATE"""
        engine = DecisionEngine()
        engine.clear_state()
        
        alert = MLAlert(
            event_id="test-002",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="ddos",
            risk_score=0.95,
            confidence=0.90,
            src_ips=["198.51.100.10"],
            device=DeviceInfo(id=1002, ip="10.0.0.2")
        )
        
        decision = engine.analyze(alert)
        
        assert decision.action == TriageAction.ESCALATE, \
            f"Expected ESCALATE, got {decision.action} for risk={alert.risk_score}"
        assert decision.severity == SeverityLevel.CRITICAL
    
    def test_medium_risk_monitor(self):
        """Medium risk (0.50) = MONITOR"""
        engine = DecisionEngine()
        engine.clear_state()
        
        alert = MLAlert(
            event_id="test-003",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="reconnaissance",
            risk_score=0.50,
            confidence=0.70,
            src_ips=["192.168.1.100"],
            device=DeviceInfo(id=1003, ip="10.0.0.3")
        )
        
        decision = engine.analyze(alert)
        
        assert decision.action == TriageAction.MONITOR, \
            f"Expected MONITOR, got {decision.action} for risk={alert.risk_score}"
        assert decision.severity == SeverityLevel.MEDIUM
    
    def test_low_risk_ignore(self):
        """Low risk (0.15) = IGNORE"""
        engine = DecisionEngine()
        engine.clear_state()
        
        alert = MLAlert(
            event_id="test-004",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="reconnaissance",
            risk_score=0.15,
            confidence=0.50,
            src_ips=["192.168.1.50"],
            device=DeviceInfo(id=1004, ip="10.0.0.4")
        )
        
        decision = engine.analyze(alert)
        
        assert decision.action == TriageAction.IGNORE, \
            f"Expected IGNORE, got {decision.action} for risk={alert.risk_score}"
    
    def test_whitelist_protection(self):
        """Whitelisted IPs should be ignored regardless of risk"""
        engine = DecisionEngine()
        engine.clear_state()
        
        alert = MLAlert(
            event_id="test-005",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.95,
            confidence=0.99,
            src_ips=["10.10.10.10"],  # Whitelisted
            device=DeviceInfo(id=1005, ip="10.0.0.5")
        )
        
        decision = engine.analyze(alert)
        
        assert decision.action == TriageAction.IGNORE
        assert any("whitelist" in r.lower() for r in decision.reasoning)
    
    def test_attack_weight_applied(self):
        """Attack type weights should affect adjusted risk"""
        engine = DecisionEngine()
        engine.clear_state()
        
        # DDoS has 1.2x weight in test config
        alert = MLAlert(
            event_id="test-006",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="ddos",
            risk_score=0.70,
            confidence=0.85,
            src_ips=["198.51.100.20"],
            device=DeviceInfo(id=1006, ip="10.0.0.6")
        )
        
        decision = engine.analyze(alert)
        
        # Check that adjusted risk is higher due to weight
        assert decision.adjusted_risk_score >= decision.original_risk_score


# ============================================================================
# Report Generator Tests
# ============================================================================

class TestReportGenerator:
    """Tests for threat report generation"""
    
    def test_report_generation(self):
        """Test basic report generation"""
        from ai_agent.models import AIDecision, OrchestratorOutcome, MitigationAction
        
        generator = ReportGenerator()
        
        alert = MLAlert(
            event_id="report-test-001",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.85,
            confidence=0.90,
            src_ips=["198.51.100.5"],
            device=DeviceInfo(id=2001, ip="10.0.0.1", vendor="TestVendor"),
            evidence={"failed_attempts": 100}
        )
        
        decision = AIDecision(
            action=TriageAction.AUTO_MITIGATE,
            severity=SeverityLevel.HIGH,
            original_risk_score=0.85,
            adjusted_risk_score=0.85,
            confidence=0.90,
            reasoning=["Test reasoning"]
        )
        
        outcome = OrchestratorOutcome(
            status="executed",
            playbook_id="block_bruteforce",
            actions=[MitigationAction(
                action_type="block_ip",
                target="198.51.100.5",
                success=True
            )]
        )
        
        report = generator.generate(alert, decision, outcome, 50.0)
        
        assert report.event_id == "report-test-001"
        assert report.attack_type == "brute_force"
        assert report.severity == SeverityLevel.HIGH
        assert report.triage_action == TriageAction.AUTO_MITIGATE
        assert len(report.recommended_actions) > 0
    
    def test_report_recommendations(self):
        """Test that recommendations are generated"""
        from ai_agent.models import AIDecision, OrchestratorOutcome
        
        generator = ReportGenerator()
        
        alert = MLAlert(
            event_id="rec-test",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.80,
            confidence=0.85,
            src_ips=["1.1.1.1"],
            device=DeviceInfo(id=3001)
        )
        
        decision = AIDecision(
            action=TriageAction.AUTO_MITIGATE,
            severity=SeverityLevel.HIGH,
            original_risk_score=0.80,
            adjusted_risk_score=0.80,
            confidence=0.85,
            reasoning=[]
        )
        
        outcome = OrchestratorOutcome(status="executed")
        report = generator.generate(alert, decision, outcome)
        
        assert len(report.recommended_actions) > 0


# ============================================================================
# Storage Tests
# ============================================================================

class TestStorage:
    """Tests for report storage"""
    
    def test_save_and_retrieve(self):
        """Test saving and retrieving reports"""
        from ai_agent.models import AIDecision, OrchestratorOutcome
        from ai_agent.storage import save_report, get_report
        
        generator = ReportGenerator()
        
        alert = MLAlert(
            event_id="storage-test-001",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.80,
            confidence=0.85,
            src_ips=["1.2.3.4"],
            device=DeviceInfo(id=4001)
        )
        
        decision = AIDecision(
            action=TriageAction.AUTO_MITIGATE,
            severity=SeverityLevel.HIGH,
            original_risk_score=0.80,
            adjusted_risk_score=0.80,
            confidence=0.85,
            reasoning=["Test"]
        )
        
        outcome = OrchestratorOutcome(status="executed")
        report = generator.generate(alert, decision, outcome)
        
        # Save
        assert save_report(report) == True
        
        # Retrieve
        retrieved = get_report(report.report_id)
        assert retrieved is not None
        assert retrieved.event_id == "storage-test-001"
    
    def test_list_reports(self):
        """Test listing reports"""
        from ai_agent.models import AIDecision, OrchestratorOutcome
        from ai_agent.storage import save_report, list_reports
        
        generator = ReportGenerator()
        
        # Create a report
        alert = MLAlert(
            event_id="list-test-001",
            timestamp="2025-12-01T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.80,
            confidence=0.85,
            src_ips=["1.1.1.1"],
            device=DeviceInfo(id=5001)
        )
        
        decision = AIDecision(
            action=TriageAction.MONITOR,
            severity=SeverityLevel.HIGH,
            original_risk_score=0.80,
            adjusted_risk_score=0.80,
            confidence=0.85,
            reasoning=[]
        )
        
        outcome = OrchestratorOutcome(status="monitored")
        report = generator.generate(alert, decision, outcome)
        save_report(report)
        
        # List
        reports = list_reports(limit=10)
        assert len(reports) >= 1


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
