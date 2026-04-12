# ai_agent/orchestrator_client.py
"""
Orchestrator Client - Communicates with the DICS Orchestrator API
Sends alerts for mitigation and retrieves action outcomes
"""
import logging
import time
from typing import Dict, Any, Optional, Tuple
from datetime import datetime
import httpx

from .models import MLAlert, AIDecision, OrchestratorOutcome, MitigationAction
from .config import get_config

logger = logging.getLogger("ai_agent.orchestrator")


class OrchestratorClient:
    """
    HTTP client for the DICS Orchestrator API.
    Handles sending alerts and parsing responses.
    """
    
    def __init__(self):
        self.config = get_config()
        self._client: Optional[httpx.Client] = None
        self._healthy = False
        self._last_check = None
    
    def _get_client(self) -> httpx.Client:
        """Get or create HTTP client"""
        if self._client is None:
            self._client = httpx.Client(
                base_url=self.config.orchestrator_url,
                timeout=self.config.orchestrator_timeout
            )
        return self._client
    
    def close(self):
        """Close the HTTP client"""
        if self._client:
            self._client.close()
            self._client = None
    
    def check_health(self) -> bool:
        """Check orchestrator health"""
        try:
            client = self._get_client()
            response = client.get("/health")
            self._healthy = response.status_code == 200
            self._last_check = datetime.utcnow()
            return self._healthy
        except Exception as e:
            logger.warning("Orchestrator health check failed: %s", e)
            self._healthy = False
            return False
    
    def is_healthy(self) -> bool:
        """Return cached health status"""
        return self._healthy
    
    def send_alert(
        self, 
        alert: MLAlert, 
        decision: AIDecision
    ) -> Tuple[bool, OrchestratorOutcome]:
        """
        Send alert to orchestrator for mitigation.
        
        Returns (success, outcome)
        """
        # Build payload for orchestrator
        payload = {
            "event_id": alert.event_id,
            "timestamp": alert.timestamp,
            "attack_type": alert.attack_type,
            "risk_score": decision.adjusted_risk_score,  # Use AI-adjusted score
            "confidence": alert.confidence,
            "src_ips": alert.src_ips,
            "device": alert.device.dict(),
            "evidence": alert.evidence,
        }
        
        logger.info(
            "Sending alert to orchestrator: event=%s attack=%s adjusted_risk=%.2f",
            alert.event_id, alert.attack_type, decision.adjusted_risk_score
        )
        
        # Retry logic
        last_error = None
        for attempt in range(self.config.orchestrator_retries):
            try:
                client = self._get_client()
                response = client.post("/api/alerts", json=payload)
                
                if response.status_code == 200:
                    data = response.json()
                    outcome = self._parse_response(data, alert)
                    logger.info("Orchestrator response: status=%s", outcome.status)
                    return True, outcome
                else:
                    last_error = f"HTTP {response.status_code}: {response.text}"
                    logger.warning("Orchestrator error (attempt %d): %s", attempt + 1, last_error)
                    
            except httpx.ConnectError as e:
                last_error = f"Connection error: {e}"
                logger.warning("Connection failed (attempt %d): %s", attempt + 1, e)
                self._healthy = False
                
            except httpx.TimeoutException as e:
                last_error = f"Timeout: {e}"
                logger.warning("Request timeout (attempt %d)", attempt + 1)
                
            except Exception as e:
                last_error = str(e)
                logger.exception("Unexpected error (attempt %d)", attempt + 1)
            
            # Backoff before retry
            if attempt < self.config.orchestrator_retries - 1:
                time.sleep(2 ** attempt)
        
        # All retries failed
        logger.error("Failed to send alert after %d attempts: %s", 
                    self.config.orchestrator_retries, last_error)
        
        return False, OrchestratorOutcome(
            status="failed",
            raw_response={"error": last_error}
        )
    
    def _parse_response(self, data: Dict[str, Any], alert: MLAlert) -> OrchestratorOutcome:
        """Parse orchestrator response into outcome"""
        status = data.get("status", "unknown")
        playbook_id = data.get("playbook_id")
        proposal_id = data.get("proposal_id")
        
        actions = []
        
        # If executed, create action records
        if status == "executed":
            for ip in alert.src_ips:
                actions.append(MitigationAction(
                    action_type="block_ip",
                    target=ip,
                    success=True,
                    details={"playbook": playbook_id}
                ))
            
            actions.append(MitigationAction(
                action_type="notify",
                target="admin",
                success=True,
                details={"channels": ["slack", "email"]}
            ))
        
        return OrchestratorOutcome(
            status=status,
            playbook_id=playbook_id,
            proposal_id=proposal_id,
            actions=actions,
            raw_response=data
        )
    
    def get_actions(self, limit: int = 20) -> Tuple[bool, Dict]:
        """Get recent actions from orchestrator"""
        try:
            client = self._get_client()
            response = client.get(f"/api/admin/actions", params={"limit": limit})
            if response.status_code == 200:
                return True, response.json()
            return False, {"error": f"HTTP {response.status_code}"}
        except Exception as e:
            return False, {"error": str(e)}
    
    def get_status(self) -> Dict:
        """Get client status"""
        return {
            "orchestrator_url": self.config.orchestrator_url,
            "healthy": self._healthy,
            "last_check": self._last_check.isoformat() if self._last_check else None,
        }


# Singleton
_client: OrchestratorClient = None

def get_orchestrator_client() -> OrchestratorClient:
    global _client
    if _client is None:
        _client = OrchestratorClient()
    return _client

