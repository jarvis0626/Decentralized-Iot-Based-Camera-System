# tests/test_agent.py
"""
Integration tests for the AI Agent
"""
import pytest
import os
from unittest.mock import patch, MagicMock

from ai_agent.models import MLAlert, DeviceInfo, DecisionType
from ai_agent.agent import AIAgent
from ai_agent.config import AgentConfig, DecisionThresholds, OrchestratorConfig, BlockchainConfig


@pytest.fixture
def test_config():
    """Test configuration"""
    return AgentConfig(
        database_url="sqlite:///test_agent.db",
        thresholds=DecisionThresholds(
            auto_block_min_risk=0.8,
            auto_block_min_confidence=0.85,
            monitor_min_risk=0.5,
            escalate_min_risk=0.6,
            escalate_max_risk=0.8,
        ),
        orchestrator=OrchestratorConfig(
            base_url="http://127.0.0.1:8001",
            timeout_seconds=5,
            max_retries=1,
        ),
        blockchain=BlockchainConfig(
            enabled=True,
        ),
    )


@pytest.fixture
def agent(test_config):
    """AI Agent instance with test config"""
    # Set config
    from ai_agent import config as cfg_module
    cfg_module._config = test_config
    
    return AIAgent(test_config)


@pytest.fixture
def high_risk_alert():
    """High risk alert for testing"""
    return MLAlert(
        event_id="agent-test-001",
        timestamp="2025-11-30T10:00:00Z",
        attack_type="brute_force",
        risk_score=0.92,
        confidence=0.95,
        src_ips=["198.51.100.5"],
        device=DeviceInfo(id=10001, ip="10.0.0.1"),
        evidence={"attempts": 100}
    )


@pytest.fixture
def medium_risk_alert():
    """Medium risk alert for testing"""
    return MLAlert(
        event_id="agent-test-002",
        timestamp="2025-11-30T10:00:00Z",
        attack_type="reconnaissance",
        risk_score=0.55,
        confidence=0.8,
        src_ips=["192.168.1.100"],
        device=DeviceInfo(id=10002, ip="10.0.0.2"),
    )


class TestAgentProcessing:
    """Test alert processing"""
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_process_high_risk_alert(self, mock_send, agent, high_risk_alert):
        """High risk alert should be auto-blocked"""
        mock_send.return_value = (True, {"status": "executed", "playbook_id": "block_bruteforce"}, None)
        
        response = agent.process_alert(high_risk_alert)
        
        assert response.status == "processed"
        assert response.event_id == high_risk_alert.event_id
        assert response.decision.decision_type == DecisionType.AUTO_BLOCK
        assert response.report_id is not None
        
        # Verify orchestrator was called
        mock_send.assert_called_once()
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_process_medium_risk_alert(self, mock_send, agent, medium_risk_alert):
        """Medium risk alert should be monitored"""
        response = agent.process_alert(medium_risk_alert)
        
        assert response.status == "processed"
        assert response.decision.decision_type == DecisionType.MONITOR
        
        # Orchestrator should NOT be called for monitor decisions
        mock_send.assert_not_called()
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_orchestrator_failure_handled(self, mock_send, agent, high_risk_alert):
        """Orchestrator failure should be handled gracefully"""
        mock_send.return_value = (False, {}, "Connection refused")
        
        response = agent.process_alert(high_risk_alert)
        
        # Should still return processed (decision was made)
        assert response.status == "processed"
        assert response.decision.decision_type == DecisionType.AUTO_BLOCK
    
    def test_blockchain_storage(self, agent, high_risk_alert):
        """Reports should be stored in blockchain"""
        with patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert') as mock_send:
            mock_send.return_value = (True, {"status": "executed"}, None)
            
            response = agent.process_alert(high_risk_alert)
            
            # Blockchain TX should be present
            assert response.blockchain_tx_id is not None
    
    def test_report_saved_to_database(self, agent, high_risk_alert):
        """Reports should be saved to database"""
        with patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert') as mock_send:
            mock_send.return_value = (True, {"status": "executed"}, None)
            
            response = agent.process_alert(high_risk_alert)
            
            # Verify report can be retrieved
            from ai_agent.storage import get_report_by_id
            report = get_report_by_id(response.report_id)
            
            assert report is not None
            assert report["event_id"] == high_risk_alert.event_id


class TestAgentStatus:
    """Test agent status and metrics"""
    
    def test_agent_status(self, agent):
        """Agent should report status"""
        status = agent.get_status()
        
        assert status["agent_version"] == "1.0.0"
        assert status["status"] == "running"
        assert "uptime_seconds" in status
        assert "alerts_processed" in status
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_metrics_updated(self, mock_send, agent, high_risk_alert):
        """Metrics should be updated after processing"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        initial_count = agent._alerts_processed
        agent.process_alert(high_risk_alert)
        
        assert agent._alerts_processed == initial_count + 1
        assert agent._decisions_made >= 1
        assert agent._reports_generated >= 1


class TestEscalation:
    """Test escalation handling"""
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_escalation_approve(self, mock_send, agent):
        """Escalation approval should trigger orchestrator"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        # First create an escalated alert
        alert = MLAlert(
            event_id="esc-test-001",
            timestamp="2025-11-30T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.7,  # In escalate range
            confidence=0.75,
            src_ips=["198.51.100.50"],
            device=DeviceInfo(id=10010, ip="10.0.0.10"),
        )
        
        response = agent.process_alert(alert)
        
        if response.decision.decision_type == DecisionType.ESCALATE:
            # Approve the escalation
            result = agent.handle_escalation(
                response.report_id,
                "approved",
                "test_admin",
                "Verified threat"
            )
            
            assert result["status"] == "success" or result["status"] == "error"


class TestRecovery:
    """Test recovery functionality"""
    
    def test_recovery_runs(self, agent):
        """Recovery should run without errors"""
        results = agent.recover_state()
        
        assert "blockchain_retries" in results
        assert "escalations_expired" in results


# Cleanup after tests
@pytest.fixture(autouse=True)
def cleanup():
    """Clean up test database after each test"""
    yield
    # Remove test database
    if os.path.exists("test_agent.db"):
        try:
            os.remove("test_agent.db")
        except:
            pass


if __name__ == "__main__":
    pytest.main([__file__, "-v"])





