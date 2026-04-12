# simple notifier stub (expand to Slack/Email/PagerDuty later)
import logging
logger = logging.getLogger("notifier")

def notify(playbook_id: str, event: dict, channels: list):
    # In production: send Slack/email/PagerDuty. For MVP we just log.
    logger.info("NOTIFY: playbook=%s attack_type=%s risk=%.2f channels=%s event_id=%s",
                playbook_id, event.get("attack_type"), event.get("risk_score"), channels, event.get("event_id"))
    return {"notified": True, "channels": channels}
