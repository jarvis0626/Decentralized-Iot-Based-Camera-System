# app/storage.py
import uuid
import json
from datetime import datetime
from sqlalchemy import Column, String, Text, DateTime, Integer, create_engine
from sqlalchemy.orm import declarative_base, sessionmaker

Base = declarative_base()

class Proposal(Base):
    __tablename__ = "proposals"
    id = Column(String, primary_key=True, default=lambda: str(uuid.uuid4()))
    event_json = Column(Text, nullable=False)
    playbook_id = Column(String, nullable=False)
    status = Column(String, default="pending")  # pending, approved, denied, executed, timed_out
    created_at = Column(DateTime, default=datetime.utcnow)

class ActionRecord(Base):
    __tablename__ = "actions"
    id = Column(String, primary_key=True, default=lambda: str(uuid.uuid4()))
    proposal_id = Column(String, nullable=False)
    action_json = Column(Text, nullable=True)  # structured JSON-like text
    status = Column(String, default="pending")   # pending, success, failed
    result = Column(Text, nullable=True)
    ip = Column(String, nullable=True)  # ip targeted (if any)
    ttl_seconds = Column(Integer, nullable=True)
    rollback_at = Column(DateTime, nullable=True)  # when rollback should happen (UTC)
    created_at = Column(DateTime, default=datetime.utcnow)

# SQLite engine in file (thread check disabled for FastAPI)
ENGINE = create_engine("sqlite:///orchestrator.db", connect_args={"check_same_thread": False})
SessionLocal = sessionmaker(bind=ENGINE)

def init_db():
    Base.metadata.create_all(ENGINE)

# convenience helpers
def record_action(session, proposal_id, action_json_obj, status="pending", result_obj=None,
                  ip=None, ttl_seconds=None, rollback_at=None):
    """
    Persist an ActionRecord. action_json_obj and result_obj will be stored as JSON text.
    session should be a SQLAlchemy session (SessionLocal()).
    """
    action = ActionRecord(
        proposal_id=proposal_id,
        action_json=json.dumps(action_json_obj, default=str),
        status=status,
        result=json.dumps(result_obj, default=str) if result_obj is not None else None,
        ip=ip,
        ttl_seconds=ttl_seconds,
        rollback_at=rollback_at,
        created_at=datetime.utcnow()
    )
    session.add(action)
    session.commit()
    session.refresh(action)
    return action

def get_active_blocks(session, now_dt):
    """
    Return ActionRecord rows for currently active blocks (status=='success' and rollback_at in future).
    """
    return session.query(ActionRecord).filter(
        ActionRecord.status == "success",
        ActionRecord.ip.isnot(None),
        ActionRecord.rollback_at.isnot(None),
        ActionRecord.rollback_at > now_dt
    ).all()
