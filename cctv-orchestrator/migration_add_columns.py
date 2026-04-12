import sqlite3

DB = "orchestrator.db"

conn = sqlite3.connect(DB)
c = conn.cursor()

print("Running migration...")

# Add missing columns if they do not exist
columns = {
    "ip": "TEXT",
    "ttl_seconds": "INTEGER",
    "rollback_at": "TEXT"
}

for col, coltype in columns.items():
    try:
        c.execute(f"ALTER TABLE actions ADD COLUMN {col} {coltype};")
        print(f"Added column: {col}")
    except Exception as e:
        # Column probably already exists
        print(f"Skipping {col}: {e}")

conn.commit()
conn.close()

print("Migration completed.")
