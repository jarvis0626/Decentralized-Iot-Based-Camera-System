# model_predict.py
import joblib
import numpy as np
import pandas as pd
from pathlib import Path
import re
from typing import Dict, List, Any

# --------------------------------------------------------------
# CONFIG
# --------------------------------------------------------------
MODEL = "models/lgb_malware_multiclass.pkl"
FEATS = "models/lgb_features_multiclass.pkl"
LABEL_ENCODER = "models/label_encoder_multiclass.pkl"
CAT_MAP = "models/cat_mappings_multiclass.pkl"

# Thresholds
THRESH_ATTACK = 0.80      # minimum probability to accept an attack label
THRESH_HIGH_CONF = 0.80    # high-confidence accept
DEBUG = False              # include raw vectors for debugging

# --------------------------------------------------------------
# LOAD ARTIFACTS
# --------------------------------------------------------------
for p in (MODEL, FEATS, LABEL_ENCODER, CAT_MAP):
    if not Path(p).exists():
        raise FileNotFoundError(f"Missing required file: {p}")

_model = joblib.load(MODEL)
_features = joblib.load(FEATS)
_label_encoder = joblib.load(LABEL_ENCODER)
_cat_maps = joblib.load(CAT_MAP)

# --------------------------------------------------------------
# HELPERS
# --------------------------------------------------------------
def apply_cat_mappings(df: pd.DataFrame, cat_maps: dict) -> pd.DataFrame:
    df = df.copy()
    for c, mp in cat_maps.items():
        if c not in df.columns:
            df[c] = 0
        else:
            df[c] = df[c].fillna("Unknown").astype(str).map(mp).fillna(0).astype(int)
    return df

def ensure_numeric(X: pd.DataFrame) -> pd.DataFrame:
    X = X.copy()
    for col in X.columns:
        if X[col].dtype == object:
            vals = pd.to_numeric(X[col], errors="coerce")
            if vals.notna().sum() > 0:
                X[col] = vals.fillna(0)
            else:
                codes, _ = pd.factorize(X[col].astype(str))
                X[col] = codes
        elif X[col].dtype == bool:
            X[col] = X[col].astype(int)
    return X.fillna(0.0).astype(float)

# Label regex
DDOS_RE = re.compile(r"ddos|flood|syn|icmp|slowloris|smurf|spoof", re.I)
CC_RE = re.compile(r"c&c|c2|command.*control|heartbeat|botnet|rat|backdoor", re.I)
PORTSCAN_RE = re.compile(r"portscan|scan|horizontal[-_ ]?port[-_ ]?scan", re.I)

def map_label(lbl: str) -> str:
    if not lbl or lbl.lower() in ("benign", "unknown", "", "none"):
        return "Benign"

    s = lbl.lower()

    if re.search(PORTSCAN_RE, s):
        return "PortScan"

    if re.search(DDOS_RE, s):
        return "DDOS"

    if re.search(CC_RE, s):
        return "C&C"

    if "attack" in s or "okiru" in s or "exploit" in s or "worm" in s:
        return "botnet"

    return "Benign"  # fallback

def predict_proba_safe(X: pd.DataFrame) -> np.ndarray:
    if hasattr(_model, "predict_proba"):
        out = _model.predict_proba(X)
        return np.asarray(out)

    preds = np.asarray(_model.predict(X))

    if preds.ndim == 2:
        return preds

    # binary → convert to 2-col probability
    if preds.ndim == 1 and preds.max() <= 1:
        return np.vstack([1 - preds, preds]).T

    # class indices → one-hot
    n_classes = int(preds.max()) + 1
    onehot = np.zeros((preds.size, n_classes))
    for i, v in enumerate(preds.astype(int)):
        if 0 <= v < n_classes:
            onehot[i, v] = 1
    return onehot

def get_class_names():
    try:
        return list(_label_encoder.classes_)
    except:
        return [f"class_{i}" for i in range(50)]

# --------------------------------------------------------------
# MAIN
# --------------------------------------------------------------
def run_model(df: pd.DataFrame):
    df = df.copy()

    # ensure features
    df = apply_cat_mappings(df, _cat_maps)
    for f in _features:
        if f not in df.columns:
            df[f] = 0

    X = ensure_numeric(df[_features])
    probs = predict_proba_safe(X)

    class_names = get_class_names()
    if len(class_names) != probs.shape[1]:
        class_names = [f"class_{i}" for i in range(probs.shape[1])]

    results = []

    for i in range(len(df)):
        p = probs[i].astype(float)
        p = np.maximum(p, 0)
        total = p.sum()
        if total == 0:
            p = np.ones_like(p) / len(p)
        else:
            p /= total

        idx = int(np.argmax(p))
        top_label = class_names[idx]
        top_prob = float(p[idx])

        # map detailed → simple
        mapped = map_label(top_label)

        # ------------------------------
        # THRESHOLDS (NO SUSPICIOUS)
        # ------------------------------
        if top_prob >= THRESH_HIGH_CONF:
            final = mapped
        elif top_prob >= THRESH_ATTACK:
            final = mapped
        else:
            final = "Benign"

        # prepare output
        sorted_idx = np.argsort(p)[::-1]
        top_probs = {class_names[j]: float(p[j]) for j in sorted_idx[:5]}

        out = {
            "flow": i,
            "label": final,
            "prob": round(top_prob, 4),
            "top_probs": {k: round(v, 4) for k, v in top_probs.items()}
        }

        if DEBUG:
            out["_debug"] = {
                "raw_label": top_label,
                "raw_prob": top_prob,
                "mapped": mapped,
                "vector": p.tolist(),
            }

        results.append(out)

    return results

if __name__ == "__main__":
    print("Loaded OK. Feature count:", len(_features))
    d = pd.DataFrame([{f: 0 for f in _features}])
    print(run_model(d))
