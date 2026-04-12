# ai_agent/email_service.py
"""
Email Service for Sending Threat Reports
Sends formatted threat reports to admin email addresses
"""
import logging
import smtplib
from email.mime.text import MIMEText
from email.mime.multipart import MIMEMultipart
from typing import List, Optional
from datetime import datetime

from .models import ThreatReport, SeverityLevel, TriageAction
from .config import get_config

logger = logging.getLogger("ai_agent.email")


class EmailService:
    """
    Service for sending threat reports via email
    """
    
    def __init__(self):
        self.config = get_config()
        self._emails_sent = 0
        self._emails_failed = 0
    
    def send_report(self, report: ThreatReport) -> bool:
        """
        Send a threat report via email to configured admin recipients
        
        Args:
            report: The ThreatReport to send
            
        Returns:
            True if email sent successfully, False otherwise
        """
        if not self.config.email.enabled:
            logger.debug("Email notifications disabled")
            return False
        
        if not self.config.email.admin_recipients:
            logger.warning("No admin email recipients configured")
            return False
        
        try:
            # Create email message
            msg = self._create_email(report)
            
            # Send email
            self._send_email(msg, self.config.email.admin_recipients)
            
            self._emails_sent += 1
            logger.info(
                "Sent threat report email: report_id=%s to=%s",
                report.report_id, ", ".join(self.config.email.admin_recipients)
            )
            return True
            
        except Exception as e:
            self._emails_failed += 1
            logger.exception("Failed to send threat report email: %s", e)
            return False
    
    def _create_email(self, report: ThreatReport) -> MIMEMultipart:
        """Create a formatted email message from a threat report"""
        msg = MIMEMultipart('alternative')
        
        # Email headers
        msg['Subject'] = self._get_subject(report)
        msg['From'] = self.config.email.sender_email
        msg['To'] = ", ".join(self.config.email.admin_recipients)
        msg['Date'] = datetime.utcnow().strftime('%a, %d %b %Y %H:%M:%S +0000')
        
        # Create plain text version
        text_content = self._create_text_content(report)
        
        # Create HTML version
        html_content = self._create_html_content(report)
        
        # Attach both versions
        msg.attach(MIMEText(text_content, 'plain'))
        msg.attach(MIMEText(html_content, 'html'))
        
        return msg
    
    def _get_subject(self, report: ThreatReport) -> str:
        """Generate email subject line based on report severity"""
        severity_emoji = {
            SeverityLevel.CRITICAL: "🔴",
            SeverityLevel.HIGH: "🟠",
            SeverityLevel.MEDIUM: "🟡",
            SeverityLevel.LOW: "🟢",
            SeverityLevel.INFO: "ℹ️"
        }
        
        emoji = severity_emoji.get(report.severity, "⚠️")
        action_text = report.triage_action.value.replace("_", " ").title()
        
        return f"{emoji} [{report.severity.value.upper()}] {report.attack_type.replace('_', ' ').title()} - {action_text} | Device: {report.device.ip}"
    
    def _create_text_content(self, report: ThreatReport) -> str:
        """Create plain text email content"""
        lines = [
            "=" * 70,
            "DICS AI AGENT - THREAT REPORT",
            "=" * 70,
            "",
            f"Report ID: {report.report_id}",
            f"Generated: {report.generated_at}",
            f"Event ID: {report.event_id}",
            "",
            "THREAT SUMMARY",
            "-" * 70,
            f"Attack Type: {report.attack_type.replace('_', ' ').title()}",
            f"Severity: {report.severity.value.upper()}",
            f"Triage Action: {report.triage_action.value.replace('_', ' ').title()}",
            f"ML Risk Score: {report.ml_risk_score:.2%}",
            f"ML Confidence: {report.ml_confidence:.2%}",
            f"Adjusted Risk: {report.adjusted_risk_score:.2%}",
            "",
            "DEVICE INFORMATION",
            "-" * 70,
            f"Device ID: {report.device.id}",
            f"IP Address: {report.device.ip}",
            f"Vendor: {report.device.vendor or 'Unknown'}",
            f"Model: {report.device.model or 'Unknown'}",
            f"Location: {report.device.location or 'Unknown'}",
            "",
            "ATTACK INDICATORS",
            "-" * 70,
            f"Source IPs: {', '.join(report.source_ips)}",
        ]
        
        # Add indicators
        if report.indicators:
            for key, value in report.indicators.items():
                lines.append(f"{key.replace('_', ' ').title()}: {value}")
        
        lines.extend([
            "",
            "AI DECISION",
            "-" * 70,
        ])
        
        # Add reasoning
        if report.decision_reasoning:
            lines.append("Reasoning:")
            for reason in report.decision_reasoning:
                lines.append(f"  • {reason}")
        
        # Add risk factors
        if report.risk_factors:
            lines.append("")
            lines.append("Risk Factors:")
            for factor, value in report.risk_factors.items():
                lines.append(f"  • {factor.replace('_', ' ').title()}: {value}")
        
        lines.extend([
            "",
            "ORCHESTRATOR ACTIONS",
            "-" * 70,
            f"Status: {report.orchestrator_status}",
        ])
        
        if report.playbook_used:
            lines.append(f"Playbook: {report.playbook_used}")
        
        if report.actions_executed:
            lines.append("Actions Executed:")
            for action in report.actions_executed:
                status = "✓" if action.success else "✗"
                lines.append(f"  {status} {action.action_type} on {action.target}")
                if action.details:
                    lines.append(f"    Details: {action.details}")
        
        lines.extend([
            "",
            "RECOMMENDATIONS",
            "-" * 70,
        ])
        
        if report.recommended_actions:
            for i, rec in enumerate(report.recommended_actions, 1):
                lines.append(f"{i}. {rec}")
        else:
            lines.append("No specific recommendations at this time.")
        
        if report.follow_up_required:
            lines.append("")
            lines.append("⚠️  FOLLOW-UP REQUIRED")
        
        lines.extend([
            "",
            "=" * 70,
            f"This is an automated report from the DICS AI Agent v{report.agent_version}",
            "=" * 70,
        ])
        
        return "\n".join(lines)
    
    def _create_html_content(self, report: ThreatReport) -> str:
        """Create HTML email content with styling"""
        severity_colors = {
            SeverityLevel.CRITICAL: "#dc3545",  # Red
            SeverityLevel.HIGH: "#fd7e14",      # Orange
            SeverityLevel.MEDIUM: "#ffc107",     # Yellow
            SeverityLevel.LOW: "#28a745",       # Green
            SeverityLevel.INFO: "#17a2b8"        # Blue
        }
        
        action_colors = {
            TriageAction.AUTO_MITIGATE: "#dc3545",
            TriageAction.ESCALATE: "#fd7e14",
            TriageAction.MONITOR: "#ffc107",
            TriageAction.IGNORE: "#6c757d"
        }
        
        severity_color = severity_colors.get(report.severity, "#6c757d")
        action_color = action_colors.get(report.triage_action, "#6c757d")
        
        # Format indicators
        indicators_html = ""
        if report.indicators:
            indicators_html = "<ul>"
            for key, value in report.indicators.items():
                indicators_html += f"<li><strong>{key.replace('_', ' ').title()}:</strong> {value}</li>"
            indicators_html += "</ul>"
        else:
            indicators_html = "<p>No additional indicators available.</p>"
        
        # Format reasoning
        reasoning_html = ""
        if report.decision_reasoning:
            reasoning_html = "<ul>"
            for reason in report.decision_reasoning:
                reasoning_html += f"<li>{reason}</li>"
            reasoning_html += "</ul>"
        else:
            reasoning_html = "<p>No specific reasoning provided.</p>"
        
        # Format risk factors
        risk_factors_html = ""
        if report.risk_factors:
            risk_factors_html = "<ul>"
            for factor, value in report.risk_factors.items():
                risk_factors_html += f"<li><strong>{factor.replace('_', ' ').title()}:</strong> {value}</li>"
            risk_factors_html += "</ul>"
        else:
            risk_factors_html = "<p>No additional risk factors identified.</p>"
        
        # Format actions
        actions_html = ""
        if report.actions_executed:
            actions_html = "<ul>"
            for action in report.actions_executed:
                status_icon = "✓" if action.success else "✗"
                status_color = "#28a745" if action.success else "#dc3545"
                actions_html += f"""
                <li>
                    <span style="color: {status_color}; font-weight: bold;">{status_icon}</span>
                    <strong>{action.action_type}</strong> on <code>{action.target}</code>
                    {f'<br><small style="color: #6c757d;">Details: {action.details}</small>' if action.details else ''}
                </li>
                """
            actions_html += "</ul>"
        else:
            actions_html = "<p>No actions executed.</p>"
        
        # Format recommendations
        recommendations_html = ""
        if report.recommended_actions:
            recommendations_html = "<ol>"
            for rec in report.recommended_actions:
                recommendations_html += f"<li>{rec}</li>"
            recommendations_html += "</ol>"
        else:
            recommendations_html = "<p>No specific recommendations at this time.</p>"
        
        html = f"""
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <style>
        body {{
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
            line-height: 1.6;
            color: #333;
            max-width: 800px;
            margin: 0 auto;
            padding: 20px;
            background-color: #f5f5f5;
        }}
        .container {{
            background-color: white;
            border-radius: 8px;
            padding: 30px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }}
        .header {{
            border-bottom: 3px solid {severity_color};
            padding-bottom: 20px;
            margin-bottom: 30px;
        }}
        .header h1 {{
            margin: 0;
            color: {severity_color};
            font-size: 24px;
        }}
        .badge {{
            display: inline-block;
            padding: 4px 12px;
            border-radius: 4px;
            font-size: 12px;
            font-weight: bold;
            text-transform: uppercase;
            margin-left: 10px;
        }}
        .severity-badge {{
            background-color: {severity_color};
            color: white;
        }}
        .action-badge {{
            background-color: {action_color};
            color: white;
        }}
        .section {{
            margin-bottom: 30px;
        }}
        .section h2 {{
            color: #2c3e50;
            border-bottom: 2px solid #ecf0f1;
            padding-bottom: 10px;
            margin-bottom: 15px;
            font-size: 18px;
        }}
        .info-grid {{
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 15px;
            margin-bottom: 20px;
        }}
        .info-item {{
            padding: 10px;
            background-color: #f8f9fa;
            border-radius: 4px;
        }}
        .info-item strong {{
            display: block;
            color: #495057;
            font-size: 12px;
            text-transform: uppercase;
            margin-bottom: 5px;
        }}
        .info-item span {{
            color: #212529;
            font-size: 14px;
        }}
        .source-ips {{
            background-color: #fff3cd;
            border-left: 4px solid #ffc107;
            padding: 10px 15px;
            margin: 10px 0;
        }}
        .follow-up {{
            background-color: #f8d7da;
            border-left: 4px solid #dc3545;
            padding: 15px;
            margin: 20px 0;
            border-radius: 4px;
        }}
        .footer {{
            margin-top: 40px;
            padding-top: 20px;
            border-top: 1px solid #ecf0f1;
            text-align: center;
            color: #6c757d;
            font-size: 12px;
        }}
        code {{
            background-color: #f4f4f4;
            padding: 2px 6px;
            border-radius: 3px;
            font-family: 'Courier New', monospace;
            font-size: 13px;
        }}
        ul, ol {{
            margin: 10px 0;
            padding-left: 25px;
        }}
        li {{
            margin: 5px 0;
        }}
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <h1>
                🛡️ Threat Report
                <span class="badge severity-badge">{report.severity.value.upper()}</span>
                <span class="badge action-badge">{report.triage_action.value.replace('_', ' ').title()}</span>
            </h1>
            <p style="color: #6c757d; margin: 10px 0 0 0;">
                Report ID: <code>{report.report_id}</code> | 
                Event ID: <code>{report.event_id}</code> | 
                Generated: {report.generated_at}
            </p>
        </div>
        
        <div class="section">
            <h2>📊 Threat Summary</h2>
            <div class="info-grid">
                <div class="info-item">
                    <strong>Attack Type</strong>
                    <span>{report.attack_type.replace('_', ' ').title()}</span>
                </div>
                <div class="info-item">
                    <strong>Severity</strong>
                    <span style="color: {severity_color}; font-weight: bold;">{report.severity.value.upper()}</span>
                </div>
                <div class="info-item">
                    <strong>ML Risk Score</strong>
                    <span>{report.ml_risk_score:.2%}</span>
                </div>
                <div class="info-item">
                    <strong>ML Confidence</strong>
                    <span>{report.ml_confidence:.2%}</span>
                </div>
                <div class="info-item">
                    <strong>Adjusted Risk</strong>
                    <span>{report.adjusted_risk_score:.2%}</span>
                </div>
                <div class="info-item">
                    <strong>Triage Action</strong>
                    <span style="color: {action_color}; font-weight: bold;">{report.triage_action.value.replace('_', ' ').title()}</span>
                </div>
            </div>
        </div>
        
        <div class="section">
            <h2>📱 Device Information</h2>
            <div class="info-grid">
                <div class="info-item">
                    <strong>Device ID</strong>
                    <span>{report.device.id}</span>
                </div>
                <div class="info-item">
                    <strong>IP Address</strong>
                    <span><code>{report.device.ip}</code></span>
                </div>
                <div class="info-item">
                    <strong>Vendor</strong>
                    <span>{report.device.vendor or 'Unknown'}</span>
                </div>
                <div class="info-item">
                    <strong>Model</strong>
                    <span>{report.device.model or 'Unknown'}</span>
                </div>
                {f'<div class="info-item"><strong>Location</strong><span>{report.device.location}</span></div>' if report.device.location else ''}
            </div>
        </div>
        
        <div class="section">
            <h2>🔍 Attack Indicators</h2>
            <div class="source-ips">
                <strong>Source IP Addresses:</strong><br>
                {', '.join([f'<code>{ip}</code>' for ip in report.source_ips])}
            </div>
            {indicators_html}
        </div>
        
        <div class="section">
            <h2>🤖 AI Decision</h2>
            <h3 style="font-size: 14px; color: #6c757d; margin-top: 0;">Reasoning:</h3>
            {reasoning_html}
            <h3 style="font-size: 14px; color: #6c757d; margin-top: 20px;">Risk Factors:</h3>
            {risk_factors_html}
        </div>
        
        <div class="section">
            <h2>⚙️ Orchestrator Actions</h2>
            <p><strong>Status:</strong> {report.orchestrator_status}</p>
            {f'<p><strong>Playbook:</strong> <code>{report.playbook_used}</code></p>' if report.playbook_used else ''}
            <h3 style="font-size: 14px; color: #6c757d; margin-top: 15px;">Actions Executed:</h3>
            {actions_html}
        </div>
        
        <div class="section">
            <h2>💡 Recommendations</h2>
            {recommendations_html}
        </div>
        
        {f'<div class="follow-up"><strong>⚠️ FOLLOW-UP REQUIRED</strong><br>This threat requires manual review and follow-up action.</div>' if report.follow_up_required else ''}
        
        <div class="footer">
            <p>This is an automated report from the <strong>DICS AI Agent v{report.agent_version}</strong></p>
            <p>Generated at {report.generated_at}</p>
            {f'<p>Processing time: {report.processing_time_ms:.1f}ms</p>' if report.processing_time_ms else ''}
        </div>
    </div>
</body>
</html>
        """
        
        return html.strip()
    
    def _send_email(self, msg: MIMEMultipart, recipients: List[str]) -> None:
        """Send email via SMTP"""
        smtp_config = self.config.email.smtp
        
        # Connect to SMTP server
        if smtp_config.use_tls:
            server = smtplib.SMTP(smtp_config.host, smtp_config.port)
            server.starttls()
        else:
            server = smtplib.SMTP_SSL(smtp_config.host, smtp_config.port)
        
        # Authenticate if credentials provided
        if smtp_config.username and smtp_config.password:
            server.login(smtp_config.username, smtp_config.password)
        
        # Send email
        server.send_message(msg, from_addr=self.config.email.sender_email, to_addrs=recipients)
        server.quit()
    
    def get_stats(self) -> dict:
        """Get email service statistics"""
        return {
            "emails_sent": self._emails_sent,
            "emails_failed": self._emails_failed,
            "enabled": self.config.email.enabled,
            "recipients_count": len(self.config.email.admin_recipients) if self.config.email.admin_recipients else 0
        }


# Singleton
_email_service: EmailService = None


def get_email_service() -> EmailService:
    """Get or create email service instance"""
    global _email_service
    if _email_service is None:
        _email_service = EmailService()
    return _email_service

