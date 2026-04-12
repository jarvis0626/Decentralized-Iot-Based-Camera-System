# app/executor.py
import os
import json
import logging
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

from apscheduler.schedulers.background import BackgroundScheduler

from .connectors import add_ip_to_nft_set, remove_ip_from_nft_set
from .storage import SessionLocal, record_action, get_active_blocks, ActionRecord

logger = logging.getLogger("executor")

# Use UTC everywhere inside this module
UTC = timezone.utc

# Minimum delay for rollback if computed rollback is <= now
MIN_ROLLBACK_DELAY = timedelta(seconds=30)

# Scheduler: a single background scheduler instance
scheduler = BackgroundScheduler(timezone=ZoneInfo("UTC"))
scheduler.start()

def _iso_utc(dt: datetime) -> str:
    """Return ISO8601 string for a timezone-aware UTC datetime."""
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=UTC)
    return dt.astimezone(UTC).isoformat()

def compute_rollback_time(event_timestamp_str: str, ttl_seconds: int) -> datetime:
    """
    Compute rollback_time (timezone-aware UTC) from an event timestamp string and TTL in seconds.
    If event_timestamp_str is None or invalid, use now.
    """
    now = datetime.now(UTC)
    try:
        event_time = datetime.fromisoformat(event_timestamp_str) if event_timestamp_str else now
        if event_time.tzinfo is None:
            event_time = event_time.replace(tzinfo=UTC)
        event_time = event_time.astimezone(UTC)
    except Exception:
        event_time = now

    desired = event_time + timedelta(seconds=ttl_seconds)
    if desired <= now:
        scheduled = now + MIN_ROLLBACK_DELAY
    else:
        scheduled = desired

    return scheduled

def _rollback_remove_ip(gateway_ip: str, gateway_user: str, gateway_pw: str, set_name: str, ip: str, action_record_id: str = None):
    """Function executed by APScheduler to remove an IP from the set and update DB."""
    try:
        logger.info("[UNBLOCK_IP] Rollback starting for IP=%s on gateway=%s (set=%s)", ip, gateway_ip, set_name)
        success, res = remove_ip_from_nft_set(gateway_ip, gateway_user, gateway_pw, set_name, ip)
        if success:
            logger.info("[UNBLOCK_IP] Rollback removed ip %s: %s", ip, res)
            # update DB record if action_record_id provided
            if action_record_id:
                session = SessionLocal()
                try:
                    rec = session.query(ActionRecord).filter(ActionRecord.id == action_record_id).first()
                    if rec:
                        rec.status = "rolled_back"
                        rec.result = json.dumps({"rollback_result": res}, default=str)
                        session.add(rec)
                        session.commit()
                        logger.info("[UNBLOCK_IP] DB record %s updated to rolled_back", action_record_id)
                finally:
                    session.close()
        else:
            logger.warning("[UNBLOCK_IP] Rollback failed to remove ip %s: %s", ip, res)
    except Exception as e:
        logger.exception("[UNBLOCK_IP] Rollback exception for ip %s: %s", ip, e)

def schedule_rollback(proposal_id: str, event_timestamp: str, ttl_seconds: int,
                      gateway_ip: str, gateway_user: str, gateway_pw: str, set_name: str, ip: str,
                      action_record_id: str = None):
    """
    Schedule the rollback job for an IP.
    Returns (job_id, iso_time).
    """
    rollback_time = compute_rollback_time(event_timestamp, ttl_seconds)
    iso_time = _iso_utc(rollback_time)
    job_id = f"rollback-{proposal_id}-{ip.replace('.', '-')}"
    logger.info("Scheduling rollback job %s for ip %s at %s (UTC)", job_id, ip, iso_time)

    try:
        existing = scheduler.get_job(job_id)
        if existing:
            scheduler.remove_job(job_id)
            logger.info("Removed existing rollback job %s before scheduling new one", job_id)
    except Exception:
        pass

    scheduler.add_job(
        _rollback_remove_ip,
        trigger="date",
        run_date=rollback_time,
        args=[gateway_ip, gateway_user, gateway_pw, set_name, ip, action_record_id],
        id=job_id,
        replace_existing=True,
        misfire_grace_time=60
    )
    return job_id, iso_time

