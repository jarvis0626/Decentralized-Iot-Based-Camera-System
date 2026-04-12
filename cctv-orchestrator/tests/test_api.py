# tests/test_api.py
"""
API endpoint tests for the AI Agent
"""
import pytest
from fastapi.testclient import TestClient
from unittest.mock import patch, MagicMock
import os

# Set test database before imports
os.environ["AGENT_DB_URL"] = "sqlite:///test_api.db"

from ai_agent.main import app


@pytest.fixture
def client():
    """Test client"""
    return TestClient(app)


class TestHealthEndpoints:
    """Test health and status endpoints"""
    
    def test_health_check(self, client):
        """Health endpoint should return ok"""
        response = client.get("/health")
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "ok"
        assert "timestamp" in data
    
    def test_status(self, client):
        """Status endpoint should return agent info"""
        response = client.get("/status")
        assert response.status_code == 200
        data = response.json()
        assert "agent_version" in data
        assert "status" in data
        assert data["status"] == "running"


class TestAlertEndpoints:
    """Test ML alert endpoints"""
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_receive_alert(self, mock_send, client):
        """Should process ML alert"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        alert = {
            "event_id": "api-test-001",
            "timestamp": "2025-11-30T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.9,
            "confidence": 0.95,
            "src_ips": ["198.51.100.5"],
            "device": {"id": 10001, "ip": "10.0.0.1"}
        }
        
        response = client.post("/ml/alert", json=alert)
        assert response.status_code == 200
        data = response.json()
        
        assert data["status"] == "processed"
        assert data["event_id"] == "api-test-001"
        assert "decision" in data
        assert "report_id" in data
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_legacy_alert_endpoint(self, mock_send, client):
        """Legacy /api/alerts endpoint should work"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        alert = {
            "event_id": "api-test-002",
            "timestamp": "2025-11-30T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.85,
            "confidence": 0.9,
            "src_ips": ["198.51.100.6"],
            "device": {"id": 10002}
        }
        
        response = client.post("/api/alerts", json=alert)
        assert response.status_code == 200
    
    def test_invalid_alert_rejected(self, client):
        """Invalid alert should be rejected"""
        # Missing required fields
        response = client.post("/ml/alert", json={"event_id": "bad"})
        assert response.status_code == 422  # Validation error


class TestReportEndpoints:
    """Test report endpoints"""
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_list_reports(self, mock_send, client):
        """Should list reports"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        # Create a report first
        alert = {
            "event_id": "report-test-001",
            "timestamp": "2025-11-30T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.9,
            "confidence": 0.95,
            "src_ips": ["198.51.100.7"],
            "device": {"id": 10003}
        }
        client.post("/ml/alert", json=alert)
        
        # List reports
        response = client.get("/api/reports")
        assert response.status_code == 200
        data = response.json()
        assert "reports" in data
        assert "count" in data
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_get_report_by_id(self, mock_send, client):
        """Should get report by ID"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        alert = {
            "event_id": "report-test-002",
            "timestamp": "2025-11-30T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.9,
            "confidence": 0.95,
            "src_ips": ["198.51.100.8"],
            "device": {"id": 10004}
        }
        result = client.post("/ml/alert", json=alert).json()
        report_id = result["report_id"]
        
        # Get report
        response = client.get(f"/api/reports/{report_id}")
        assert response.status_code == 200
        data = response.json()
        assert data["report_id"] == report_id
    
    def test_report_not_found(self, client):
        """Should return 404 for missing report"""
        response = client.get("/api/reports/nonexistent-id")
        assert response.status_code == 404


class TestBlockchainEndpoints:
    """Test blockchain endpoints"""
    
    def test_blockchain_status(self, client):
        """Should return blockchain status"""
        response = client.get("/api/blockchain/status")
        assert response.status_code == 200
        data = response.json()
        assert "enabled" in data
        assert "total_blocks" in data
    
    def test_blockchain_transactions(self, client):
        """Should list blockchain transactions"""
        response = client.get("/api/blockchain/transactions")
        assert response.status_code == 200
        data = response.json()
        assert "transactions" in data
        assert "count" in data


class TestAdminEndpoints:
    """Test admin endpoints"""
    
    def test_get_metrics(self, client):
        """Should return metrics"""
        response = client.get("/api/admin/metrics")
        assert response.status_code == 200
        data = response.json()
        assert "total_reports" in data
    
    def test_get_config(self, client):
        """Should return sanitized config"""
        response = client.get("/api/admin/config")
        assert response.status_code == 200
        data = response.json()
        assert "agent_name" in data
        assert "thresholds" in data
    
    def test_decision_engine_status(self, client):
        """Should return decision engine status"""
        response = client.get("/api/admin/decision-engine")
        assert response.status_code == 200
        data = response.json()
        assert "tracked_devices" in data


class TestEscalationEndpoints:
    """Test escalation endpoints"""
    
    def test_list_escalations(self, client):
        """Should list pending escalations"""
        response = client.get("/api/escalations")
        assert response.status_code == 200
        data = response.json()
        assert "escalations" in data
        assert "count" in data


class TestTestEndpoints:
    """Test the test/simulate endpoints"""
    
    @patch('ai_agent.orchestrator_connector.OrchestratorConnector.send_alert')
    def test_simulate_alert(self, mock_send, client):
        """Should simulate an alert"""
        mock_send.return_value = (True, {"status": "executed"}, None)
        
        response = client.post(
            "/api/test/simulate-alert",
            params={
                "attack_type": "brute_force",
                "risk_score": 0.9,
                "confidence": 0.95,
                "src_ip": "198.51.100.100",
                "device_id": 99999
            }
        )
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "simulated"
        assert "alert" in data
        assert "response" in data


# Cleanup
@pytest.fixture(autouse=True)
def cleanup():
    """Clean up test database"""
    yield
    if os.path.exists("test_api.db"):
        try:
            os.remove("test_api.db")
        except:
            pass


if __name__ == "__main__":
    pytest.main([__file__, "-v"])





