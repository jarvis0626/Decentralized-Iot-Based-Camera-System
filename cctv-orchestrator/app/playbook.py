import yaml
from typing import Any, Dict, List

def load_playbooks(path: str = "playbooks/basic_playbooks.yml") -> List[Dict[str, Any]]:
    with open(path, "r", encoding="utf8") as f:
        return yaml.safe_load(f)

def find_playbook_for_event(playbooks, event):
    for pb in playbooks:
        match = pb.get("match", {})
        if match.get("attack_type") == event.attack_type and event.risk_score >= match.get("min_risk", 0.0):
            return pb
    return None
