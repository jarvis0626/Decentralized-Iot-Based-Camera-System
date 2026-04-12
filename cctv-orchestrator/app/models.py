from pydantic import BaseModel
from typing import List, Dict, Any, Optional

class DeviceModel(BaseModel):
    id: int
    ip: Optional[str] = None
    mac: Optional[str] = None
    vendor: Optional[str] = None
    model: Optional[str] = None

class MlEvent(BaseModel):
    event_id: str
    timestamp: str
    device: DeviceModel
    attack_type: str
    evidence: Dict[str, Any] = {}
    src_ips: List[str] = []
    risk_score: float
    confidence: float
