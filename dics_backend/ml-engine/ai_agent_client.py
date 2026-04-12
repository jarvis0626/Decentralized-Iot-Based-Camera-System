# ai_agent_client.py
"""
AI Agent Integration Client
Sends ML threat alerts to the DICS AI Agent for intelligent triage and response.
"""
import logging
import requests
from typing import Dict, List, Optional, Any
from datetime import datetime
import uuid

logger = logging.getLogger("ml_engine.ai_agent")

# Default AI agent URL (can be overridden via environment)
AI_AGENT_URL = "http://127.0.0.1:8002"
AI_AGENT_TIMEOUT = 10  # seconds


# ============================================================================
# Threat Category → Attack Type Mapping
# ============================================================================
# Maps ML model threat categories to AI agent attack types
THREAT_TO_ATTACK_TYPE = {
    "C&C": "c2_communication",          # Command & Control
    "Botnet": "botnet_activity",         # Bot malware infection
    "DDoS": "ddos",                      # Denial of Service
    "DDOS": "ddos",                      # Alias
    "PortScan": "port_scan",             # Network scanning
    "Malware": "malware",                # Generic malware
}


# ============================================================================
# Risk Score Calculation Based on Threat Severity
# ============================================================================
# Base risk scores by threat category (0.0 - 1.0)
# Higher severity = higher base risk score
BASE_RISK_SCORES = {
    "C&C": 0.85,           # Critical - device talking to attacker
    "Botnet": 0.90,        # Critical - device infected with bot
    "DDoS": 0.75,          # High - service disruption
    "DDOS": 0.75,          # Alias
    "Malware": 0.70,       # High - malicious activity
    "PortScan": 0.50,      # Medium - reconnaissance
    "Benign": 0.05,        # Very low - normal traffic
}

# Confidence multiplier based on detection count
# More detections = higher confidence
CONFIDENCE_MULTIPLIER = {
    "C&C": {1: 0.75, 3: 0.85, 5: 0.90, 10: 0.95},          # Even 1 C&C is serious
    "Botnet": {1: 0.80, 3: 0.90, 5: 0.95, 10: 0.98},       # Botnet is critical
    "DDoS": {1: 0.70, 5: 0.85, 10: 0.90, 20: 0.95},        # DDoS needs volume
    "Malware": {1: 0.70, 3: 0.80, 5: 0.85, 10: 0.90},      # Malware needs evidence
    "PortScan": {1: 0.60, 10: 0.75, 20: 0.85, 50: 0.90},   # Scanning needs volume
}


def calculate_risk_score(threat_type: str, count: int, ml_confidence: float = 1.0) -> float:
    """
    Calculate risk score based on threat severity and detection count.
    
    Args:
        threat_type: ML threat category (C&C, Botnet, DDoS, Malware, PortScan)
        count: Number of detections of this threat type
        ml_confidence: ML model confidence (0.0-1.0), defaults to 1.0
    
    Returns:
        Risk score (0.0-1.0)
    """
    # Get base risk score
    base_risk = BASE_RISK_SCORES.get(threat_type, 0.50)
    
    # Get confidence multiplier based on count
    confidence_map = CONFIDENCE_MULTIPLIER.get(threat_type, {1: 0.70})
    
    # Find appropriate multiplier (use highest threshold met)
    multiplier = 0.70  # default
    for threshold in sorted(confidence_map.keys(), reverse=True):
        if count >= threshold:
            multiplier = confidence_map[threshold]
            break
    
    # Combine base risk with confidence
    risk_score = base_risk * multiplier * ml_confidence
    
    # Cap at 1.0
    return min(1.0, risk_score)


def calculate_confidence(threat_type: str, count: int, ml_confidence: float = 1.0) -> float:
    """
    Calculate confidence score based on detection count.
    
    Args:
        threat_type: ML threat category
        count: Number of detections
        ml_confidence: ML model confidence (0.0-1.0)
    
    Returns:
        Confidence score (0.0-1.0)
    """
    # Get confidence multiplier
    confidence_map = CONFIDENCE_MULTIPLIER.get(threat_type, {1: 0.70})
    
    # Find appropriate multiplier
    multiplier = 0.70  # default
    for threshold in sorted(confidence_map.keys(), reverse=True):
        if count >= threshold:
            multiplier = confidence_map[threshold]
            break
    
    # Combine with ML confidence
    confidence = multiplier * ml_confidence
    
    return min(1.0, confidence)


