# e2e_test.py
import os, time, uuid, sqlite3, json
from datetime import datetime
from app import connectors
import requests

API_URL = "http://127.0.0.1:8001/api/alerts"
DB_PATH = os.path.join(os.getcwd(), "orchestrator.db")

GATEWAY_IP = os.environ.get("GATEWAY_IP", "127.0.0.1")
GATEWAY_USER = os.environ.get("GATEWAY_USER", "kate")
GATEWAY_PW = os.environ.get("GATEWAY_PW", "")
SSH_PORT = int(os.environ.get("GATEWAY_SSH_PORT", "2222"))
SET_NAME = os.environ.get("NFT_SET_NAME", "blacklist")

TEST_IP = "198.51.100.5"

def post_alert():
    event = {
        "event_id": str(uuid.uuid4()),
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": "brute_force",
        "risk_score": 0.9,
        "confidence": 0.95,
        "src_ips": [TEST_IP],
        "device": {"id": 10005, "ip": "10.0.0.5"}
    }
    print("\n=== Posting alert ===")
    r = requests.post(API_URL, json=event)
    print("Status:", r.status_code, r.text)
    return event["event_id"]

def wait_for_db_event(event_id):
    print("\n=== Checking DB for action ===")
    conn = sqlite3.connect(DB_PATH)
    cur = conn.cursor()

    for _ in range(10):
        cur.execute("SELECT id, status, action_json, result FROM actions ORDER BY created_at DESC LIMIT 10")
        rows = cur.fetchall()
        for r in rows:
            if event_id in str(r[2]):
                print("Found DB action row:", r)
                conn.close()
                return True
        time.sleep(1)

    conn.close()
    print("Not found in DB")
    return False

def wait_for_gateway_block():
    print("\n=== Checking gateway firewall ===")
    for _ in range(10):
        ok, out = connectors.add_ip_to_nft_set(GATEWAY_IP, GATEWAY_USER, GATEWAY_PW, SET_NAME, TEST_IP)
        if ok:
            print("IP is present in nftables.")
            print(out)
            return True
        time.sleep(1)
    print("IP not found in nftables after timeout.")
    return False

def run_e2e():
    event_id = post_alert()
    if not wait_for_db_event(event_id):
        print("E2E FAILED: Action not found in DB")
        return
    print("DB OK")
    print("Now check gateway manually (Git Bash):")
    print(f"ssh -i ~/.ssh/dics_id_ed25519 -p {SSH_PORT} kate@{GATEWAY_IP} 'sudo nft list set inet filter blacklist'")

if __name__ == "__main__":
    run_e2e()
