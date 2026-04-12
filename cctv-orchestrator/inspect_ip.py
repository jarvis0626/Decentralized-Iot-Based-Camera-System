import sqlite3, os, json, textwrap
DB = os.path.join(os.getcwd(), "orchestrator.db")
if not os.path.exists(DB):
    print("DB not found at", DB); raise SystemExit(1)

conn = sqlite3.connect(DB)
cur = conn.cursor()

ip = "198.51.100.5"
q = "SELECT id, created_at, status, action_json, result FROM actions WHERE action_json LIKE ? OR result LIKE ? ORDER BY created_at DESC"
rows = cur.execute(q, ('%'+ip+'%', '%'+ip+'%')).fetchall()
if not rows:
    print("No actions mentioning", ip)
else:
    for r in rows:
        print("-" * 60)
        print("id:", r[0], "created_at:", r[1], "status:", r[2])
        try:
            print("action_json:\n", json.dumps(json.loads(r[3]), indent=2))
        except Exception:
            print("action_json_raw:", r[3])
        try:
            print("result:\n", json.dumps(json.loads(r[4]) if r[4] else None, indent=2))
        except Exception:
            print("result_raw:", r[4])
conn.close()
