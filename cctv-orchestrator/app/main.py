# app/main.py
from fastapi import FastAPI, BackgroundTasks, HTTPException, Query
from .models import MlEvent
from .playbook import load_playbooks, find_playbook_for_event
from .notifier import notify
from .storage import init_db, SessionLocal, Proposal
from .executor import execute_actions_from_playbook, recover_pending_rollbacks
import logging, json
from datetime import datetime
from sqlalchemy import text
from typing import Any, Dict

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("orchestrator")

app = FastAPI(title="CCTV AI Orchestrator - Step2 (approval + persistence)")

# init DB (creates orchestrator.db in project root)
init_db()

PLAYBOOKS = load_playbooks()


@app.on_event("startup")
def _on_startup():
    # recover active blocks and schedule rollbacks from DB
    logger.info("Startup: recovering pending rollbacks from DB...")
    try:
        recover_pending_rollbacks()
    except Exception as e:
        logger.exception("Startup recovery failed: %s", e)


@app.get("/health")
def health():
    return {"status": "ok"}


#
# Helper: robust wrapper for executor
#
def _executor_runner(proposal_id: str, playbook: Dict[str, Any], event: Dict[str, Any]):
    """
    Call execute_actions_from_playbook in a best-effort way to handle different possible
    signatures present in your local executor implementation.

    Tries these signatures in order:
      1) execute_actions_from_playbook(proposal_id, playbook, event=<dict>)
      2) execute_actions_from_playbook(proposal_id, playbook, gateway_ip=<...>, gateway_user=<...>, gateway_pw=<...>, event=<dict>)
      3) fallback: pass event timestamp (if executor expects timestamp)
    """
    try:
        logger.info("[EXEC_RUNNER] calling executor with event (simple keyword). proposal=%s playbook=%s event_id=%s",
                    proposal_id, playbook.get("id"), (event or {}).get("event_id"))
        # 1) call with event as keyword (preferred)
        return execute_actions_from_playbook(proposal_id, playbook, event=event)
    except TypeError:
        pass

    try:
        logger.info("[EXEC_RUNNER] trying executor signature with gateway args + event keyword")
        # 2) signature that accepts gateway creds and event as keyword
        return execute_actions_from_playbook(
            proposal_id,
            playbook,
            gateway_ip=None,
            gateway_user=None,
            gateway_pw=None,
            event=event,
        )
    except TypeError:
        pass

    try:
        # 3) signature that expects event_timestamp as last arg (fallback)
        ts = event.get("timestamp") if isinstance(event, dict) else None
        logger.info("[EXEC_RUNNER] trying fallback executor signature with event_timestamp=%s", ts)
        return execute_actions_from_playbook(
            proposal_id,
            playbook,
            gateway_ip=None,
            gateway_user=None,
            gateway_pw=None,
            event=ts,
        )
    except TypeError as e:
        # If nothing works, log and raise so FastAPI background task surfaces the error in logs
        logger.exception("Executor signature mismatch: could not call execute_actions_from_playbook: %s", e)
        raise


@app.post("/api/alerts")
async def post_alert(event: MlEvent, background_tasks: BackgroundTasks):
    # find playbook
    pb = find_playbook_for_event(PLAYBOOKS, event)
    if not pb:
        logger.info(
            "No playbook matched for event %s attack_type=%s risk=%.2f",
            event.event_id,
            event.attack_type,
            event.risk_score,
        )
        return {"status": "no_playbook"}

    # if approval required -> create proposal in DB and return proposal_id
    if pb.get("requires_approval", False):
        session = SessionLocal()
        try:
            proposal = Proposal(
                event_json=json.dumps(event.dict()),
                playbook_id=pb.get("id"),
                status="pending",
                created_at=datetime.utcnow(),
            )
            session.add(proposal)
            session.commit()
            pid = proposal.id
            logger.info("Proposal created %s for playbook %s event %s", pid, pb.get("id"), event.event_id)
            return {"status": "approval_requested", "proposal_id": pid}
        finally:
            session.close()

    # else execute immediate actions (no approval)
    # Run actions in background using the robust wrapper
    pid = "immediate-" + event.event_id

    # DEBUG: log the exact event we will send to executor
    logger.info("[API] Scheduling executor task proposal=%s playbook=%s event_id=%s src_ips=%s",
                pid, pb.get("id"), event.event_id, event.src_ips)

    # background_tasks.add_task accepts a callable + args
    # pass the event as a dict (so executor gets src_ips)
    background_tasks.add_task(_executor_runner, pid, pb, event.dict())
    return {"status": "executed", "playbook_id": pb.get("id")}


