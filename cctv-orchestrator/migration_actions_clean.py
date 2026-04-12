import json
import sqlite3
import re

DB = "orchestrator.db"

def try_parse(s):
    if not isinstance(s, str):
        return s
    t = s.strip()
    # 1) JSON
    try:
        return json.loads(t)
    except:
        pass
    # 2) python dict
    try:
        t2 = t.replace("'", '"')
        return json.loads(t2)
    except:
        pass
    # 3) PowerShell @{key=value; ...}
    if t.startswith("@{") and t.endswith("}"):
        inner = t[2:-1].strip()
        out = {}
        for part in inner.split(";"):
            if "=" in part:
                k, v = part.split("=", 1)
                out[k.strip()] = v.strip()
        return out
    # fallback
    return {"raw": s}

conn = sqlite3.connect(DB)
c = conn.cursor()

rows = c.execute("SELECT id, action_json, result FROM actions").fetchall()

for rid, js, res in rows:
    new_js = json.dumps(try_parse(js))
    new_res = json.dumps(try_parse(res))
    c.execute("UPDATE actions SET action_json=?, result=? WHERE id=?", (new_js, new_res, rid))

conn.commit()
conn.close()

print("Migration complete.")

