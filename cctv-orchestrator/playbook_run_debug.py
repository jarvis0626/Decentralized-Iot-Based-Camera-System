# playbook_run_fixed.py
import os, time, json
from app.executor import execute_actions_from_playbook
import yaml

PB_PATH = os.path.join(os.getcwd(), "playbooks", "basic_playbooks.yml")
TARGET_PLAYBOOK_ID = "block_bruteforce"

event = {
    "event_id": "run-debug-" + str(int(time.time())),
    "timestamp": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
    "attack_type": "brute_force",
    "risk_score": 0.9,
    "confidence": 0.95,
    "src_ips": ["198.51.100.5"],
    "device": {"id": 10005, "ip": "10.0.0.5"}
}

with open(PB_PATH, "r", encoding="utf-8") as f:
    pbs = yaml.safe_load(f)

if isinstance(pbs, dict) and "playbooks" in pbs:
    playbooks = pbs["playbooks"]
elif isinstance(pbs, list):
    playbooks = pbs
else:
    raise SystemExit("Unexpected playbook format")

pb = None
for p in playbooks:
    if p.get("id") == TARGET_PLAYBOOK_ID:
        pb = p
        break

if not pb:
    print("Playbook", TARGET_PLAYBOOK_ID, "not found.")
    raise SystemExit(1)

print("About to execute playbook:", TARGET_PLAYBOOK_ID)
print("Make sure uvicorn is running in the other shell (with env vars set).")
print("GATEWAY_IP:", os.environ.get("GATEWAY_IP"))
print("GATEWAY_USER:", os.environ.get("GATEWAY_USER"))
print("GATEWAY_PKEY:", os.environ.get("GATEWAY_PKEY"))

res = execute_actions_from_playbook("debug-proposal", pb, gateway_ip=os.environ.get("GATEWAY_IP"), gateway_user=os.environ.get("GATEWAY_USER"), gateway_pw=os.environ.get("GATEWAY_PW",""), event=event)
print("Result from executor:", json.dumps(res, indent=2, default=str))
