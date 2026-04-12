'''
import sqlite3, os, json, datetime, sys

DB_PATH = os.path.join(os.getcwd(), "orchestrator.db")
if not os.path.exists(DB_PATH):
    print("No DB found at", DB_PATH)
    sys.exit(1)

def pretty(obj):
    try:
        return json.dumps(obj, indent=2, default=str)
    except Exception:
        return str(obj)

conn = sqlite3.connect(DB_PATH)
cur = conn.cursor()

print("DB:", DB_PATH)
print()

# 1) Last 50 actions
print("=== Last 50 actions ===")
for row in cur.execute("SELECT id, created_at, status, action_json, result_json FROM actions ORDER BY created_at DESC LIMIT 50"):
    print("----")
    print("id:", row[0], "created_at:", row[1], "status:", row[2])
    try:
        aj = json.loads(row[3])
        print("action_json:")
        print(pretty(aj))
    except Exception:
        print("action_json_raw:", row[3])
    try:
        rj = json.loads(row[4]) if row[4] else None
        print("result_json:")
        print(pretty(rj))
    except Exception:
        print("result_json_raw:", row[4])
print()

# 2) All actions mentioning specific IP 198.51.100.5
search_ip = "198.51.100.5"
print(f"=== Actions mentioning {search_ip} ===")
q = "SELECT id, created_at, status, action_json, result_json FROM actions WHERE action_json LIKE ? ORDER BY created_at DESC"
for row in cur.execute(q, ('%' + search_ip + '%',)):
    print("----")
    print("id:", row[0], "created_at:", row[1], "status:", row[2])
    try:
        aj = json.loads(row[3])
        print("action_json:")
        print(pretty(aj))
    except Exception:
        print("action_json_raw:", row[3])
    try:
        rj = json.loads(row[4]) if row[4] else None
        print("result_json:")
        print(pretty(rj))
    except Exception:
        print("result_json_raw:", row[4])
print()

# 3) Active block count: success rows where rollback_at > now()
print("=== Active blocks (status=success and rollback_at in future) ===")
now = datetime.datetime.utcnow().isoformat()
try:
    for row in cur.execute("SELECT id, created_at, status, action_json FROM actions WHERE status='success' ORDER BY created_at DESC"):
        try:
            aj = json.loads(row[3])
        except Exception:
            continue
        # look for rollback_at in action/result (common places)
        rollback = aj.get('rollback_at') or aj.get('ttl_seconds') or aj.get('rollback')
        print("id:", row[0], "created_at:", row[1], "rollback:", rollback)
except Exception as e:
    print("Error while scanning active blocks:", e)

conn.close()
'''

# db_inspect.py
import sqlite3, os, json

DB = os.path.join(os.getcwd(), "orchestrator.db")

def pretty(obj):
    try:
        return json.dumps(obj, indent=2, default=str)
    except:
        return str(obj)

if not os.path.exists(DB):
    print("DB not found:", DB)
    raise SystemExit()

conn = sqlite3.connect(DB)
cur = conn.cursor()

print("\n=== Last 20 action rows ===")
for row in cur.execute("SELECT id, created_at, status, action_json, result FROM actions ORDER BY created_at DESC LIMIT 20"):
    print("\n----")
    print("ID:", row[0], "Created:", row[1], "Status:", row[2])
    try:
        print("Action:", pretty(json.loads(row[3])))
    except:
        print("Action RAW:", row[3])
    try:
        print("Result:", pretty(json.loads(row[4])))
    except:
        print("Result RAW:", row[4])

conn.close()
