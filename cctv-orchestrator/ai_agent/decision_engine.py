# ai_agent/decision_engine.py
"""
AI Decision Engine - Threat Triage Logic
Analyzes ML alerts and determines appropriate response actions
"""
import logging
from typing import Dict, List, Tuple
from datetime import datetime, timedelta
from collections import defaultdict

from .models import MLAlert, AIDecision, TriageAction, SeverityLevel
from .config import get_config

logger = logging.getLogger("ai_agent.decision")


class DecisionEngine:
    """
    AI-driven decision engine for threat triage.
    
    Decision Logic (in order of priority):
    1. Whitelisted IPs → IGNORE
    2. Critical risk (≥0.90) → ESCALATE (needs human review)
    3. High risk (≥0.75) + High confidence (≥0.80) → AUTO_MITIGATE
    4. Medium risk (≥0.35) → MONITOR
    5. Low risk (<0.35) → IGNORE
    """
    
    def __init__(self):
        self.config = get_config()
        
        # Rate limiting state
        self._block_history: List[datetime] = []
        
        # Correlation tracking
        self._ip_history: Dict[str, List[dict]] = defaultdict(list)
        self._device_history: Dict[int, List[dict]] = defaultdict(list)
    
    def analyze(self, alert: MLAlert) -> AIDecision:
        """
        Analyze an ML alert and return a triage decision.
        """
        reasoning = []
        risk_factors = {
            "original_risk": alert.risk_score,
            "original_confidence": alert.confidence,
        }
        
        # Step 1: Check whitelist FIRST
        whitelisted = self._check_whitelist(alert.src_ips)
        if whitelisted:
            reasoning.append(f"Source IP(s) {whitelisted} are whitelisted - protected from blocking")
            risk_factors["whitelisted_ips"] = whitelisted
            
            if set(whitelisted) == set(alert.src_ips):
                reasoning.append("All source IPs are whitelisted - IGNORE decision")
                return self._create_decision(
                    TriageAction.IGNORE, SeverityLevel.INFO,
                    alert.risk_score, 0.0, alert.confidence,
                    reasoning, risk_factors
                )
        
        # Step 2: Calculate adjusted risk (for high-severity decisions)
        weight = self.config.attack_weights.get(
            alert.attack_type, 
            self.config.attack_weights["default"]
        )
        weighted_risk = alert.risk_score * weight
        reasoning.append(f"Attack type '{alert.attack_type}' weight: {weight}x -> weighted risk: {weighted_risk:.3f}")
        risk_factors["attack_weight"] = weight
        
        # Step 3: IP reputation adjustment (small bonus for repeat offenders)
        ip_adjustment, ip_reasons = self._analyze_ip_reputation(alert.src_ips)
        weighted_risk += ip_adjustment
        reasoning.extend(ip_reasons)
        risk_factors["ip_reputation_adjustment"] = ip_adjustment
        
        # Step 4: Correlation check
        corr_adjustment, corr_reasons = self._check_correlation(alert)
        weighted_risk += corr_adjustment
        reasoning.extend(corr_reasons)
        risk_factors["correlation_adjustment"] = corr_adjustment
        
        # Step 5: Confidence factor (only for AUTO_MITIGATE decisions)
        conf_factor = self._confidence_factor(alert.confidence)
        adjusted_risk = min(1.0, max(0.0, weighted_risk * conf_factor))
        reasoning.append(f"Confidence factor: {conf_factor:.2f} -> adjusted risk: {adjusted_risk:.3f}")
        risk_factors["confidence_factor"] = conf_factor
        risk_factors["adjusted_risk"] = adjusted_risk
        
        # Step 6: Determine severity based on ORIGINAL risk (more intuitive)
        severity = self._determine_severity(alert.risk_score)
        reasoning.append(f"Severity classification: {severity.value} (based on original risk {alert.risk_score:.2f})")
        
        # Step 7: Determine triage action
        # Use ORIGINAL risk for thresholds to avoid over-adjustment
        action = self._determine_action(
            original_risk=alert.risk_score,
            adjusted_risk=adjusted_risk,
            confidence=alert.confidence,
            alert=alert
        )
        reasoning.append(f"Triage decision: {action.value}")
        
        # Store for correlation
        self._store_for_correlation(alert)
        
        return self._create_decision(
            action, severity,
            alert.risk_score, adjusted_risk, alert.confidence,
            reasoning, risk_factors
        )
    
    def _check_whitelist(self, src_ips: List[str]) -> List[str]:
        """Return IPs that are whitelisted"""
        return [ip for ip in src_ips if ip in self.config.whitelist_ips]
    
    def _analyze_ip_reputation(self, src_ips: List[str]) -> Tuple[float, List[str]]:
        """Analyze IP reputation based on history"""
        adjustment = 0.0
        reasons = []
        
        for ip in src_ips:
            history = self._ip_history.get(ip, [])
            recent = [h for h in history if self._is_recent(h["timestamp"], hours=24)]
            
            if len(recent) >= 5:
                adjustment += 0.10  # Reduced from 0.15
                reasons.append(f"IP {ip}: {len(recent)} events in 24h -> repeat offender (+0.10)")
            elif len(recent) >= 2:
                adjustment += 0.03  # Reduced from 0.05
                reasons.append(f"IP {ip}: {len(recent)} recent events (+0.03)")
        
        return adjustment, reasons
    
    def _check_correlation(self, alert: MLAlert) -> Tuple[float, List[str]]:
        """Check for correlated attacks"""
        adjustment = 0.0
        reasons = []
        
        device_id = alert.device.id
        device_events = self._device_history.get(device_id, [])
        recent_device = [e for e in device_events if self._is_recent(e["timestamp"], minutes=30)]
        
        if len(recent_device) >= 3:
            adjustment += 0.05  # Reduced from 0.10
            reasons.append(f"Device {device_id}: {len(recent_device)} attacks in 30min -> under attack (+0.05)")
        
        # Check for coordinated attack
        attack_type = alert.attack_type
        coordinated = 0
        for dev_id, events in self._device_history.items():
            if dev_id != device_id:
                for e in events:
                    if e["attack_type"] == attack_type and self._is_recent(e["timestamp"], minutes=15):
                        coordinated += 1
                        break
        
        if coordinated >= 2:
            adjustment += 0.05  # Reduced from 0.15
            reasons.append(f"Coordinated attack detected: {coordinated} other devices (+0.05)")
        
        return adjustment, reasons
    
    def _confidence_factor(self, confidence: float) -> float:
        """Calculate confidence factor - less aggressive"""
        if confidence >= 0.95:
            return 1.05
        elif confidence >= 0.85:
            return 1.0
        elif confidence >= 0.70:
            return 0.95
        else:
            return 0.90
    
    def _determine_severity(self, risk: float) -> SeverityLevel:
        """Determine severity level from ORIGINAL risk score"""
        if risk >= 0.85:
            return SeverityLevel.CRITICAL
        elif risk >= 0.65:
            return SeverityLevel.HIGH
        elif risk >= 0.40:
            return SeverityLevel.MEDIUM
        elif risk >= 0.20:
            return SeverityLevel.LOW
        else:
            return SeverityLevel.INFO
    
    def _determine_action(
        self, 
        original_risk: float,
        adjusted_risk: float,
        confidence: float,
        alert: MLAlert
    ) -> TriageAction:
        """
        Determine triage action based on risk scores.
        
        Decision tree:
        1. ESCALATE: original_risk >= 0.90 (critical threats need human review)
        2. AUTO_MITIGATE: original_risk >= 0.75 AND confidence >= 0.80 (high risk, high confidence)
        3. MONITOR: original_risk >= 0.35 (medium risk - observe)
        4. IGNORE: everything else (low risk)
        """
        t = self.config.thresholds
        
        # 1. Critical risk → ESCALATE (human review required)
        if original_risk >= t.escalate_min_risk:
            return TriageAction.ESCALATE
        
        # 2. High risk + high confidence → AUTO_MITIGATE
        if original_risk >= t.auto_mitigate_min_risk and confidence >= t.auto_mitigate_min_confidence:
            if self._check_rate_limit():
                return TriageAction.AUTO_MITIGATE
            else:
                return TriageAction.ESCALATE  # Rate limited
        
        # 3. High risk but lower confidence → ESCALATE for review
        if original_risk >= t.auto_mitigate_min_risk and confidence < t.auto_mitigate_min_confidence:
            return TriageAction.ESCALATE
        
        # 4. Medium risk → MONITOR
        if original_risk >= t.monitor_min_risk:
            return TriageAction.MONITOR
        
        # 5. Low risk → IGNORE
        return TriageAction.IGNORE
    
    def _check_rate_limit(self) -> bool:
        """Check if we're within rate limits"""
        now = datetime.utcnow()
        limit = self.config.rate_limit
        
        minute_ago = now - timedelta(minutes=1)
        hour_ago = now - timedelta(hours=1)
        self._block_history = [t for t in self._block_history if t > hour_ago]
        
        blocks_last_minute = sum(1 for t in self._block_history if t > minute_ago)
        blocks_last_hour = len(self._block_history)
        
        if blocks_last_minute >= limit.max_blocks_per_minute:
            logger.warning("Rate limit: %d blocks in last minute", blocks_last_minute)
            return False
        
        if blocks_last_hour >= limit.max_blocks_per_hour:
            logger.warning("Rate limit: %d blocks in last hour", blocks_last_hour)
            return False
        
        return True
    
    def record_block(self):
        """Record a block action for rate limiting"""
        self._block_history.append(datetime.utcnow())
    
    def _store_for_correlation(self, alert: MLAlert):
        """Store alert for future correlation"""
        event_data = {
            "event_id": alert.event_id,
            "timestamp": alert.timestamp,
            "attack_type": alert.attack_type,
            "risk_score": alert.risk_score,
        }
        
        self._device_history[alert.device.id].append(event_data)
        if len(self._device_history[alert.device.id]) > 100:
            self._device_history[alert.device.id] = self._device_history[alert.device.id][-50:]
        
        for ip in alert.src_ips:
            self._ip_history[ip].append(event_data)
            if len(self._ip_history[ip]) > 100:
                self._ip_history[ip] = self._ip_history[ip][-50:]
    
    def _is_recent(self, timestamp_str: str, hours: int = 0, minutes: int = 0) -> bool:
        """Check if timestamp is recent"""
        try:
            ts = datetime.fromisoformat(timestamp_str.replace("Z", "+00:00"))
            ts = ts.replace(tzinfo=None)
            cutoff = datetime.utcnow() - timedelta(hours=hours, minutes=minutes)
            return ts > cutoff
        except:
            return False
    
    def _create_decision(
        self, action: TriageAction, severity: SeverityLevel,
        original_risk: float, adjusted_risk: float, confidence: float,
        reasoning: List[str], risk_factors: Dict
    ) -> AIDecision:
        """Create decision object"""
        return AIDecision(
            action=action,
            severity=severity,
            original_risk_score=original_risk,
            adjusted_risk_score=adjusted_risk,
            confidence=confidence,
            reasoning=reasoning,
            risk_factors=risk_factors,
        )
    
    def get_stats(self) -> Dict:
        """Get engine statistics"""
        return {
            "tracked_devices": len(self._device_history),
            "tracked_ips": len(self._ip_history),
            "recent_blocks": len(self._block_history),
        }
    
    def clear_state(self):
        """Clear all cached state (useful for testing)"""
        self._ip_history.clear()
        self._device_history.clear()
        self._block_history.clear()


# Singleton
_engine: DecisionEngine = None

def get_decision_engine() -> DecisionEngine:
    global _engine
    if _engine is None:
        _engine = DecisionEngine()
    return _engine
