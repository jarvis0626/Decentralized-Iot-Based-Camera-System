# DICS ML Engine

**Decentralized IoT CCTV Security - Machine Learning Engine**

A FastAPI-based ML service for real-time network traffic analysis, threat detection, and CCTV vulnerability assessment.

---

## 📚 Table of Contents

1. [Overview](#-overview)
2. [Architecture](#-architecture)
3. [Network Traffic Classifier (LightGBM)](#-network-traffic-classifier-lightgbm)
4. [Training Pipeline Deep Dive](#-training-pipeline-deep-dive)
5. [Feature Engineering](#-feature-engineering)
6. [PCAP Analysis Pipeline](#-pcap-analysis-pipeline)
7. [Zeek Network Monitor](#-zeek-network-monitor)
8. [Continuous RTSP Monitoring](#-continuous-rtsp-monitoring)
9. [Suricata IDS Integration](#️-suricata-ids-integration)
10. [Fusion Engine](#-fusion-engine)
11. [CCTV Vulnerability Predictor](#-cctv-vulnerability-predictor)
12. [API Reference](#-api-reference)
13. [Deployment](#-deployment)

---

## 🎯 Overview

| Module | Description |
|--------|-------------|
| **Traffic Analysis** | Real-time PCAP/Zeek log analysis for malware & threat detection |
| **Continuous Monitoring** | Live RTSP stream capture with automated threat classification |
| **Vulnerability Mapping** | CCTV device vulnerability prediction using manufacturer/model data |

**Key Technologies:**
- **LightGBM** — Gradient boosting for flow classification
- **Zeek** — Network traffic analyzer (generates conn.log)
- **Suricata** — Signature-based IDS (45K+ rules)
- **Scapy/Npcap** — Packet capture on Windows
- **FastAPI** — Async Python API framework
- **Random Forest + Gradient Boosting** — Vulnerability prediction

---

## 🏗️ Architecture

### High-Level System Design

```
┌─────────────────────────────────────────────────────────────────────────┐
│                           DICS ML ENGINE                                │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌─────────────────┐   ┌─────────────────┐   ┌─────────────────────┐   │
│  │   PCAP UPLOAD   │   │  RTSP CAPTURE   │   │ VULNERABILITY SCAN  │   │
│  │   /analyze/*    │   │  /monitor/*     │   │  /vulnerability/*   │   │
│  └────────┬────────┘   └────────┬────────┘   └──────────┬──────────┘   │
│           │                     │                        │              │
│           ▼                     ▼                        ▼              │
│  ┌─────────────────────────────────────────┐   ┌────────────────────┐  │
│  │         NETWORK ANALYSIS PIPELINE       │   │  VULN PREDICTOR    │  │
│  │                                         │   │                    │  │
│  │  ┌─────────┐  ┌────────┐  ┌──────────┐ │   │  ┌──────────────┐  │  │
│  │  │  ZEEK   │──│ PARSER │──│ LightGBM │ │   │  │RandomForest  │  │  │
│  │  │ conn.log│  │        │  │   Model  │ │   │  │+ GradBoost   │  │  │
│  │  └─────────┘  └────────┘  └──────────┘ │   │  └──────────────┘  │  │
│  │       │                        │        │   │         │         │  │
│  │       ▼                        ▼        │   │         ▼         │  │
│  │  ┌─────────┐           ┌──────────────┐│   │  ┌──────────────┐  │  │
│  │  │SURICATA │           │    FUSION    ││   │  │  CVE + Risk  │  │  │
│  │  │eve.json │──────────▶│    ENGINE    ││   │  │  Assessment  │  │  │
│  │  └─────────┘           └──────────────┘│   │  └──────────────┘  │  │
│  │                                        │   │                    │  │
│  └────────────────────────────────────────┘   └────────────────────┘  │
│                        │                               │               │
│                        ▼                               ▼               │
│              ┌─────────────────────────────────────────────┐          │
│              │              JSON RESPONSE                   │          │
│              │  Threats, Confidence, Alerts, CVEs, Risk     │          │
│              └─────────────────────────────────────────────┘          │
└─────────────────────────────────────────────────────────────────────────┘
```

### Data Flow

```
PCAP File → Zeek → conn.log → Parser → Features → LightGBM → Predictions
     │                                                              │
     └──────────→ Suricata → eve.json → Alerts ─────────────────────┤
                                                                    │
                                                                    ▼
                                                            FUSION ENGINE
                                                                    │
                                                                    ▼
                                                         Final Classification
                                                    (Label, Confidence, Source)
```

---

## 🧠 Network Traffic Classifier (LightGBM)

### What is LightGBM?

**LightGBM** (Light Gradient Boosting Machine) is a high-performance gradient boosting framework that:
- Uses **histogram-based learning** for faster training
- Grows trees **leaf-wise** (best-first) instead of level-wise
- Handles **categorical features** natively
- Scales to millions of samples with low memory

### Why LightGBM for Network Traffic?

| Feature | Benefit |
|---------|---------|
| Fast inference (~0.5ms/flow) | Real-time detection |
| Handles class imbalance | Rare attacks still detected |
| Feature importance | Explainable predictions |
| Native categorical support | No one-hot encoding needed |
| Low memory footprint | Runs on edge devices |

### Model Artifacts

| Artifact | File | Description |
|----------|------|-------------|
| Model | `models/lgb_malware_multiclass.pkl` | Trained LightGBM booster |
| Features | `models/lgb_features_multiclass.pkl` | List of 18 feature names |
| Label Encoder | `models/label_encoder_multiclass.pkl` | Maps class indices ↔ names |
| Category Maps | `models/cat_mappings_multiclass.pkl` | Categorical → integer encoding |

### Threat Classes

The model classifies flows into these categories:

| Class | Description | Example Signatures |
|-------|-------------|-------------------|
| **Benign** | Normal traffic | HTTP requests, DNS queries |
| **C&C** | Command & Control | Mirai beacons, RAT heartbeats |
| **DDoS** | Denial of Service | SYN floods, amplification |
| **PortScan** | Reconnaissance | Horizontal/vertical scans |
| **Malware** | Generic malware | File downloads, exploits |
| **Botnet** | Bot activity | Okiru, Gafgyt, Hajime |

### Prediction Thresholds

```python
THRESH_ATTACK = 0.80      # Minimum probability to classify as attack
THRESH_HIGH_CONF = 0.80   # High-confidence threshold
```

**Decision Logic:**
1. If `top_probability >= 0.80` → Use predicted class
2. If `top_probability < 0.80` → Default to "Benign"

This conservative approach **minimizes false positives** — we'd rather miss an attack than falsely alert on legitimate traffic.

### Inference Code

```python
# model_predict.py - Simplified flow

def run_model(df: pd.DataFrame):
    # 1. Apply categorical mappings
    df = apply_cat_mappings(df, _cat_maps)
    
    # 2. Ensure all features exist
    for f in _features:
        if f not in df.columns:
            df[f] = 0
    
    # 3. Get probabilities
    X = ensure_numeric(df[_features])
    probs = _model.predict(X)  # Shape: (n_flows, n_classes)
    
    # 4. Map to threat labels
    results = []
    for i, p in enumerate(probs):
        idx = np.argmax(p)
        top_label = class_names[idx]
        top_prob = p[idx]
        
        # Apply threshold
        if top_prob >= THRESH_ATTACK:
            final = map_label(top_label)  # "C&C-Mirai" → "C&C"
        else:
            final = "Benign"
        
        results.append({
            "flow": i,
            "label": final,
            "prob": top_prob,
            "top_probs": {class_names[j]: p[j] for j in sorted_idx[:5]}
        })
    
    return results
```

---

## 🔧 Training Pipeline Deep Dive

### Training Script: `train_from_split.py`

This script trains the LightGBM model from pre-split CSV datasets.

### Command

```bash
python train_from_split.py \
  --split_dir "D:/Hackathon_Dataset/processed_csv/split" \
  --out_dir "D:/SIH_Hackathon_Model/models" \
  --max_per_class 200000 \
  --min_per_class 500 \
  --test_sample_limit 200000 \
  --random_state 42 \
  --use_gpu  # Optional: use GPU acceleration
```

### Parameters Explained

| Parameter | Default | Description |
|-----------|---------|-------------|
| `--split_dir` | Required | Directory with train/test CSV files |
| `--out_dir` | Required | Where to save model artifacts |
| `--max_per_class` | 200,000 | Maximum samples per attack family |
| `--min_per_class` | 500 | Minimum samples (oversample if less) |
| `--test_sample_limit` | 200,000 | Cap test set size for evaluation |
| `--random_state` | 42 | Reproducibility seed |
| `--use_gpu` | False | Use GPU for training |

### Training Pipeline Steps

```
┌─────────────────────────────────────────────────────────────────┐
│ STEP 1: Collect CSV Paths                                       │
│ ─────────────────────────                                       │
│ • Look for split_dir/train/*.csv and split_dir/test/*.csv      │
│ • Or files containing "train"/"test" in name                   │
└───────────────────────────────────┬─────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────┐
│ STEP 2: Stream & Sample Training Data                           │
│ ───────────────────────────────────                             │
│ • Read CSVs in chunks (20,000 rows)                             │
│ • Map detailed labels → attack families                         │
│ • Sample up to max_per_class per family                         │
│ • Oversample small classes to min_per_class                     │
└───────────────────────────────────┬─────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────┐
│ STEP 3: Feature Engineering                                     │
│ ─────────────────────────                                       │
│ • Numeric coercion (duration, bytes, packets)                   │
│ • Derived ratios (bytes_ratio, pkt_ratio)                       │
│ • Cyclical time encoding (hour_sin, hour_cos)                   │
│ • Categorical encoding (proto, service, conn_state, history)    │
└───────────────────────────────────┬─────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────┐
│ STEP 4: Train LightGBM                                          │
│ ─────────────────────                                           │
│ • Create LightGBM Dataset with sample weights                   │
│ • Train with early stopping (50 rounds patience)                │
│ • Regularization: L1=1.0, L2=1.0                                │
│ • Max 1000 boosting rounds                                      │
└───────────────────────────────────┬─────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────┐
│ STEP 5: Evaluate & Save                                         │
│ ────────────────────                                            │
│ • Classification report (precision, recall, F1)                 │
│ • Confusion matrix                                              │
│ • Save: model.pkl, features.pkl, label_encoder.pkl, cat_maps.pkl│
└─────────────────────────────────────────────────────────────────┘
```

### Hyperparameters

```python
params = {
    "objective": "multiclass",
    "num_class": num_classes,
    "metric": "multi_logloss",
    "learning_rate": 0.03,       # Small LR for stability
    "num_leaves": 16,            # Prevent overfitting
    "max_depth": 6,              # Shallow trees
    "min_data_in_leaf": 200,     # Require substantial samples
    "feature_fraction": 0.7,     # Column subsampling
    "bagging_fraction": 0.7,     # Row subsampling
    "bagging_freq": 5,           # Subsample every 5 rounds
    "lambda_l1": 1.0,            # L1 regularization
    "lambda_l2": 1.0,            # L2 regularization
    "verbosity": -1,
    "num_threads": max(1, os.cpu_count() - 1)
}
```

**Why these values?**

| Parameter | Value | Reason |
|-----------|-------|--------|
| `learning_rate=0.03` | Small | Prevents overfitting, allows more rounds |
| `num_leaves=16` | Low | Forces simpler trees |
| `max_depth=6` | Shallow | Reduces model complexity |
| `min_data_in_leaf=200` | High | Ensures statistical significance |
| `feature_fraction=0.7` | 70% | Random feature selection per tree |
| `bagging_fraction=0.7` | 70% | Random row sampling |
| `lambda_l1/l2=1.0` | Moderate | Regularization to prevent overfitting |

### Label Mapping (Dataset → Output)

The model maps detailed dataset labels to **6 simplified output categories**:

#### Output Categories

| Category | Description | Severity |
|----------|-------------|----------|
| **Benign** | Normal, legitimate traffic | - |
| **C&C** | Command & Control - device talking to attacker server | Critical |
| **Botnet** | Bot malware - device infected (Mirai, Okiru, Gafgyt) | Critical |
| **DDoS** | Denial of Service - attack traffic | High |
| **PortScan** | Network scanning - reconnaissance | Medium |
| **Malware** | Generic malware/attack activity | High |

#### Complete Label Mapping Table

| Dataset Label | → Output | Reason |
|---------------|----------|--------|
| `Benign` | Benign | Normal traffic |
| `C&C` | C&C | Command & Control server communication |
| `C&C-Mirai` | C&C | Mirai botnet C&C (controller, not bot) |
| `C&C-Torii` | C&C | Torii botnet C&C |
| `C&C-HeartBeat` | C&C | Heartbeat/keep-alive to C&C server |
| `C&C-FileDownload` | C&C | Downloading payload from C&C |
| `C&C-HeartBeat-Attack` | C&C | Active attack from C&C connection |
| `C&C-HeartBeat-FileDownload` | C&C | Payload download during heartbeat |
| `C&C-PartOfAHorizontalPortScan` | PortScan | Scanning takes priority over C&C |
| `Okiru` | Botnet | Okiru/Satori bot infection |
| `Okiru-Attack` | Botnet | Active attack from Okiru bot |
| `Mirai` | Botnet | Mirai bot infection |
| `Gafgyt` | Botnet | Gafgyt/BASHLITE bot |
| `PartOfAHorizontalPortScan` | PortScan | Network scanning activity |
| `PartOfAHorizontalPortScan-Attack` | PortScan | Aggressive scanning |
| `DDOS` | DDoS | Denial of Service attack |
| `Attack` | Malware | Generic attack activity |
| `FileDownload` | Malware | Suspicious file download |

#### Why This Grouping?

1. **C&C vs Botnet**: 
   - `C&C` = Device is *communicating with* an attacker's server
   - `Botnet` = Device *is infected* with bot malware (Okiru, Mirai, Gafgyt)
   - Both are critical, but Botnet means the device itself is compromised

2. **PortScan Priority**: 
   - `C&C-PartOfAHorizontalPortScan` → `PortScan` (not C&C)
   - Scanning behavior is the primary action, C&C is incidental

3. **Simplified Output**:
   - Frontend doesn't need to distinguish `C&C-Mirai` from `C&C-Torii`
   - All C&C variants have same remediation: isolate device, investigate

#### Mapping Code

```python
# model_predict.py - Exact match mappings
EXACT_LABEL_MAP = {
    "benign": "Benign",
    "c&c": "C&C",
    "c&c-mirai": "C&C",
    "c&c-torii": "C&C",
    "c&c-heartbeat": "C&C",
    "c&c-filedownload": "C&C",
    "c&c-heartbeat-attack": "C&C",
    "c&c-partofahorizontalportscan": "PortScan",  # Scanning priority
    "okiru": "Botnet",
    "okiru-attack": "Botnet",
    "mirai": "Botnet",
    "gafgyt": "Botnet",
    "partofahorizontalportscan": "PortScan",
    "partofahorizontalportscan-attack": "PortScan",
    "ddos": "DDoS",
    "attack": "Malware",
    "filedownload": "Malware",
}
```

### Sample Weighting

To handle class imbalance, we use inverse frequency weighting:

```python
classes, counts = np.unique(y_train, return_counts=True)
class_freq = dict(zip(classes, counts))
max_f = max(counts)

# Weight = max_count / class_count
# Rare classes get higher weights
sample_weights = np.array([max_f / class_freq[int(lbl)] for lbl in y_train])
```

**Example:**
| Class | Count | Weight |
|-------|-------|--------|
| Benign | 100,000 | 1.0 |
| DDoS | 50,000 | 2.0 |
| C&C | 10,000 | 10.0 |
| PortScan | 5,000 | 20.0 |

This ensures the model pays more attention to rare attack classes.

---

## 📊 Feature Engineering

### Input: Zeek conn.log

Zeek (formerly Bro) generates connection logs with these raw fields:

```
#fields ts      uid             id.orig_h       id.orig_p  id.resp_h       id.resp_p  proto  service  duration  orig_bytes  resp_bytes  conn_state  ...
1609459200.000  CYvxXK2...     192.168.1.100   52341      8.8.8.8         53         udp    dns      0.001     40          100         SF          ...
```

### Feature Extraction Pipeline

```python
# parser.py - Feature extraction

def parse_zeek_conn(conn_path):
    # 1. Parse tab-separated log
    df = pd.DataFrame(data_rows, columns=columns)
    
    # 2. Clean missing values
    df = df.fillna("0").replace("-", "0").replace("(empty)", "0")
    
    # 3. Convert numeric columns
    numeric_cols = [
        "ts", "duration", "orig_bytes", "resp_bytes", "missed_bytes",
        "orig_pkts", "orig_ip_bytes", "resp_pkts", "resp_ip_bytes",
        "id.orig_p", "id.resp_p"
    ]
    for col in numeric_cols:
        df[col] = pd.to_numeric(df[col], errors="coerce").fillna(0)
    
    # 4. Derived features
    df["bytes_ratio"] = (df["orig_bytes"] + 1) / (df["resp_bytes"] + 1)
    df["pkt_ratio"] = (df["orig_pkts"] + 1) / (df["resp_pkts"] + 1)
    
    # 5. Time-based features (cyclical encoding)
    df["ts"] = df["ts"].astype(float)
    df["hour"] = ((df["ts"] % 86400) / 3600).astype(int)
    df["hour_sin"] = np.sin(2 * np.pi * df["hour"] / 24)
    df["hour_cos"] = np.cos(2 * np.pi * df["hour"] / 24)
    
    return df
```

### Feature Descriptions

| Feature | Type | Description | Why It Matters |
|---------|------|-------------|----------------|
| `duration` | Numeric | Connection duration (seconds) | C&C has persistent connections |
| `orig_bytes` | Numeric | Bytes sent by client | Large uploads = exfiltration |
| `resp_bytes` | Numeric | Bytes sent by server | Large downloads = malware |
| `orig_pkts` | Numeric | Packets from client | High count = scanning |
| `resp_pkts` | Numeric | Packets from server | Asymmetric = DDoS |
| `missed_bytes` | Numeric | Bytes not captured | Indicates packet loss |
| `orig_ip_bytes` | Numeric | IP-level bytes (client) | Includes headers |
| `resp_ip_bytes` | Numeric | IP-level bytes (server) | Includes headers |
| `bytes_ratio` | Derived | `orig / resp` | > 1 = upload-heavy |
| `pkt_ratio` | Derived | `orig_pkts / resp_pkts` | Asymmetry indicator |
| `hour_sin` | Derived | `sin(2π × hour / 24)` | Cyclical time encoding |
| `hour_cos` | Derived | `cos(2π × hour / 24)` | Works with hour_sin |
| `id.orig_p` | Numeric | Source port | High ports = clients |
| `id.resp_p` | Numeric | Destination port | Well-known ports |
| `proto` | Categorical | Protocol (TCP/UDP/ICMP) | UDP = amplification |
| `service` | Categorical | App protocol (http/dns/ssl) | Expected services |
| `conn_state` | Categorical | Connection state (SF/S0/REJ) | Failed = scanning |
| `history` | Categorical | Packet history flags | Protocol violations |

### Categorical Encoding

Categorical features are encoded as integers:

```python
def build_categorical_mappings(df, cat_cols):
    cat_maps = {}
    for c in cat_cols:
        cats = pd.Categorical(df[c].astype(str))
        codes = {cat: i for i, cat in enumerate(cats.categories)}
        cat_maps[c] = codes
    return cat_maps

# Example output for "proto":
# {"tcp": 0, "udp": 1, "icmp": 2}
```

### Cyclical Time Encoding

**Why not just use `hour` directly?**

Hour 23 and hour 0 are 1 hour apart, but numerically they're 23 units apart. Cyclical encoding fixes this:

```python
hour_sin = sin(2π × hour / 24)
hour_cos = cos(2π × hour / 24)
```

| Hour | hour_sin | hour_cos |
|------|----------|----------|
| 0 | 0.00 | 1.00 |
| 6 | 1.00 | 0.00 |
| 12 | 0.00 | -1.00 |
| 18 | -1.00 | 0.00 |
| 23 | -0.26 | 0.97 |

Now hour 23 and 0 are numerically close!

---

## 📦 PCAP Analysis Pipeline

### What is a PCAP?

A PCAP (Packet Capture) file contains raw network packets. It's the standard format for:
- Wireshark captures
- tcpdump output
- Network forensics
- IDS testing

### Analysis Flow

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  PCAP File  │────▶│    Zeek     │────▶│  conn.log   │
│  (packets)  │     │  (analyze)  │     │  (flows)    │
└─────────────┘     └─────────────┘     └─────────────┘
                                               │
                                               ▼
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  LightGBM   │◀────│   Parser    │◀────│  Features   │
│   Model     │     │  (extract)  │     │ (18 cols)   │
└─────────────┘     └─────────────┘     └─────────────┘
       │
       ▼
┌─────────────────────────────────────────────────────┐
│                 Predictions                          │
│  [{"flow": 0, "label": "Benign", "prob": 0.95}, ...] │
└─────────────────────────────────────────────────────┘
```

### API Endpoints

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/detect` | POST | V1: Zeek + ML only |
| `/detect/v2` | POST | V2: Zeek + ML + Suricata |
| `/analyze/pcap` | POST | Alias for /detect/v2 |
| `/analyze/zeek` | POST | Direct conn.log analysis |

### Example Request

```bash
curl -X POST \
  -F "file=@capture.pcap" \
  "http://localhost:8000/detect/v2?detail=true"
```

### Example Response

```json
{
  "pcap": "capture.pcap",
  "flows": 1542,
  "pipeline": "twin",
  "summary": {
    "total_flows": 1542,
    "threats_detected": 23,
    "threat_rate": 0.0149,
    "label_distribution": {
      "Benign": 1519,
      "C&C": 15,
      "PortScan": 8
    }
  },
  "detections": [
    {
      "flow": 42,
      "label": "C&C",
      "confidence": 0.9234,
      "sources": {
        "ml": "C&C",
        "suricata": "C&C",
        "reason": "Suricata + ML agree on C&C"
      },
      "alert_count": 2
    }
  ]
}
```

---

## 🔍 Zeek Network Monitor

### What is Zeek?

**Zeek** (formerly Bro) is a powerful network analysis framework that:
- Converts packets → connection logs
- Extracts protocol metadata (DNS, HTTP, TLS)
- Identifies application-layer protocols
- Runs in real-time or offline on PCAPs

### Why Zeek?

| Raw PCAP | Zeek conn.log |
|----------|---------------|
| Millions of packets | Thousands of flows |
| Hard to analyze | Tabular, ML-ready |
| No context | Rich metadata |
| Large files | Compact logs |

### Installation (WSL)

```bash
# In WSL
sudo apt update
sudo apt install cmake make gcc g++ flex bison libpcap-dev libssl-dev python3 swig

# Install Zeek
cd /opt
sudo git clone --recursive https://github.com/zeek/zeek
cd zeek
sudo ./configure --prefix=/usr/local/zeek
sudo make -j$(nproc)
sudo make install

# Add to PATH
echo 'export PATH=/usr/local/zeek/bin:$PATH' >> ~/.bashrc
```

### How We Run Zeek

```python
# zeek_runner.py

def run_zeek(win_pcap_path: str, zeek_bin_in_wsl: str = "/usr/local/zeek/bin/zeek") -> str:
    """
    Run Zeek on a PCAP file from Windows.
    
    1. Convert Windows path → WSL path
    2. Run Zeek via WSL
    3. Return path to conn.log
    """
    # Windows: D:\captures\test.pcap
    # WSL:     /mnt/d/captures/test.pcap
    
    wsl_dir = _win_to_wsl_path(str(win_dir))
    bash_cmd = f"cd {wsl_dir_q} && {zeek_q} -r {pcap_q}"
    
    proc = subprocess.run(
        ["wsl", "bash", "-lc", bash_cmd],
        capture_output=True, text=True
    )
    
    return str(win_dir / "conn.log")
```

### conn.log Fields

| Field | Description |
|-------|-------------|
| `ts` | Unix timestamp |
| `uid` | Unique connection ID |
| `id.orig_h` | Source IP |
| `id.orig_p` | Source port |
| `id.resp_h` | Destination IP |
| `id.resp_p` | Destination port |
| `proto` | Protocol (tcp/udp/icmp) |
| `service` | Application protocol |
| `duration` | Connection duration |
| `orig_bytes` | Bytes from source |
| `resp_bytes` | Bytes from destination |
| `conn_state` | Connection state |
| `history` | Packet flag history |

---

## 📹 Continuous RTSP Monitoring

### What is RTSP?

**RTSP** (Real Time Streaming Protocol) is used by:
- IP cameras (Hikvision, Dahua, TP-Link)
- NVRs (Network Video Recorders)
- Video streaming applications

**Typical URL format:**
```
rtsp://username:password@192.168.0.10:554/stream1
```

### Monitoring Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                   CONTINUOUS MONITORING                         │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌────────────┐                                                 │
│  │   RTSP     │                                                 │
│  │   Camera   │                                                 │
│  └─────┬──────┘                                                 │
│        │                                                        │
│        │ RTSP Stream (port 554)                                │
│        │ + RTP Video (dynamic ports)                           │
│        │                                                        │
│        ▼                                                        │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │                    30-SECOND CYCLE                         │ │
│  │                                                            │ │
│  │  ┌─────────┐    ┌─────────┐    ┌─────────┐    ┌─────────┐ │ │
│  │  │ CAPTURE │───▶│  ZEEK   │───▶│   ML    │───▶│ FUSION  │ │ │
│  │  │ (Npcap) │    │(analyze)│    │(predict)│    │(combine)│ │ │
│  │  └─────────┘    └─────────┘    └─────────┘    └─────────┘ │ │
│  │       ▲                                            │       │ │
│  │       │                                            ▼       │ │
│  │       │                                     ┌───────────┐  │ │
│  │       │◀───────────── 30s ─────────────────│  Results  │  │ │
│  │                                             └───────────┘  │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### Monitoring States

| Stage | Description | Duration |
|-------|-------------|----------|
| `starting` | Initializing capture | ~1s |
| `capturing` | Npcap capturing packets | 30s |
| `analyzing` | Zeek + ML + Suricata | ~5-10s |
| `idle` | Waiting for next cycle | ~0s |

### API Endpoints

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/monitor/start` | POST | Start continuous monitoring |
| `/monitor/stop` | POST | Stop monitoring |
| `/monitor/status` | GET | Get current status & results |

### Start Monitoring

```bash
curl -X POST "http://localhost:8000/monitor/start?rtsp_url=rtsp://user:pass@192.168.0.10:554/stream1"
```

### Status Response

```json
{
  "active": true,
  "rtsp_url": "rtsp://***@192.168.0.10:554/stream1",
  "current_stage": "capturing",
  "session_id": "mon_1701789600",
  "threat_counts": {
    "c2": 0,
    "ddos": 0,
    "portscan": 0,
    "malware": 0
  },
  "total_flows": 1542,
  "cumulative_flows": 4626,
  "last_analysis": "2024-12-05T10:30:00Z"
}
```

### Npcap Packet Capture

On Windows, we use **Npcap** (not tcpdump) because:
- WSL's tcpdump can't see Windows app traffic
- Npcap captures at the Windows network layer
- Works with VLC, cameras, and other Windows apps

```python
# rtsp_capture_windows.py

def capture_rtsp_traffic_windows(rtsp_url, output_dir, duration=30, interface=None):
    """
    Capture traffic using Npcap/Scapy.
    
    1. Parse RTSP URL → IP address
    2. Auto-detect network interface
    3. Capture ALL traffic to/from camera IP
    4. Save as PCAP file
    """
    from scapy.all import sniff, wrpcap
    
    ip, port = parse_rtsp_url(rtsp_url)
    
    # Capture ALL traffic to camera (RTSP + RTP)
    filter_expr = f"host {ip}"
    
    packets = sniff(
        iface=interface,
        filter=filter_expr,
        timeout=duration,
        store=True
    )
    
    wrpcap(str(output_path), packets)
    return str(output_path)
```

### Threat Thresholds

Alerts are generated when threat counts exceed thresholds:

```python
THREAT_THRESHOLDS = {
    "c2": 3,        # 3+ C&C flows = alert
    "ddos": 5,      # 5+ DDoS flows = alert
    "portscan": 10, # 10+ PortScan flows = alert
    "malware": 3    # 3+ Malware flows = alert
}
```

---

## 🛡️ Suricata IDS Integration

### What is Suricata?

Suricata is an open-source Intrusion Detection System (IDS) and Intrusion Prevention System (IPS) that uses **signature-based detection** with 45,000+ rules from the Emerging Threats (ET) ruleset. It inspects network traffic at the packet level to identify known attack patterns, malware signatures, and protocol anomalies.

### Why Use Suricata with ML?

| Approach | Strengths | Weaknesses |
|----------|-----------|------------|
| **Suricata (Signature-Based)** | Zero false positives for known threats, detailed forensic data | Cannot detect novel/zero-day attacks |
| **LightGBM (ML-Based)** | Detects unknown patterns, behavioral anomalies | Higher false positive rate, no context |
| **Fusion (Both)** | Best of both worlds - accuracy + coverage | Slightly higher latency |

**Key Insight:** If Suricata's 45K+ rules find **nothing suspicious**, ML predictions are likely false positives on legitimate traffic.

### Suricata-First Pipeline

```
PCAP → Suricata → eve.json → Parse Alerts
          │
          │ If HIGH confidence (≥90%) → Trust Suricata
          │ If LOW confidence (<65%) → Run ML
          │ If CLEAN (0 alerts) → Ultra-strict ML (≥95%)
          │
          ▼
       FUSION → Final Classification
```

### EVE JSON Parsing

Suricata outputs rich data in EVE JSON format:

| Event Type | Data Extracted | Use Case |
|------------|----------------|----------|
| **alert** | Signature, category, severity | Primary detection |
| **flow** | Bytes, packets, duration | ML enrichment |
| **dns** | Queries, answers | C&C domain detection |
| **http** | URLs, user-agents | Web attack forensics |
| **tls** | SNI, JA3 hashes | Encrypted C&C |
| **fileinfo** | Hashes, MIME types | Malware identification |

### Alert Categories

| Suricata Category | Maps To |
|-------------------|---------|
| `Malware Command and Control Activity` | C&C |
| `A Network Trojan was detected` | Malware |
| `Attempted Administrator Privilege Gain` | Exploit |
| `Potentially Bad Traffic` | Suspicious |
| `Attempted Denial of Service` | DDoS |

### IoT-Specific Rules

| Rule SID | Description |
|----------|-------------|
| 2028386 | ET MALWARE Mirai Variant CnC Beacon |
| 2024792 | ET TROJAN Gafgyt/BASHLITE CnC Command |
| 2028381 | ET MALWARE Okiru/Satori Bot Checkin |
| 2024897 | ET TROJAN Hajime Bot Traffic |

---

## 🔄 Fusion Engine

### Why Fusion?

Neither ML nor Suricata is perfect alone:

| Scenario | ML | Suricata | Fusion |
|----------|-------|----------|--------|
| Known Mirai beacon | ✅ | ✅✅ | ✅✅ (high confidence) |
| Novel C&C protocol | ✅ | ❌ | ✅ (ML detection) |
| Legitimate RTSP stream | ❌ (false positive) | ✅ (clean) | ✅ (trust Suricata) |
| Zero-day exploit | ✅ (behavioral) | ❌ | ✅ (ML detection) |

### Fusion Thresholds

```python
SURICATA_HIGH_CONF = 0.90    # Trust Suricata completely
SURICATA_LOW_CONF = 0.65     # Verify with ML
ML_HIGH_CONF = 0.92          # Trust ML alone
ML_MIN_CONF = 0.90           # Minimum for threat
BOOST_AGREEMENT = 1.10       # +10% when both agree
```

### Decision Logic

1. **Suricata HIGH confidence (≥90%)** → Use Suricata label
2. **Suricata CLEAN + ML < 95%** → Default to Benign
3. **Both AGREE** → Boost confidence by 10%
4. **Conflict** → Prefer Suricata (signatures > behavior)
5. **ML only** → Require ≥92% confidence

### Sequential C&C Filter

C&C traffic is continuous. Isolated predictions are likely false positives.

```python
# Only flag C&C if:
# - 3+ consecutive C&C flows, OR
# - 7+ consecutive for legitimate ports (80, 443, 554)
# - Otherwise downgrade to "Suspicious"
```

---

## 🔓 CCTV Vulnerability Predictor

### What It Does

Predicts vulnerabilities for CCTV devices based on:
- Manufacturer (Hikvision, Dahua, etc.)
- Model series (DS-2CD2xx, IPC-HDW2xxx)
- Firmware version
- Open ports

### Models

| Model | Algorithm | Purpose |
|-------|-----------|---------|
| Vulnerability Type | Random Forest | RCE, Auth Bypass, etc. |
| Severity | Gradient Boosting | Critical/High/Medium/Low |
| Exploit Type | Random Forest | Remote/Network/Local |

### Database

- **78+ CVEs** from 21 manufacturers
- **83 default credential** combinations
- Covers Hikvision, Dahua, Axis, TP-Link, Amcrest, etc.

### Risk Score Calculation

```python
def calculate_risk_score(predictions, known_cves, has_telnet, has_default_creds):
    base_score = 30
    
    # Severity contribution
    for sev in predictions['severity']:
        if sev == 'Critical': base_score += 25
        elif sev == 'High': base_score += 15
        elif sev == 'Medium': base_score += 8
    
    # Known CVE contribution
    base_score += min(len(known_cves) * 5, 20)
    
    # Port-based risk
    if has_telnet: base_score += 15
    if has_default_creds: base_score += 20
    
    return min(base_score, 100)
```

### API Example

```bash
curl -X POST "http://localhost:8000/vulnerability/predict?manufacturer=Hikvision&model=DS-2CD2142FWD-I&open_ports=80,443,554"
```

### Response

```json
{
  "device": {
    "manufacturer": "Hikvision",
    "model": "DS-2CD2142FWD-I",
    "open_ports": [80, 443, 554]
  },
  "risk_assessment": {
    "risk_score": 72,
    "risk_level": "High",
    "vulnerable": true
  },
  "ml_predictions": {
    "vulnerability_types": [
      {"type": "Authentication Bypass", "probability": 0.85},
      {"type": "Command Injection", "probability": 0.72}
    ],
    "severity_levels": [
      {"level": "High", "probability": 0.78}
    ]
  },
  "known_vulnerabilities": [
    {
      "cve_id": "CVE-2017-7921",
      "description": "Improper authentication in Hikvision cameras",
      "severity": "Critical",
      "cvss_score": 9.8
    }
  ],
  "default_credentials": [
    {"username": "admin", "password": "12345"}
  ],
  "recommendations": [
    "Update firmware to latest version",
    "Change default credentials immediately",
    "Disable Telnet if enabled"
  ]
}
```

---

## 📡 API Reference

### Base URL

```
http://localhost:8000
```

### Health & Status

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/health` | GET | Service health check |
| `/status` | GET | Pipeline component status |
| `/model/status` | GET | ML model availability |

### PCAP Analysis

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/detect` | POST | V1: Zeek + ML only |
| `/detect/v2` | POST | V2: Zeek + ML + Suricata |
| `/analyze/pcap` | POST | Alias for /detect/v2 |
| `/analyze/zeek` | POST | Direct conn.log upload |
| `/pipeline/status` | GET | Current analysis status |

### Continuous Monitoring

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/monitor/start` | POST | Start RTSP monitoring |
| `/monitor/stop` | POST | Stop monitoring |
| `/monitor/status` | GET | Get status & results |

### Vulnerability Mapping

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/vulnerability/predict` | POST | Predict device vulnerabilities |
| `/vulnerability/database` | GET | Get CVE database |
| `/vulnerability/credentials` | GET | Get default credentials |
| `/vulnerability/manufacturers` | GET | List manufacturers |
| `/vulnerability/train` | POST | Retrain model |

---

## 🚀 Deployment

### Prerequisites

- Python 3.10+
- WSL (Windows) with Zeek and Suricata
- Npcap (Windows)

### Installation

```bash
cd dics_backend/ml-engine
python -m venv venv
.\venv\Scripts\activate  # Windows
pip install -r requirements.txt
```

### Start Service

```bash
# Development
uvicorn api:app --host 0.0.0.0 --port 8000 --reload

# Production
.\start_ml_service.bat
```

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `ML_PORT` | 8000 | API port |
| `DEBUG` | False | Debug mode |
| `ZEEK_PATH` | /usr/local/zeek/bin/zeek | Zeek binary |

---

## 📈 Performance

| Component | Metric |
|-----------|--------|
| LightGBM Inference | ~0.5ms per flow |
| Zeek Processing | ~2s per 10MB PCAP |
| Suricata Processing | ~5s per 10MB PCAP |
| Full Pipeline | ~10s per 10MB PCAP |
| Memory Usage | ~200MB (model loaded) |

---

## 🛠️ Troubleshooting

| Issue | Solution |
|-------|----------|
| Model not found | Run `setup_model_files.ps1` |
| Npcap not detected | Install with "WinPcap API-compatible" |
| Zeek fails | Check WSL and Zeek installation |
| No packets captured | Run as Administrator |
| RTSP URL error | URL-encode special characters |

---

## 📄 License

Internal project - SIH Hackathon 2025

---

## 👥 Contributors

DICS Team - Smart India Hackathon
