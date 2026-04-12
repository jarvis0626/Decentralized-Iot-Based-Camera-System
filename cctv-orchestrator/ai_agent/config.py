# ai_agent/config.py
"""
Configuration for the AI Agent
"""
import os
from typing import List, Dict
from pydantic import BaseModel


class DecisionThresholds(BaseModel):
    """Thresholds for AI triage decisions"""
    # Auto-mitigate: high risk + high confidence
    auto_mitigate_min_risk: float = 0.75
    auto_mitigate_min_confidence: float = 0.80
    
    # Escalate: critical risk (needs human review)
    escalate_min_risk: float = 0.92  # Only truly critical threats
    escalate_confidence_threshold: float = 0.70
    
    # Monitor: medium risk (lowered to catch more threats)
    monitor_min_risk: float = 0.35
    
    # Ignore: below this threshold
    ignore_max_risk: float = 0.30


class RateLimitConfig(BaseModel):
    """Rate limiting for auto-block actions"""
    max_blocks_per_minute: int = 20
    max_blocks_per_hour: int = 100
    cooldown_seconds: int = 5


class SMTPConfig(BaseModel):
    """SMTP server configuration"""
    host: str = "smtp.gmail.com"
    port: int = 587
    use_tls: bool = True
    username: str = ""  # Leave empty to use sender_email
    password: str = ""  # App password for Gmail, or regular password for other providers


class EmailConfig(BaseModel):
    """Email notification configuration"""
    enabled: bool = True
    sender_email: str = "dics-ai-agent@example.com"
    admin_recipients: List[str] = ["admin@example.com"]  # List of admin email addresses
    smtp: SMTPConfig = SMTPConfig()


class AgentConfig(BaseModel):
    """Main AI Agent configuration"""
    # Identity
    agent_name: str = "DICS-AI-Agent"
    agent_version: str = "2.0.0"
    
    # Decision thresholds
    thresholds: DecisionThresholds = DecisionThresholds()
    
    # Rate limiting
    rate_limit: RateLimitConfig = RateLimitConfig()
    
    # Attack type severity weights (multiplier for risk score)
    # Higher weight = more severe threat
    attack_weights: Dict[str, float] = {
        # ML Engine threat categories
        "c2_communication": 1.4,      # Command & Control - critical
        "botnet_activity": 1.5,       # Bot malware infection - most critical
        "ddos": 1.3,                  # Denial of Service - high severity
        "malware": 1.3,               # Generic malware - high severity
        "port_scan": 0.8,             # Network scanning - medium severity
        
        # Legacy attack types (for backward compatibility)
        "brute_force": 1.0,
        "unauthorized_access": 1.2,
        "data_exfiltration": 1.4,
        "credential_stuffing": 1.1,
        "reconnaissance": 0.6,
        "default": 1.0,
    }
    
    # Whitelisted IPs - NEVER block these
    whitelist_ips: List[str] = [
        "127.0.0.1",
        "10.0.0.1",      # Gateway
        "192.168.1.1",   # Router
    ]
    
    # Protected devices - require escalation before blocking
    protected_device_ids: List[int] = []
    
    # Orchestrator connection
    orchestrator_url: str = "http://127.0.0.1:8001"
    orchestrator_timeout: int = 30
    orchestrator_retries: int = 3
    
    # Email notifications
    email: EmailConfig = EmailConfig()
    
    # Logging
    log_level: str = "INFO"


# Global config instance
_config: AgentConfig = None


def get_config() -> AgentConfig:
    """Get or create configuration"""
    global _config
    if _config is None:
        _config = AgentConfig()
        
        # Override from environment
        if os.environ.get("ORCHESTRATOR_URL"):
            _config.orchestrator_url = os.environ["ORCHESTRATOR_URL"]
        if os.environ.get("AUTO_MITIGATE_MIN_RISK"):
            _config.thresholds.auto_mitigate_min_risk = float(os.environ["AUTO_MITIGATE_MIN_RISK"])
        if os.environ.get("WHITELIST_IPS"):
            _config.whitelist_ips = os.environ["WHITELIST_IPS"].split(",")
        
        # Email configuration from environment
        if os.environ.get("EMAIL_ENABLED"):
            _config.email.enabled = os.environ["EMAIL_ENABLED"].lower() in ("true", "1", "yes")
        if os.environ.get("EMAIL_SENDER"):
            _config.email.sender_email = os.environ["EMAIL_SENDER"]
        if os.environ.get("EMAIL_ADMIN_RECIPIENTS"):
            _config.email.admin_recipients = [e.strip() for e in os.environ["EMAIL_ADMIN_RECIPIENTS"].split(",")]
        if os.environ.get("SMTP_HOST"):
            _config.email.smtp.host = os.environ["SMTP_HOST"]
        if os.environ.get("SMTP_PORT"):
            _config.email.smtp.port = int(os.environ["SMTP_PORT"])
        if os.environ.get("SMTP_USERNAME"):
            _config.email.smtp.username = os.environ["SMTP_USERNAME"]
        if os.environ.get("SMTP_PASSWORD"):
            _config.email.smtp.password = os.environ["SMTP_PASSWORD"]
        if os.environ.get("SMTP_USE_TLS"):
            _config.email.smtp.use_tls = os.environ["SMTP_USE_TLS"].lower() in ("true", "1", "yes")
            
    return _config


def set_config(config: AgentConfig):
    """Set configuration"""
    global _config
    _config = config
