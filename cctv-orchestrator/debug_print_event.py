# debug_print_event.py
import requests, json

API = "http://127.0.0.1:8001/api/alerts"
event = {
  "event_id": "debug-api-" + __import__("uuid").uuid4().hex[:8],
  "timestamp": __import__("datetime").datetime.now().isoformat(),
  "attack_type": "brute_force",
  "risk_score": 0.90,
  "confidence": 0.95,
  "src_ips": ["198.51.100.5"],
  "device": {"id": 10005, "ip": "10.0.0.5"}
}
print("Posting event:", json.dumps(event, indent=2))
r = requests.post(API, json=event, timeout=10)
print("Status:", r.status_code, r.text)