@app.post("/api/approve/{proposal_id}")
def approve_proposal(proposal_id: str, background_tasks: BackgroundTasks):
    session = SessionLocal()
    try:
        p = session.query(Proposal).filter(Proposal.id == proposal_id).first()
        if not p:
            raise HTTPException(status_code=404, detail="proposal not found")
        if p.status != "pending":
            raise HTTPException(status_code=400, detail=f"proposal not pending (status={p.status})")

        # mark approved
        p.status = "approved"
        session.add(p)
        session.commit()

        # load playbook and event from stored data
        data = json.loads(p.event_json)
        pb = next((x for x in PLAYBOOKS if x.get("id") == p.playbook_id), None)
        if not pb:
            raise HTTPException(status_code=500, detail="playbook missing")

        # run actions in background via the robust wrapper
        background_tasks.add_task(_executor_runner, proposal_id, pb, data)
        logger.info("Proposal %s approved and execution started", proposal_id)
        return {"status": "approved", "proposal_id": proposal_id}
    finally:
        session.close()


@app.post("/api/deny/{proposal_id}")
def deny_proposal(proposal_id: str):
    session = SessionLocal()
    try:
        p = session.query(Proposal).filter(Proposal.id == proposal_id).first()
        if not p:
            raise HTTPException(status_code=404, detail="proposal not found")
        if p.status != "pending":
            raise HTTPException(status_code=400, detail=f"proposal not pending (status={p.status})")
        p.status = "denied"
        session.add(p)
        session.commit()
        logger.info("Proposal %s denied", proposal_id)
        return {"status": "denied", "proposal_id": proposal_id}
    finally:
        session.close()


# ----------------------------
# Admin endpoints (actions/jobs)
# ----------------------------
@app.get("/api/admin/actions")
def list_actions(limit: int = Query(20, ge=1, le=200)):
    """
    Return latest action records in clean JSON format.
    Uses sqlalchemy.text(...) to avoid the 'Textual SQL expression ... should be explicitly declared' error.
    """
    session = SessionLocal()
    try:
        sql = text(
            "SELECT id, proposal_id, action_json, status, result, created_at "
            "FROM actions "
            "ORDER BY created_at DESC "
            "LIMIT :limit"
        )
        rows = session.execute(sql, {"limit": limit}).fetchall()

        out = []
        for r in rows:
            out.append(
                {
                    "id": r[0],
                    "proposal_id": r[1],
                    "action_json": r[2],
                    "status": r[3],
                    "result": r[4],
                    "created_at": str(r[5]),
                }
            )

        return {"count": len(out), "actions": out}
    finally:
        session.close()


@app.get("/api/admin/jobs")
def list_jobs():
    """
    Return scheduled rollback jobs from the in-process APScheduler instance (if present).
    """
    # try to find scheduler object from executor module (common pattern in your repo)
    try:
        scheduler = execute_actions_from_playbook.__globals__.get("scheduler")
    except Exception:
        scheduler = None

    jobs = []
    if scheduler:
        for job in scheduler.get_jobs():
            jobs.append(
                {
                    "id": job.id,
                    "next_run_time": str(job.next_run_time),
                    "trigger": str(job.trigger),
                }
            )
    return {"count": len(jobs), "jobs": jobs}
