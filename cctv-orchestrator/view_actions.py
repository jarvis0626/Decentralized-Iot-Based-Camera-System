import sqlite3, json, datetime

DB = "orchestrator.db"

def to_serial(x):
    if isinstance(x, bytes):
        return x.decode("utf-8", errors="ignore")
    if isinstance(x, (datetime.datetime,)):
        return x.isoformat()
    return x

conn = sqlite3.connect(DB)
conn.row_factory = sqlite3.Row
c = conn.cursor()

rows = c.execute(
    "SELECT id, proposal_id, action_json, status, result, created_at FROM actions ORDER BY created_at DESC LIMIT 20"
).fetchall()

out = []
for r in rows:
    action_json = r["action_json"]
    result = r["result"]

    try:
        parsed_action = json.loads(action_json) if isinstance(action_json, str) else action_json
    except Exception:
        parsed_action = action_json

    try:
        parsed_result = json.loads(result) if isinstance(result, str) else result
    except Exception:
        parsed_result = result

    out.append({
        "id": r["id"],
        "proposal_id": r["proposal_id"],
        "action_json": parsed_action,
        "status": r["status"],
        "result": parsed_result,
        "created_at": str(r["created_at"])
    })

print(json.dumps({"count": len(out), "actions": out}, indent=2, ensure_ascii=False))
conn.close()
