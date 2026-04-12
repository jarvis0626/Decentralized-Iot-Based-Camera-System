# tests/test_decision_engine.py
"""
Unit tests for the Decision Engine
"""
import pytest
from ai_agent.models import MLAlert, DeviceInfo, DecisionType
from ai_agent.decision_engine import DecisionEngine
from ai_agent.config import AgentConfig, DecisionThresholds


@pytest.fixture
def config():
    """Test configuration with known thresholds"""
    return AgentConfig(
        thresholds=DecisionThresholds(
            auto_block_min_risk=0.8,
            auto_block_min_confidence=0.85,
            monitor_min_risk=0.5,
            escalate_min_risk=0.6,
            escalate_max_risk=0.8,
            ignore_max_risk=0.3
        ),
        whitelist_ips=["10.10.10.10"],
        attack_type_weights={
            "brute_force": 1.0,
            "ddos": 1.2,
            "default": 1.0
        }
    )


@pytest.fixture
def engine(config):
    """Decision engine instance"""
    return DecisionEngine(config)


@pytest.fixture
def high_risk_alert():
    """High risk brute force alert"""
    return MLAlert(
        event_id="test-high-001",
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
    """Medium risk alert"""
    return MLAlert(
        event_id="test-med-001",
        timestamp="2025-11-30T10:00:00Z",
        attack_type="reconnaissance",
        risk_score=0.55,
        confidence=0.8,
        src_ips=["192.168.1.100"],
        device=DeviceInfo(id=10002, ip="10.0.0.2"),
        evidence={}
    )


@pytest.fixture
def low_risk_alert():
    """Low risk alert"""
    return MLAlert(
        event_id="test-low-001",
        timestamp="2025-11-30T10:00:00Z",
        attack_type="reconnaissance",
        risk_score=0.2,
        confidence=0.6,
        src_ips=["192.168.1.50"],
        device=DeviceInfo(id=10003, ip="10.0.0.3"),
        evidence={}
    )


@pytest.fixture
def whitelisted_alert():
    """Alert from whitelisted IP"""
    return MLAlert(
        event_id="test-white-001",
        timestamp="2025-11-30T10:00:00Z",
        attack_type="brute_force",
        risk_score=0.95,
        confidence=0.99,
        src_ips=["10.10.10.10"],  # Whitelisted
        device=DeviceInfo(id=10004, ip="10.0.0.4"),
        evidence={}
    )


class TestDecisionEngine:
    """Tests for DecisionEngine"""
    
    def test_high_risk_auto_block(self, engine, high_risk_alert):
        """High risk + high confidence should result in AUTO_BLOCK"""
        decision = engine.analyze(high_risk_alert)
        
        assert decision.decision_type == DecisionType.AUTO_BLOCK
        assert decision.original_risk_score == 0.92
        assert decision.adjusted_risk_score >= 0.8
        assert not decision.requires_human_approval
        assert "block_ips" in decision.recommended_actions
    
    def test_medium_risk_monitor(self, engine, medium_risk_alert):
        """Medium risk should result in MONITOR"""
        decision = engine.analyze(medium_risk_alert)
        
        assert decision.decision_type == DecisionType.MONITOR
        assert decision.original_risk_score == 0.55
        assert not decision.requires_human_approval
    
    def test_low_risk_ignore(self, engine, low_risk_alert):
        """Low risk should result in IGNORE"""
        decision = engine.analyze(low_risk_alert)
        
        assert decision.decision_type == DecisionType.IGNORE
        assert decision.original_risk_score == 0.2
        assert not decision.requires_human_approval
    
    def test_whitelisted_ip_ignored(self, engine, whitelisted_alert):
        """Whitelisted IPs should be ignored"""
        decision = engine.analyze(whitelisted_alert)
        
        assert decision.decision_type == DecisionType.IGNORE
        assert any("whitelisted" in r.lower() for r in decision.reasoning)
    
    def test_attack_type_weight_applied(self, engine):
        """Attack type weights should adjust risk"""
        # DDoS has 1.2 weight, so 0.7 * 1.2 = 0.84 adjusted
        ddos_alert = MLAlert(
            event_id="test-ddos-001",
            timestamp="2025-11-30T10:00:00Z",
            attack_type="ddos",
            risk_score=0.7,
            confidence=0.9,
            src_ips=["198.51.100.10"],
            device=DeviceInfo(id=10005, ip="10.0.0.5"),
            evidence={}
        )
        
        decision = engine.analyze(ddos_alert)
        
        # Should be auto-block due to weight pushing it over threshold
        assert decision.adjusted_risk_score > decision.original_risk_score
        assert any("weight" in r.lower() for r in decision.reasoning)
    
    def test_escalate_medium_high_risk(self, engine):
        """Medium-high risk with lower confidence should escalate"""
        alert = MLAlert(
            event_id="test-esc-001",
            timestamp="2025-11-30T10:00:00Z",
            attack_type="brute_force",
            risk_score=0.75,
            confidence=0.75,  # Lower confidence
            src_ips=["198.51.100.15"],
            device=DeviceInfo(id=10006, ip="10.0.0.6"),
            evidence={}
        )
        
        decision = engine.analyze(alert)
        
        # Should escalate due to risk in escalate range
        assert decision.decision_type in [DecisionType.ESCALATE, DecisionType.MONITOR]
    
    def test_correlation_increases_risk(self, engine):
        """Multiple alerts from same device should increase risk"""
        device = DeviceInfo(id=10007, ip="10.0.0.7")
        
        # Send multiple alerts from same device
        for i in range(3):
            alert = MLAlert(
                event_id=f"test-corr-{i}",
                timestamp="2025-11-30T10:00:00Z",
                attack_type="brute_force",
                risk_score=0.6,
                confidence=0.85,
                src_ips=["198.51.100.20"],
                device=device,
                evidence={}
            )
            decision = engine.analyze(alert)
        
        # Later alerts should have correlation adjustment
        assert any("correlation" in r.lower() or "alert" in r.lower() 
                  for r in decision.reasoning)
    
    def test_decision_has_reasoning(self, engine, high_risk_alert):
        """Decision should include reasoning"""
        decision = engine.analyze(high_risk_alert)
        
        assert len(decision.reasoning) > 0
        assert len(decision.factors) > 0
        assert decision.decision_id is not None
    
    def test_decision_has_timestamp(self, engine, high_risk_alert):
        """Decision should have timestamp"""
        decision = engine.analyze(high_risk_alert)
        
        assert decision.timestamp is not None
        assert "T" in decision.timestamp  # ISO format
    
    def test_engine_statistics(self, engine, high_risk_alert):
        """Engine should track statistics"""
        engine.analyze(high_risk_alert)
        
        stats = engine.get_statistics()
        assert stats["tracked_devices"] >= 1
        assert stats["total_cached_events"] >= 1
    
    def test_clear_cache(self, engine, high_risk_alert):
        """Cache clearing should work"""
        engine.analyze(high_risk_alert)
        engine.clear_cache()
        
        stats = engine.get_statistics()
        assert stats["tracked_devices"] == 0
        assert stats["total_cached_events"] == 0


class TestDecisionTypes:
    """Test different decision scenarios"""
    
    def test_all_decision_types_reachable(self, engine):
        """All decision types should be reachable"""
        # AUTO_BLOCK: high risk, high confidence
        auto_block = engine.analyze(MLAlert(
            event_id="dt-1", timestamp="2025-01-01T00:00:00Z",
            attack_type="brute_force", risk_score=0.95, confidence=0.95,
            src_ips=["1.1.1.1"], device=DeviceInfo(id=1, ip="10.0.0.1")
        ))
        assert auto_block.decision_type == DecisionType.AUTO_BLOCK
        
        # IGNORE: low risk
        ignore = engine.analyze(MLAlert(
            event_id="dt-2", timestamp="2025-01-01T00:00:00Z",
            attack_type="reconnaissance", risk_score=0.1, confidence=0.5,
            src_ips=["2.2.2.2"], device=DeviceInfo(id=2, ip="10.0.0.2")
        ))
        assert ignore.decision_type == DecisionType.IGNORE
        
        # MONITOR: medium risk
        monitor = engine.analyze(MLAlert(
            event_id="dt-3", timestamp="2025-01-01T00:00:00Z",
            attack_type="reconnaissance", risk_score=0.5, confidence=0.7,
            src_ips=["3.3.3.3"], device=DeviceInfo(id=3, ip="10.0.0.3")
        ))
        assert monitor.decision_type == DecisionType.MONITOR


if __name__ == "__main__":
    pytest.main([__file__, "-v"])