def extract_source_ips(fusion_result: Any, threat_type: str) -> List[str]:
    """
    Extract source IPs from fusion result for a specific threat type.
    
    Args:
        fusion_result: FusionResult object from fusion.py
        threat_type: Threat category to filter by
    
    Returns:
        List of source IP addresses
    """
    source_ips = set()
    
    try:
        # Try to get detections from fusion result
        detections = getattr(fusion_result, 'detections', [])
        
        for det in detections:
            # Check if this detection matches the threat type
            label = getattr(det, 'final_label', '')
            if label == threat_type:
                # Try to extract source IP from zeek data
                flow_idx = getattr(det, 'flow_idx', None)
                if flow_idx is not None:
                    # Get zeek dataframe if available
                    zeek_df = getattr(fusion_result, 'zeek_df', None)
                    if zeek_df is not None and flow_idx < len(zeek_df):
                        src_ip = zeek_df.iloc[flow_idx].get('id.orig_h', None)
                        if src_ip:
                            source_ips.add(str(src_ip))
    except Exception as e:
        logger.warning(f"Error extracting source IPs: {e}")
    
    # Fallback: if no IPs found, use empty list
    return list(source_ips) if source_ips else ["unknown"]


def create_ml_alert(
    threat_type: str,
    count: int,
    device_info: Dict[str, Any],
    fusion_result: Any = None,
    ml_confidence: float = 1.0
) -> Dict[str, Any]:
    """
    Create an MLAlert payload for the AI Agent.
    
    Args:
        threat_type: ML threat category (C&C, Botnet, DDoS, etc.)
        count: Number of detections
        device_info: Device information dict (id, ip, mac, vendor, model, etc.)
        fusion_result: Optional FusionResult for extracting source IPs
        ml_confidence: ML model confidence (0.0-1.0)
    
    Returns:
        MLAlert JSON payload
    """
    # Map threat type to attack type
    attack_type = THREAT_TO_ATTACK_TYPE.get(threat_type, threat_type.lower())
    
    # Calculate risk score and confidence
    risk_score = calculate_risk_score(threat_type, count, ml_confidence)
    confidence = calculate_confidence(threat_type, count, ml_confidence)
    
    # Extract source IPs
    source_ips = extract_source_ips(fusion_result, threat_type) if fusion_result else ["unknown"]
    
    # Create event ID
    event_id = f"ml-{uuid.uuid4().hex[:8]}-{threat_type.lower()}"
    
    # Build alert payload
    alert = {
        "event_id": event_id,
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": attack_type,
        "risk_score": round(risk_score, 4),
        "confidence": round(confidence, 4),
        "src_ips": source_ips,
        "device": {
            "id": device_info.get("id", 0),
            "ip": device_info.get("ip"),
            "mac": device_info.get("mac"),
            "vendor": device_info.get("vendor"),
            "model": device_info.get("model"),
            "location": device_info.get("location"),
            "firmware": device_info.get("firmware"),
        },
        "evidence": {
            "threat_type": threat_type,
            "detection_count": count,
            "ml_confidence": ml_confidence,
            "monitoring_session": True,
        },
        "metadata": {
            "source": "ml_engine",
            "pipeline": "twin" if fusion_result else "ml_only",
            "detection_time": datetime.utcnow().isoformat() + "Z",
        }
    }
    
    return alert


def send_alert_to_ai_agent(alert: Dict[str, Any], ai_agent_url: str = None) -> Optional[Dict[str, Any]]:
    """
    Send an ML alert to the AI Agent for processing.
    
    Args:
        alert: MLAlert JSON payload
        ai_agent_url: Optional override for AI agent URL
    
    Returns:
        AlertResponse from AI agent, or None if failed
    """
    url = (ai_agent_url or AI_AGENT_URL) + "/ml/alert"
    
    try:
        logger.info(
            f"Sending alert to AI Agent: event={alert['event_id']} "
            f"attack={alert['attack_type']} risk={alert['risk_score']:.2f} "
            f"confidence={alert['confidence']:.2f}"
        )
        
        response = requests.post(
            url,
            json=alert,
            timeout=AI_AGENT_TIMEOUT,
            headers={"Content-Type": "application/json"}
        )
        
        if response.status_code == 200:
            result = response.json()
            logger.info(
                f"AI Agent processed alert: event={alert['event_id']} "
                f"action={result.get('triage_action')} "
                f"severity={result.get('severity')} report={result.get('report_id')}"
            )
            return result
        else:
            logger.warning(
                f"AI Agent returned error: status={response.status_code} "
                f"response={response.text[:200]}"
            )
            return None
            
    except requests.exceptions.ConnectionError:
        logger.warning(f"AI Agent not available at {url} - skipping alert forwarding")
        return None
    except requests.exceptions.Timeout:
        logger.warning(f"AI Agent timeout - alert not forwarded")
        return None
    except Exception as e:
        logger.error(f"Error sending alert to AI Agent: {e}", exc_info=True)
        return None


def is_ai_agent_available(ai_agent_url: str = None) -> bool:
    """
    Check if AI Agent is available.
    
    Args:
        ai_agent_url: Optional override for AI agent URL
    
    Returns:
        True if AI agent is reachable
    """
    url = (ai_agent_url or AI_AGENT_URL) + "/health"
    
    try:
        response = requests.get(url, timeout=2)
        return response.status_code == 200
    except:
        return False

