# ai_agent/storage.py
"""
Storage layer for threat reports
Uses SQLite for persistence (no blockchain)
"""
import json
import logging
from datetime import datetime
from typing import List, Optional, Dict, Any
import sqlite3
import os

from .models import ThreatReport, TriageAction, SeverityLevel

logger = logging.getLogger("ai_agent.storage")

# Database file
DB_PATH = os.environ.get("AI_AGENT_DB", "ai_agent.db")


def init_db():
    """Initialize database tables"""
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()
    
    # Drop old table if schema changed (simple migration)
    try:
        cursor.execute("SELECT severity FROM threat_reports LIMIT 1")
    except sqlite3.OperationalError:
        # Column doesn't exist - drop and recreate
        cursor.execute("DROP TABLE IF EXISTS threat_reports")
        logger.info("Dropped old threat_reports table (schema changed)")
    
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS threat_reports (
            report_id TEXT PRIMARY KEY,
            event_id TEXT NOT NULL,
            event_timestamp TEXT NOT NULL,
            generated_at TEXT NOT NULL,
            
            -- Device
            device_id INTEGER,
            device_ip TEXT,
            device_vendor TEXT,
            device_location TEXT,
            
            -- Threat
            attack_type TEXT NOT NULL,
            severity TEXT NOT NULL,
            ml_risk_score REAL,
            ml_confidence REAL,
            adjusted_risk_score REAL,
            
            -- IPs
            source_ips TEXT,
            
            -- Decision
            triage_action TEXT NOT NULL,
            decision_reasoning TEXT,
            risk_factors TEXT,
            
            -- Actions
            orchestrator_status TEXT,
            actions_executed TEXT,
            playbook_used TEXT,
            
            -- Recommendations
            recommended_actions TEXT,
            follow_up_required INTEGER,
            
            -- Meta
            processing_time_ms REAL,
            full_report TEXT
        )
    """)
    
    cursor.execute("""
        CREATE INDEX IF NOT EXISTS idx_event_id ON threat_reports(event_id)
    """)
    cursor.execute("""
        CREATE INDEX IF NOT EXISTS idx_severity ON threat_reports(severity)
    """)
    cursor.execute("""
        CREATE INDEX IF NOT EXISTS idx_triage_action ON threat_reports(triage_action)
    """)
    cursor.execute("""
        CREATE INDEX IF NOT EXISTS idx_generated_at ON threat_reports(generated_at)
    """)
    
    conn.commit()
    conn.close()
    logger.info("Database initialized: %s", DB_PATH)


def save_report(report: ThreatReport) -> bool:
    """Save a threat report to database"""
    try:
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        cursor.execute("""
            INSERT OR REPLACE INTO threat_reports (
                report_id, event_id, event_timestamp, generated_at,
                device_id, device_ip, device_vendor, device_location,
                attack_type, severity, ml_risk_score, ml_confidence, adjusted_risk_score,
                source_ips, triage_action, decision_reasoning, risk_factors,
                orchestrator_status, actions_executed, playbook_used,
                recommended_actions, follow_up_required, processing_time_ms, full_report
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """, (
            report.report_id,
            report.event_id,
            report.event_timestamp,
            report.generated_at,
            report.device.id,
            report.device.ip,
            report.device.vendor,
            report.device.location,
            report.attack_type,
            report.severity.value,
            report.ml_risk_score,
            report.ml_confidence,
            report.adjusted_risk_score,
            json.dumps(report.source_ips),
            report.triage_action.value,
            json.dumps(report.decision_reasoning),
            json.dumps(report.risk_factors),
            report.orchestrator_status,
            json.dumps([a.dict() for a in report.actions_executed]),
            report.playbook_used,
            json.dumps(report.recommended_actions),
            1 if report.follow_up_required else 0,
            report.processing_time_ms,
            report.json()
        ))
        
        conn.commit()
        conn.close()
        logger.debug("Saved report %s", report.report_id)
        return True
    except Exception as e:
        logger.exception("Failed to save report: %s", e)
        return False


def get_report(report_id: str) -> Optional[ThreatReport]:
    """Get a report by ID"""
    try:
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        cursor.execute(
            "SELECT full_report FROM threat_reports WHERE report_id = ?",
            (report_id,)
        )
        row = cursor.fetchone()
        conn.close()
        
        if row:
            return ThreatReport.parse_raw(row[0])
        return None
    except Exception as e:
        logger.exception("Failed to get report: %s", e)
        return None


def get_report_by_event(event_id: str) -> Optional[ThreatReport]:
    """Get a report by event ID"""
    try:
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        cursor.execute(
            "SELECT full_report FROM threat_reports WHERE event_id = ?",
            (event_id,)
        )
        row = cursor.fetchone()
        conn.close()
        
        if row:
            return ThreatReport.parse_raw(row[0])
        return None
    except Exception as e:
        logger.exception("Failed to get report by event: %s", e)
        return None


def list_reports(
    limit: int = 50,
    offset: int = 0,
    severity: Optional[str] = None,
    triage_action: Optional[str] = None,
    attack_type: Optional[str] = None
) -> List[ThreatReport]:
    """List reports with optional filters"""
    try:
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        query = "SELECT full_report FROM threat_reports WHERE 1=1"
        params = []
        
        if severity:
            query += " AND severity = ?"
            params.append(severity)
        if triage_action:
            query += " AND triage_action = ?"
            params.append(triage_action)
        if attack_type:
            query += " AND attack_type = ?"
            params.append(attack_type)
        
        query += " ORDER BY generated_at DESC LIMIT ? OFFSET ?"
        params.extend([limit, offset])
        
        cursor.execute(query, params)
        rows = cursor.fetchall()
        conn.close()
        
        return [ThreatReport.parse_raw(row[0]) for row in rows]
    except Exception as e:
        logger.exception("Failed to list reports: %s", e)
        return []


def get_stats() -> Dict[str, Any]:
    """Get report statistics"""
    try:
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        # Total reports
        cursor.execute("SELECT COUNT(*) FROM threat_reports")
        total = cursor.fetchone()[0]
        
        # By severity
        cursor.execute("""
            SELECT severity, COUNT(*) FROM threat_reports 
            GROUP BY severity
        """)
        by_severity = dict(cursor.fetchall())
        
        # By triage action
        cursor.execute("""
            SELECT triage_action, COUNT(*) FROM threat_reports 
            GROUP BY triage_action
        """)
        by_action = dict(cursor.fetchall())
        
        # By attack type
        cursor.execute("""
            SELECT attack_type, COUNT(*) FROM threat_reports 
            GROUP BY attack_type
        """)
        by_attack = dict(cursor.fetchall())
        
        # Follow-ups required
        cursor.execute("""
            SELECT COUNT(*) FROM threat_reports WHERE follow_up_required = 1
        """)
        follow_ups = cursor.fetchone()[0]
        
        conn.close()
        
        return {
            "total_reports": total,
            "by_severity": by_severity,
            "by_triage_action": by_action,
            "by_attack_type": by_attack,
            "follow_ups_required": follow_ups,
        }
    except Exception as e:
        logger.exception("Failed to get stats: %s", e)
        return {}


# Initialize on import
init_db()
