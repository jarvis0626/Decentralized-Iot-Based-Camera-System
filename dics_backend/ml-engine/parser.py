# parser.py
import pandas as pd
import re
import numpy as np

def parse_zeek_conn(conn_path):
    columns = []
    data_rows = []

    with open(conn_path, "r") as f:
        for line in f:
            if line.startswith("#fields"):
                columns = line.strip().split()[1:]
            elif not line.startswith("#"):
                row = line.strip().split("\t")
                
                # fix broken last field ("-   Benign   -")
                if len(row) > len(columns):
                    last = row[-1]
                    parts = re.split(r"\s{3,}| {3,}", last)
                    if len(parts) == 3:
                        row = row[:-1] + parts
                
                data_rows.append(row)

    df = pd.DataFrame(data_rows, columns=columns)

    # Cleanup
    df = df.fillna("0").replace("-", "0").replace("(empty)", "0")

    # Convert numeric fields
    numeric_cols = [
        "ts","duration","orig_bytes","resp_bytes","missed_bytes",
        "orig_pkts","orig_ip_bytes","resp_pkts","resp_ip_bytes",
        "id.orig_p","id.resp_p"
    ]

    for col in numeric_cols:
        if col in df.columns:
            df[col] = pd.to_numeric(df[col], errors="coerce").fillna(0)

    # Derived features
    df["bytes_ratio"] = (df["orig_bytes"] + 1) / (df["resp_bytes"] + 1)
    df["pkt_ratio"]   = (df["orig_pkts"] + 1) / (df["resp_pkts"] + 1)

    # Time-based features
    df["ts"] = df["ts"].astype(float)
    df["hour"] = ((df["ts"] % 86400) / 3600).astype(int)
    df["hour_sin"] = np.sin(2*np.pi*df["hour"]/24)
    df["hour_cos"] = np.cos(2*np.pi*df["hour"]/24)

    df.drop(columns=["hour"], inplace=True)

    return df