def execute_actions_from_playbook(proposal_id: str, playbook: dict,
                                  gateway_ip: str = None,
                                  gateway_user: str = None,
                                  gateway_pw: str = None,
                                  event: dict = None):
    """
    Execute actions described by playbook and persist results to DB.
    """
    gateway_ip  = gateway_ip or os.environ.get("GATEWAY_IP", "127.0.0.1")
    gateway_user = gateway_user or os.environ.get("GATEWAY_USER", "kate")
    gateway_pw   = gateway_pw or os.environ.get("GATEWAY_PW", "")
    set_name     = os.environ.get("NFT_SET_NAME", "blacklist")

    src_ips = (event or {}).get("src_ips", [])
    event_timestamp = (event or {}).get("timestamp", None)
    session = SessionLocal()
    results = []

    try:
        # log which playbook is being executed (helpful to trace decision)
        try:
            playbook_id = playbook.get("id")
        except Exception:
            playbook_id = "<unknown>"
        logger.info("[PLAYBOOK] Executing playbook id=%s for proposal=%s event_id=%s", playbook_id, proposal_id, (event or {}).get("event_id"))

        for action in playbook.get("actions", []):
            atype = action.get("type")

            # NOTIFY
            if atype == "notify":
                channels = action.get("params", {}).get("channels", [])
                logger.info("NOTIFY: channels=%s event_id=%s", channels, (event or {}).get("event_id"))
                # persist notify action
                action_obj = {
                    "proposal_id": proposal_id,
                    "playbook_id": playbook.get("id"),
                    "event_id": (event or {}).get("event_id"),
                    "event": event,
                    "action": {"type": "notify", "params": {"channels": channels}}
                }
                rec = record_action(session, proposal_id, action_obj, status="success",
                                    result_obj={"notified": True, "channels": channels})
                results.append({"action": "notify", "ok": True, "record_id": rec.id})
                continue

            # BLOCK MULTIPLE IPS
            if atype in ("block_ips", "block_ip"):
                params = action.get("params", {})
                # support both naming TTL keys to keep compatibility
                ttl = int(params.get("ttl_seconds", params.get("duration_seconds", 3600)))
                max_ips = int(params.get("max_ips", len(src_ips))) if atype == "block_ips" else 1
                to_block = src_ips[:max_ips] or ([params.get("ip")] if params.get("ip") else [])

                for ip in to_block:
                    # log before attempting to SSH/add the ip
                    logger.info("[BLOCK_IP] Executing block for IP=%s on gateway=%s (set=%s) ttl=%s", ip, gateway_ip, set_name, ttl)

                    ok, res = add_ip_to_nft_set(gateway_ip, gateway_user, gateway_pw, set_name, ip)
                    action_obj = {
                        "proposal_id": proposal_id,
                        "playbook_id": playbook.get("id"),
                        "event_id": (event or {}).get("event_id"),
                        "event": event,
                        "action": {"type": "block_ip", "params": {"ttl_seconds": ttl, "set_name": set_name}},
                    }

                    if ok:
                        # compute rollback time and persist
                        rollback_time = compute_rollback_time(event_timestamp, ttl)
                        rec = record_action(session, proposal_id, action_obj, status="success",
                                            result_obj={"ip": ip, "ok": True, "detail": res},
                                            ip=ip, ttl_seconds=ttl, rollback_at=rollback_time)
                        # schedule rollback job (pass action record id so rollback can update DB)
                        job_id, iso_time = schedule_rollback(proposal_id, event_timestamp, ttl,
                                                             gateway_ip, gateway_user, gateway_pw, set_name, ip,
                                                             action_record_id=rec.id)
                        logger.info("[BLOCK_IP] Rollback scheduled for %s at %s (job=%s)", ip, iso_time, job_id)
                        logger.info("[BLOCK_IP] Successfully blocked %s on gateway=%s | result=%s", ip, gateway_ip, res)
                        results.append({"action": "block_ip", "ip": ip, "ok": True, "record_id": rec.id})
                    else:
                        # persist failure
                        rec = record_action(session, proposal_id, action_obj, status="failed",
                                            result_obj={"ip": ip, "ok": False, "detail": str(res)},
                                            ip=ip, ttl_seconds=ttl, rollback_at=None)
                        logger.error("[BLOCK_IP] FAILED to block %s on gateway=%s | error=%s", ip, gateway_ip, res)
                        results.append({"action": "block_ip", "ip": ip, "ok": False, "record_id": rec.id, "detail": str(res)})
                continue

            # UNKNOWN ACTION
            action_obj = {
                "proposal_id": proposal_id,
                "playbook_id": playbook.get("id"),
                "event_id": (event or {}).get("event_id"),
                "event": event,
                "action": {"type": atype}
            }
            rec = record_action(session, proposal_id, action_obj, status="failed", result_obj={"error": "unknown action type"})
            results.append({"action": atype, "ok": False, "record_id": rec.id})

        return results
    finally:
        session.close()

def recover_pending_rollbacks(gateway_ip: str = None, gateway_user: str = None, gateway_pw: str = None, set_name: str = None):
    """
    On startup: re-apply active blocks and reschedule rollback jobs from DB.
    Should be called once during application startup.
    """
    gateway_ip  = gateway_ip or os.environ.get("GATEWAY_IP", "127.0.0.1")
    gateway_user = gateway_user or os.environ.get("GATEWAY_USER", "kate")
    gateway_pw   = gateway_pw or os.environ.get("GATEWAY_PW", "")
    set_name     = set_name or os.environ.get("NFT_SET_NAME", "blacklist")

    session = SessionLocal()
    try:
        now = datetime.now(UTC)
        rows = get_active_blocks(session, now)
        logger.info("Recover: %d active block(s) found in DB", len(rows))
        for rec in rows:
            ip = rec.ip
            if not ip:
                continue
            # attempt to ensure ip present in set (idempotent)
            try:
                logger.info("[RECOVER] Re-applying ip=%s to gateway=%s (set=%s)", ip, gateway_ip, set_name)
                ok, res = add_ip_to_nft_set(gateway_ip, gateway_user, gateway_pw, set_name, ip)
                logger.info("[RECOVER] re-applied ip=%s ok=%s res=%s", ip, ok, res)
            except Exception as e:
                logger.exception("[RECOVER] failed to re-apply ip %s: %s", ip, e)

            # schedule rollback using stored rollback_at if present, else compute from ttl
            ttl = rec.ttl_seconds or 3600
            event_ts = (rec.created_at.isoformat() if rec.created_at else None)
            schedule_rollback(rec.proposal_id, event_ts, ttl,
                              gateway_ip, gateway_user, gateway_pw, set_name, ip,
                              action_record_id=rec.id)
    finally:
        session.close()
