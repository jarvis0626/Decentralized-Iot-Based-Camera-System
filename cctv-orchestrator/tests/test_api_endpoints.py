# tests/test_api_endpoints.py
"""
API Endpoint Tests for the DICS AI Agent

=== HOW TO RUN ===

In PowerShell:
    cd D:\Projects\cctv-orchestrator
    .\.venv\Scripts\activate
    pytest tests/test_api_endpoints.py -v
"""
import pytest
import os
import time
from unittest.mock import patch, MagicMock

# Set test database BEFORE imports
os.environ["AI_AGENT_DB"] = "test_api_endpoints.db"


@pytest.fixture(scope="module", autouse=True)
def setup_module():
    """Setup before all tests in module"""
    # Clean up any existing test DB
    if os.path.exists("test_api_endpoints.db"):
        try:
            os.remove("test_api_endpoints.db")
        except:
            pass
    yield
    # Cleanup after all tests
    time.sleep(0.2)
    if os.path.exists("test_api_endpoints.db"):
        try:
            os.remove("test_api_endpoints.db")
        except:
            pass


@pytest.fixture
def client():
    """Test client - create fresh for each test"""
    from fastapi.testclient import TestClient
    from ai_agent.main import app
    return TestClient(app)


class TestHealthEndpoints:
    """Test health and status endpoints"""
    
    def test_health(self, client):
        """Test health endpoint"""
        response = client.get("/health")
        assert response.status_code == 200
        assert response.json()["status"] == "ok"
    
    def test_status(self, client):
        """Test status endpoint"""
        response = client.get("/status")
        assert response.status_code == 200
        data = response.json()
        assert "agent_name" in data
        assert data["status"] == "running"


class TestAlertEndpoints:
    """Test ML alert processing endpoints"""
    
    @patch('ai_agent.orchestrator_client.OrchestratorClient.send_alert')
    def test_process_alert(self, mock_send, client):
        """Test processing an ML alert"""
        from ai_agent.models import OrchestratorOutcome
        
        mock_send.return_value = (True, OrchestratorOutcome(status="executed"))
        
        alert = {
            "event_id": "api-test-001",
            "timestamp": "2025-12-01T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.85,
            "confidence": 0.90,
            "src_ips": ["198.51.100.5"],
            "device": {"id": 1001, "ip": "10.0.0.1"}
        }
        
        response = client.post("/ml/alert", json=alert)
        
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "processed"
        assert data["event_id"] == "api-test-001"
        assert "report" in data
    
    def test_invalid_alert_rejected(self, client):
        """Test that invalid alerts are rejected"""
        response = client.post("/ml/alert", json={"event_id": "bad"})
        assert response.status_code == 422


class TestReportEndpoints:
    """Test report retrieval endpoints"""
    
    @patch('ai_agent.orchestrator_client.OrchestratorClient.send_alert')
    def test_list_reports(self, mock_send, client):
        """Test listing reports"""
        from ai_agent.models import OrchestratorOutcome
        mock_send.return_value = (True, OrchestratorOutcome(status="executed"))
        
        # Create a report
        alert = {
            "event_id": "list-test-001",
            "timestamp": "2025-12-01T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.85,
            "confidence": 0.90,
            "src_ips": ["1.2.3.4"],
            "device": {"id": 2001}
        }
        client.post("/ml/alert", json=alert)
        
        # List reports
        response = client.get("/api/reports")
        assert response.status_code == 200
        data = response.json()
        assert "count" in data
        assert "reports" in data
    
    @patch('ai_agent.orchestrator_client.OrchestratorClient.send_alert')
    def test_get_report_by_id(self, mock_send, client):
        """Test getting a specific report"""
        from ai_agent.models import OrchestratorOutcome
        mock_send.return_value = (True, OrchestratorOutcome(status="executed"))
        
        # Create a report
        alert = {
            "event_id": "get-test-001",
            "timestamp": "2025-12-01T10:00:00Z",
            "attack_type": "brute_force",
            "risk_score": 0.85,
            "confidence": 0.90,
            "src_ips": ["1.2.3.4"],
            "device": {"id": 3001}
        }
        result = client.post("/ml/alert", json=alert).json()
        report_id = result["report_id"]
        
        # Get the report
        response = client.get(f"/api/reports/{report_id}")
        assert response.status_code == 200
        assert response.json()["report_id"] == report_id
    
    def test_report_not_found(self, client):
        """Test 404 for missing report"""
        response = client.get("/api/reports/nonexistent-id")
        assert response.status_code == 404


class TestDemoEndpoint:
    """Test the demo simulation endpoint"""
    
    @patch('ai_agent.orchestrator_client.OrchestratorClient.send_alert')
    def test_simulate_alert(self, mock_send, client):
        """Test alert simulation"""
        from ai_agent.models import OrchestratorOutcome
        mock_send.return_value = (True, OrchestratorOutcome(status="executed"))
        
        response = client.post(
            "/api/demo/simulate",
            params={
                "attack_type": "brute_force",
                "risk_score": 0.85,
                "confidence": 0.90,
                "src_ip": "1.2.3.4",
                "device_id": 9999
            }
        )
        
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "simulated"


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
