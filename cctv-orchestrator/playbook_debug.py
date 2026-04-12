# playbook_debug_fixed.py
import os, yaml, json, sys

PB_PATH = os.path.join(os.getcwd(), "playbooks", "basic_playbooks.yml")

event = {
    "event_id": "debug-event-0001",
    "timestamp": "2025-11-21T00:00:00Z",
    "attack_type": "brute_force",
    "risk_score": 0.9,
    "confidence": 0.95,
    "src_ips": ["198.51.100.5"],
    "device": {"id": 10005, "ip": "10.0.0.5"}
}

print("Loading playbooks from", PB_PATH)
with open(PB_PATH, "r", encoding="utf-8") as f:
    pbs = yaml.safe_load(f)

# pbs may be a list of playbooks or a dict with key "playbooks"
if isinstance(pbs, dict) and "playbooks" in pbs:
    playbooks = pbs["playbooks"]
elif isinstance(pbs, list):
    playbooks = pbs
else:
    print("Unexpected playbooks format:", type(pbs))
    sys.exit(1)

print("\nAvailable playbook ids:")
for p in playbooks:
    print(" -", p.get("id"))

# naive match: pick id or match by attack_type
match = None
for p in playbooks:
    if p.get("id") == "block_bruteforce":
        match = p
        break
    cond = p.get("match", {})
    if cond.get("attack_type") == event["attack_type"]:
        match = p
        break

print("\nEvent:", json.dumps(event, indent=2))
if not match:
    print("\nNo playbook matched.")
    sys.exit(1)

print("\nMatched playbook id:", match.get("id"))
print("Playbook actions:")
for a in match.get("actions", []):
    print(" - type:", a.get("type"), "params:", a.get("params") or {k:v for k,v in a.items() if k!='type'})
has_block = any(a.get("type") in ("block_ip", "block_ips") for a in match.get("actions", []))
print("\nPlaybook contains block action?:", has_block)
