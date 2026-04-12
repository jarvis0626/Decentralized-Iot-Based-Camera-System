# fusion.py
"""
Suricata-First Twin Pipeline Fusion Engine
-------------------------------------------
Pipeline Flow:
  1. Run Suricata IDS on PCAP (signature-based detection)
  2. If Suricata finds HIGH confidence malware → Trust Suricata
  3. If Suricata finds NOTHING or LOW confidence → Run ML + Heuristics
  4. Combine results with smart fusion logic

Designed for CCTV/IoT malware detection (Mirai, Okiru, Gafgyt, etc.)
"""

import pandas as pd
import numpy as np
from typing import List, Dict, Any, Optional, Tuple, Set
from dataclasses import dataclass, field, asdict
from collections import defaultdict
from enum import Enum

from suricata_parser import (
    SuricataParseResult,
    SuricataAlert,
    classify_alert,
    get_flow_threats
)


# ============================================================
# CONFIGURATION
# ============================================================

class DetectionSource(Enum):
    SURICATA_HIGH = "suricata_high_confidence"
    SURICATA_LOW = "suricata_low_confidence"  
    ML_MODEL = "ml_model"
    HEURISTIC = "heuristic_rule"
    FUSION = "fusion"


# Confidence thresholds (STRICT for reducing false positives)
SURICATA_HIGH_CONF = 0.90    # Trust Suricata completely above this (increased from 0.85)
SURICATA_LOW_CONF = 0.65     # Consider Suricata below this, but verify with ML
ML_HIGH_CONF = 0.92          # Trust ML above this (increased from 0.88 for stricter detection)
ML_PORTSCAN_CONF = 0.88      # Lower threshold for PortScan (increased from 0.85)
ML_MIN_CONF = 0.90           # Minimum ML confidence to report as threat (increased from 0.82)
BOOST_AGREEMENT = 1.10       # Boost when Suricata + ML agree (reduced)
CONFLICT_PENALTY = 0.70      # Penalty when they disagree

# SURICATA SANITY CHECK - if Suricata finds nothing, be skeptical of ML
SURICATA_CLEAR_PENALTY = 0.60  # Reduce ML confidence by 60% if Suricata is clean (increased from 0.50)

# SEQUENTIAL C&C DETECTION - reduce false positives
C2_SEQUENTIAL_THRESHOLD = 3  # Require N consecutive C&C flows to trigger alert (general)
C2_SEQUENTIAL_THRESHOLD_LEGITIMATE = 7  # Stricter threshold for legitimate ports (RTSP, HTTP, DNS)
C2_TIME_WINDOW = 60.0        # Time window in seconds for grouping C&C flows
C2_SAME_DEST_THRESHOLD = 2  # Or N C&C flows to same destination IP:port

# Label priority (higher = more severe)
LABEL_PRIORITY = {
    "C&C": 5,
    "Malware": 4,
    "DDOS": 4,
    "PortScan": 3,
    "Suspicious": 2,
    "Unknown": 1,
    "Benign": 0
}


@dataclass
class FusedDetection:
    """Result of fusing detections for a single flow."""
    flow_idx: int
    final_label: str
    final_confidence: float
    source: str                     # Which detector made the decision
    ml_label: Optional[str] = None
    ml_confidence: Optional[float] = None
    suricata_label: Optional[str] = None
    suricata_confidence: Optional[float] = None
    suricata_alerts: List[Dict] = field(default_factory=list)
    heuristic_rule: Optional[str] = None
    fusion_reason: str = ""
    
    def to_dict(self) -> dict:
        return {
            "flow": self.flow_idx,
            "label": self.final_label,
            "confidence": round(self.final_confidence, 4),
            "source": self.source,
            "sources": {
                "ml": {"label": self.ml_label, "confidence": round(self.ml_confidence, 4) if self.ml_confidence else None},
                "suricata": {
                    "label": self.suricata_label,
                    "confidence": round(self.suricata_confidence, 4) if self.suricata_confidence else None,
                    "alert_count": len(self.suricata_alerts)
                },
                "heuristic": self.heuristic_rule
            },
            "fusion_reason": self.fusion_reason,
            "alerts": self.suricata_alerts[:3] if self.suricata_alerts else []
        }
    
    def to_simple_dict(self) -> dict:
        """Simplified output."""
        return {"flow": self.flow_idx, "label": self.final_label}


@dataclass
class FusionResult:
    """Complete fusion result."""
    detections: List[FusedDetection] = field(default_factory=list)
    summary: Dict[str, Any] = field(default_factory=dict)
    suricata_metadata: Dict[str, Any] = field(default_factory=dict)
    ml_ran: bool = False
    suricata_ran: bool = False
    
    def to_dict(self) -> dict:
        return {
            "detections": [d.to_dict() for d in self.detections],
            "summary": self.summary,
            "suricata_metadata": self.suricata_metadata,
            "pipeline_info": {
                "suricata_ran": self.suricata_ran,
                "ml_ran": self.ml_ran
            }
        }
    
    def get_simple_detections(self) -> List[dict]:
        return [d.to_simple_dict() for d in self.detections]
    
    def get_threats_only(self) -> List[dict]:
        return [d.to_dict() for d in self.detections if d.final_label not in ("Benign", "Unknown")]


def _match_flow_to_suricata(
    zeek_row: pd.Series,
    suricata_result: SuricataParseResult,
    flow_idx: int
) -> Tuple[Optional[str], Optional[float], List[Dict]]:
    """Match a Zeek flow to Suricata alerts by IP/port."""
    src_ip = str(zeek_row.get("id.orig_h", ""))
    dst_ip = str(zeek_row.get("id.resp_h", ""))
    src_port = int(zeek_row.get("id.orig_p", 0))
    dst_port = int(zeek_row.get("id.resp_p", 0))
    
    matching_alerts = []
    
    for alert in suricata_result.alerts:
        # Match by IP/port (both directions)
        match_forward = (
            alert.src_ip == src_ip and 
            alert.dest_ip == dst_ip and
            (alert.src_port == src_port or src_port == 0) and
            (alert.dest_port == dst_port or dst_port == 0)
        )
        match_reverse = (
            alert.src_ip == dst_ip and 
            alert.dest_ip == src_ip
        )
        match_ip_only = (
            (alert.src_ip == src_ip and alert.dest_ip == dst_ip) or
            (alert.src_ip == dst_ip and alert.dest_ip == src_ip)
        )
        
        if match_forward or match_reverse or match_ip_only:
            label, conf = classify_alert(alert)
            matching_alerts.append({
                "signature_id": alert.signature_id,
                "signature": alert.signature,
                "category": alert.category,
                "severity": alert.severity,
                "label": label,
                "confidence": conf
            })
    
    if not matching_alerts:
        return None, None, []
    
    # Take best alert
    best_label = None
    best_conf = 0.0
    
    for alert_info in matching_alerts:
        if alert_info["confidence"] > best_conf:
            best_conf = alert_info["confidence"]
            best_label = alert_info["label"]
        elif alert_info["confidence"] == best_conf:
            if LABEL_PRIORITY.get(alert_info["label"], 0) > LABEL_PRIORITY.get(best_label, 0):
                best_label = alert_info["label"]
    
    # Boost for multiple alerts
    if len(matching_alerts) > 1:
        agree_count = sum(1 for a in matching_alerts if a["label"] == best_label)
        if agree_count > 1:
            best_conf = min(best_conf * (1 + 0.05 * agree_count), 0.99)
    
    return best_label, best_conf, matching_alerts


def suricata_first_pipeline(
    zeek_df: pd.DataFrame,
    suricata_result: Optional[SuricataParseResult],
    suricata_available: bool = True
) -> Tuple[Dict[int, Dict], Set[int], bool]:
    """
    PHASE 1: Run Suricata analysis first.
    
    Returns:
        - suricata_detections: Dict mapping flow_idx to detection info
        - flows_needing_ml: Set of flow indices that need ML analysis
        - suricata_ran: Whether Suricata actually ran
    """
    suricata_detections = {}
    flows_needing_ml = set()
    
    if not suricata_available or not suricata_result:
        # No Suricata - all flows need ML
        flows_needing_ml = set(range(len(zeek_df)))
        return suricata_detections, flows_needing_ml, False
    
    for flow_idx in range(len(zeek_df)):
        row = zeek_df.iloc[flow_idx]
        suri_label, suri_conf, suri_alerts = _match_flow_to_suricata(
            row, suricata_result, flow_idx
        )
        
        if suri_label and suri_conf:
            suricata_detections[flow_idx] = {
                "label": suri_label,
                "confidence": suri_conf,
                "alerts": suri_alerts
            }
            
            # Decision: Does this flow need ML verification?
            if suri_conf >= SURICATA_HIGH_CONF:
                # High confidence Suricata detection - trust it
                pass
            elif suri_label == "Suspicious" or suri_conf < SURICATA_LOW_CONF:
                # Suspicious or low confidence - verify with ML
                flows_needing_ml.add(flow_idx)
            elif suri_label == "Benign":
                # Suricata says benign - double-check with ML heuristics
                flows_needing_ml.add(flow_idx)
        else:
            # No Suricata match - needs ML
            flows_needing_ml.add(flow_idx)
    
    return suricata_detections, flows_needing_ml, True


def fuse_detections(
    zeek_df: pd.DataFrame,
    ml_results: List[Dict],
    suricata_result: Optional[SuricataParseResult],
    suricata_available: bool = True
) -> FusionResult:
    """
    SURICATA-FIRST Fusion Pipeline:
    
    1. Run Suricata on all flows
    2. For HIGH confidence Suricata detections → Trust Suricata
    3. For LOW confidence or NO Suricata detection → Run ML
    4. Fuse results with smart logic
    """
    result = FusionResult()
    
    # ============================================================
    # PHASE 1: SURICATA ANALYSIS
    # ============================================================
    suricata_detections, flows_needing_ml, suricata_ran = suricata_first_pipeline(
        zeek_df, suricata_result, suricata_available
    )
    result.suricata_ran = suricata_ran
    
    # ============================================================
    # PHASE 2: BUILD ML LOOKUP (only for flows that need it)
    # ============================================================
    ml_lookup = {}
    for r in ml_results:
        flow_idx = r.get("flow", -1)
        ml_lookup[flow_idx] = {
            "label": r.get("label", "Unknown"),
            "confidence": r.get("prob", 0.5),
            "heuristic": r.get("heuristic", {})
        }
    
    result.ml_ran = len(flows_needing_ml) > 0
    
    # ============================================================
    # SURICATA SANITY CHECK
    # ============================================================
    # If Suricata ran but found ZERO alerts, be skeptical of ML threats
    suricata_is_clean = False
    if suricata_ran and suricata_result:
        total_alerts = len(suricata_result.alerts)
        if total_alerts == 0:
            suricata_is_clean = True
    
    # ============================================================
    # PHASE 3: FUSION
    # ============================================================
    stats = {
        "total_flows": len(zeek_df),
        "suricata_only": 0,
        "ml_only": 0,
        "fusion": 0,
        "suricata_trusted": 0,
        "ml_overrode_suricata": 0,
        "suricata_overrode_ml": 0,
        "agreements": 0,
        "threats_detected": 0,
        "label_counts": defaultdict(int)
    }
    
    for flow_idx in range(len(zeek_df)):
        suri_info = suricata_detections.get(flow_idx)
        ml_info = ml_lookup.get(flow_idx, {"label": "Unknown", "confidence": 0.5, "heuristic": {}})
        
        # Extract values
        suri_label = suri_info["label"] if suri_info else None
        suri_conf = suri_info["confidence"] if suri_info else None
        suri_alerts = suri_info["alerts"] if suri_info else []
        
        ml_label = ml_info["label"]
        ml_conf = ml_info["confidence"]
        heuristic = ml_info.get("heuristic", {})
        heuristic_rule = heuristic.get("rule") if heuristic else None
        
        # Check if this is RTSP traffic (port 554)
        row = zeek_df.iloc[flow_idx]
        resp_port = int(row.get("id.resp_p", 0)) if hasattr(row, "get") else 0
        is_rtsp = resp_port == 554
        
        # ============================================================
        # DECISION LOGIC: SURICATA-FIRST
        # ============================================================
        final_label, final_conf, source, reason = _make_decision(
            suri_label, suri_conf, suri_alerts,
            ml_label, ml_conf, heuristic,
            flow_idx in flows_needing_ml,
            suricata_is_clean,
            resp_port if is_rtsp else None
        )
        
        # Update stats
        stats["label_counts"][final_label] += 1
        # Only count real threats (exclude "Suspicious" which is just a warning for isolated C&C)
        if final_label not in ("Benign", "Unknown", "Suspicious"):
            stats["threats_detected"] += 1
        
        if source == "suricata_high_confidence":
            stats["suricata_trusted"] += 1
            stats["suricata_only"] += 1
        elif source == "ml_model" or source == "heuristic_rule":
            stats["ml_only"] += 1
        elif source == "fusion":
            stats["fusion"] += 1
            if suri_label == ml_label:
                stats["agreements"] += 1
            elif final_label == suri_label:
                stats["suricata_overrode_ml"] += 1
            else:
                stats["ml_overrode_suricata"] += 1
        
        # Build detection
        detection = FusedDetection(
            flow_idx=flow_idx,
            final_label=final_label,
            final_confidence=final_conf,
            source=source,
            ml_label=ml_label,
            ml_confidence=ml_conf,
            suricata_label=suri_label,
            suricata_confidence=suri_conf,
            suricata_alerts=suri_alerts,
            heuristic_rule=heuristic_rule,
            fusion_reason=reason
        )
        
        result.detections.append(detection)
    
    # ============================================================
    # PHASE 4: SEQUENTIAL C&C DETECTION FILTER
    # ============================================================
    # C&C traffic is continuous - only alert when we see patterns
    # This reduces false positives while keeping all predictions
    result.detections = _apply_sequential_c2_filter(
        result.detections, 
        zeek_df,
        C2_SEQUENTIAL_THRESHOLD,
        C2_TIME_WINDOW,
        C2_SAME_DEST_THRESHOLD,
        C2_SEQUENTIAL_THRESHOLD_LEGITIMATE
    )
    
    # ============================================================
    # RECALCULATE STATS AFTER SEQUENTIAL FILTER
    # ============================================================
    # The sequential filter may have downgraded C&C to Suspicious,
    # so we need to recount threats
    filtered_stats = {
        "threats_detected": 0,
        "label_counts": defaultdict(int),
        "suspicious_count": 0
    }
    for det in result.detections:
        filtered_stats["label_counts"][det.final_label] += 1
        if det.final_label not in ("Benign", "Unknown", "Suspicious"):
            filtered_stats["threats_detected"] += 1
        elif det.final_label == "Suspicious":
            filtered_stats["suspicious_count"] += 1
    
    # ============================================================
    # SUMMARY
    # ============================================================
    result.summary = {
        "total_flows": stats["total_flows"],
        "threats_detected": filtered_stats["threats_detected"],  # After sequential filter
        "suspicious_warnings": filtered_stats["suspicious_count"],  # Isolated C&C downgraded to Suspicious
        "threat_rate": round(filtered_stats["threats_detected"] / max(stats["total_flows"], 1), 4),
        "pipeline_decisions": {
            "suricata_trusted": stats["suricata_trusted"],
            "ml_verified": stats["ml_only"],
            "fusion_combined": stats["fusion"],
            "agreements": stats["agreements"],
            "suricata_overrode_ml": stats["suricata_overrode_ml"],
            "ml_overrode_suricata": stats["ml_overrode_suricata"]
        },
        "label_distribution": dict(filtered_stats["label_counts"]),  # After sequential filter
        "suricata_available": suricata_available and suricata_ran
    }
    
    # Suricata metadata
    if suricata_result:
        result.suricata_metadata = {
            "total_alerts": len(suricata_result.alerts),
            "total_flows": len(suricata_result.flows),
            "dns_queries": len(suricata_result.dns_records),
            "http_requests": len(suricata_result.http_records),
            "tls_handshakes": len(suricata_result.tls_records),
            "files_detected": len(suricata_result.file_infos),
            "unique_signatures": len(set(a.signature_id for a in suricata_result.alerts)),
            "severity_breakdown": suricata_result._count_severities() if hasattr(suricata_result, '_count_severities') else {}
        }
    
    return result


def _apply_sequential_c2_filter(
    detections: List[FusedDetection],
    zeek_df: pd.DataFrame,
    sequential_threshold: int = 3,
    time_window: float = 60.0,
    same_dest_threshold: int = 2,
    legitimate_threshold: int = 7
) -> List[FusedDetection]:
    """
    Apply sequential C&C detection filter.
    
    C&C flows are typically continuous. This function:
    1. Keeps all predictions as-is
    2. Only flags flows as "C&C" threat if they meet sequential criteria:
       - N consecutive C&C flows, OR
       - N C&C flows to same destination within time window
    
    Returns detections with C&C labels downgraded to "Suspicious" if they don't meet threshold.
    """
    if not detections:
        return detections
    
    # Sort detections by flow index (which should be in time order from Zeek)
    sorted_detections = sorted(detections, key=lambda d: d.flow_idx)
    
    # Track C&C flows
    c2_flows = []  # List of flow info dicts
    c2_dest_counts = defaultdict(int)  # Count C&C flows per destination
    
    # First pass: Identify all C&C detections and their metadata
    for det in sorted_detections:
        if det.final_label == "C&C":
            flow_idx = det.flow_idx
            if flow_idx < len(zeek_df):
                row = zeek_df.iloc[flow_idx]
                timestamp = float(row.get("ts", 0)) if hasattr(row, "get") else 0.0
                dest_ip = str(row.get("id.resp_h", "")) if hasattr(row, "get") else ""
                dest_port = int(row.get("id.resp_p", 0)) if hasattr(row, "get") else 0
                dest_key = f"{dest_ip}:{dest_port}"
                
                c2_flows.append({
                    "flow_idx": flow_idx,
                    "timestamp": timestamp,
                    "dest_ip": dest_ip,
                    "dest_port": dest_port,
                    "dest_key": dest_key,
                    "detection": det
                })
                c2_dest_counts[dest_key] += 1
    
    # Second pass: Determine which C&C flows should be kept as threats
    c2_flows_to_keep = set()
    
    # Method 1: Check for consecutive C&C flows
    # Use stricter threshold for legitimate ports (RTSP, HTTP, DNS)
    LEGITIMATE_PORTS_METHOD1 = {554, 80, 443, 53}  # RTSP, HTTP, HTTPS, DNS
    
    consecutive_count = 0
    for i, c2_flow in enumerate(c2_flows):
        if i == 0 or (i > 0 and c2_flows[i-1]["flow_idx"] == c2_flow["flow_idx"] - 1):
            consecutive_count += 1
        else:
            consecutive_count = 1
        
        # Determine threshold based on destination port
        dest_port = c2_flow.get("dest_port", 0)
        is_legitimate_port = dest_port in LEGITIMATE_PORTS_METHOD1
        effective_threshold = legitimate_threshold if is_legitimate_port else sequential_threshold
        
        if consecutive_count >= effective_threshold:
            # Mark this flow and previous N-1 flows as valid C&C
            for j in range(max(0, i - effective_threshold + 1), i + 1):
                c2_flows_to_keep.add(c2_flows[j]["flow_idx"])
    
    # Method 2: Check for C&C flows to same destination within time window
    # BUT: Only flag flows that are in CONSECUTIVE groups, not all scattered flows
    # This is more precise - if flows 560-564 are C&C, only flag those, not all C&C to that destination
    LEGITIMATE_PORTS = {554, 80, 443, 53}  # RTSP, HTTP, HTTPS, DNS
    
    for dest_key, count in c2_dest_counts.items():
        # Extract port from dest_key (format: "ip:port")
        dest_port = 0
        try:
            if ":" in dest_key:
                dest_port = int(dest_key.split(":")[-1])
        except:
            pass
        
        is_legitimate_port = dest_port in LEGITIMATE_PORTS
        
        # Find all flows to this destination, sorted by flow index (time order)
        dest_flows = [f for f in c2_flows if f["dest_key"] == dest_key]
        dest_flows.sort(key=lambda x: x["flow_idx"])
        
        # Find CONSECUTIVE groups of C&C flows to this destination
        # Only flag flows that are in consecutive sequences, not scattered ones
        # Use stricter threshold for legitimate ports
        effective_threshold = legitimate_threshold if is_legitimate_port else sequential_threshold
        
        consecutive_groups = []
        current_group = []
        
        for i, flow in enumerate(dest_flows):
            if i == 0:
                current_group = [flow]
            else:
                # Check if this flow is consecutive to previous
                prev_flow_idx = dest_flows[i-1]["flow_idx"]
                if flow["flow_idx"] == prev_flow_idx + 1:
                    # Consecutive - add to current group
                    current_group.append(flow)
                else:
                    # Not consecutive - save current group and start new one
                    if len(current_group) >= effective_threshold:
                        consecutive_groups.append(current_group)
                    current_group = [flow]
        
        # Don't forget the last group
        if len(current_group) >= effective_threshold:
            consecutive_groups.append(current_group)
        
        # Mark flows in consecutive groups as valid C&C
        for group in consecutive_groups:
            for f in group:
                c2_flows_to_keep.add(f["flow_idx"])
        
        # For non-consecutive flows to same destination, use time window check
        # BUT: Only for non-legitimate ports, and require more flows
        if not is_legitimate_port and count >= same_dest_threshold * 2:
            # Find flows within tight time windows (more strict)
            for i, flow in enumerate(dest_flows):
                if flow["flow_idx"] in c2_flows_to_keep:
                    continue  # Already flagged as consecutive
                
                # Count flows within smaller time window (30 seconds instead of 60)
                window_start = flow["timestamp"]
                flows_in_window = [
                    f for f in dest_flows 
                    if f["flow_idx"] not in c2_flows_to_keep and  # Not already flagged
                    window_start <= f["timestamp"] <= window_start + (time_window / 2)
                ]
                
                if len(flows_in_window) >= same_dest_threshold * 2:
                    # Mark flows in this tight window as valid C&C
                    for f in flows_in_window:
                        c2_flows_to_keep.add(f["flow_idx"])
    
    # Third pass: Update detections
    # Keep C&C label only if it meets sequential criteria, otherwise downgrade to "Suspicious"
    filtered_detections = []
    for det in detections:
        if det.final_label == "C&C" and det.flow_idx not in c2_flows_to_keep:
            # Downgrade to Suspicious - it's a C&C prediction but doesn't meet sequential threshold
            det.final_label = "Suspicious"
            det.final_confidence = max(0.6, det.final_confidence * 0.8)  # Reduce confidence
            det.fusion_reason = f"{det.fusion_reason} [Sequential filter: isolated C&C, not continuous]"
        
        filtered_detections.append(det)
    
    return filtered_detections


def _make_decision(
    suri_label: Optional[str],
    suri_conf: Optional[float],
    suri_alerts: List[Dict],
    ml_label: str,
    ml_conf: float,
    heuristic: Dict,
    needs_ml: bool,
    suricata_is_clean: bool = False,
    flow_port: Optional[int] = None
) -> Tuple[str, float, str, str]:
    """
    CONSERVATIVE decision logic to reduce false positives.
    
    Key insight: If Suricata scanned the traffic and found NOTHING suspicious,
    we should be very skeptical of ML's threat predictions.
    
    Returns:
        (final_label, confidence, source, reason)
    """
    heuristic_rule = heuristic.get("rule") if heuristic else None
    heuristic_boost = heuristic.get("boost", 0) if heuristic else 0
    
    # ============================================================
    # CASE 1: High confidence Suricata detection (TRUST SURICATA)
    # ============================================================
    if suri_label and suri_conf and suri_conf >= SURICATA_HIGH_CONF:
        high_severity = any(a.get("severity", 3) <= 2 for a in suri_alerts)
        
        if high_severity or suri_label not in ("Benign", "Suspicious"):
            return (
                suri_label,
                suri_conf,
                "suricata_high_confidence",
                f"Suricata high confidence ({suri_conf:.2f}) with {len(suri_alerts)} alerts"
            )
    
    # ============================================================
    # CASE 2: Suricata is CLEAN (0 alerts) - ULTRA STRICT APPROACH
    # ============================================================
    # Key insight: If Suricata (with 45K+ rules) found NOTHING, 
    # ML threats are likely false positives on legitimate traffic
    # Solution: Require EXTREMELY high confidence (95%+) to override Suricata's clean scan
    if suricata_is_clean and (not suri_label or suri_conf is None):
        # Check if this is RTSP traffic (port 554) - require even higher confidence
        is_rtsp_traffic = (flow_port == 554)
        
        # ULTRA STRICT: Require 95%+ confidence when Suricata is clean
        # For RTSP, require 97%+ (almost impossible to get false positives)
        required_conf = 0.97 if is_rtsp_traffic else 0.95
        
        if ml_conf >= required_conf and ml_label != "Benign":
            return (ml_label, ml_conf, "ml_model", f"ML ultra high confidence ({ml_conf:.2f}) - Suricata clean")
        
        # Even with heuristics, require very high ML confidence when Suricata is clean
        if heuristic_rule and heuristic_boost >= 0.30 and ml_conf >= 0.92:
            # Only trust if on KNOWN malicious port AND very high ML confidence
            return (
                ml_label if ml_label != "Benign" else "Suspicious",
                min(0.7 + heuristic_boost, 0.90),
                "heuristic_rule",
                f"Heuristic: {heuristic_rule} (ultra high ML confidence required)"
            )
        
        # Suricata clean + ML not ultra confident = definitely benign
        return ("Benign", 0.80, "ml_model", f"Suricata clean + ML confidence ({ml_conf:.2f}) below ultra-strict threshold ({required_conf:.2f})")
    
    # ============================================================
    # CASE 3: No Suricata data available - use ML with normal thresholds
    # ============================================================
    if not suri_label or suri_conf is None:
        # PortScan has very distinctive patterns - lower threshold is safe
        if ml_label == "PortScan" and ml_conf >= ML_PORTSCAN_CONF:
            return (ml_label, ml_conf, "ml_model", "ML PortScan detection")
        
        # Only accept ML threats with VERY high confidence
        if ml_conf >= ML_HIGH_CONF and ml_label != "Benign":
            return (ml_label, ml_conf, "ml_model", "ML very high confidence")
        
        # Heuristic alone needs to be very strong
        if heuristic_rule and heuristic_boost >= 0.25:
            return (
                ml_label if ml_label != "Benign" else heuristic.get("suggested_label", "Suspicious"),
                min(0.5 + heuristic_boost, 0.85),
                "heuristic_rule",
                f"Strong heuristic: {heuristic_rule}"
            )
        
        # Default to benign for safety
        return ("Benign", max(0.6, 1.0 - ml_conf), "ml_model", "ML default to Benign")
    
    # ============================================================
    # CASE 3: Suricata + ML agreement
    # ============================================================
    if suri_label == ml_label:
        boosted = min(max(suri_conf, ml_conf) * BOOST_AGREEMENT, 0.99)
        return (
            suri_label,
            boosted,
            "fusion",
            f"Suricata + ML agree on {suri_label}"
        )
    
    # ============================================================
    # CASE 4: Suricata moderate confidence
    # ============================================================
    if suri_conf and suri_conf >= SURICATA_LOW_CONF:
        suri_priority = LABEL_PRIORITY.get(suri_label, 0)
        ml_priority = LABEL_PRIORITY.get(ml_label, 0)
        
        # Suricata found more severe threat
        if suri_priority > ml_priority:
            return (
                suri_label,
                suri_conf,
                "fusion",
                f"Suricata found higher threat: {suri_label} > {ml_label}"
            )
        
        # ML found more severe threat with high confidence
        if ml_priority > suri_priority and ml_conf >= ML_HIGH_CONF:
            return (
                ml_label,
                ml_conf,
                "fusion",
                f"ML override: {ml_label} ({ml_conf:.2f}) > {suri_label}"
            )
        
        # Similar priority - prefer Suricata (signature-based is more reliable)
        return (
            suri_label,
            suri_conf,
            "fusion",
            f"Conflict: prefer Suricata signature"
        )
    
    # ============================================================
    # CASE 5: Low Suricata confidence - trust ML more
    # ============================================================
    if ml_conf >= ML_HIGH_CONF:
        return (ml_label, ml_conf, "ml_model", "ML high confidence override")
    
    if heuristic_rule:
        effective_conf = min(ml_conf + heuristic_boost, 0.85)
        return (ml_label, effective_conf, "heuristic_rule", f"Heuristic: {heuristic_rule}")
    
    # Default
    if ml_label != "Benign" and ml_conf >= 0.5:
        return (ml_label, ml_conf, "ml_model", "ML moderate confidence")
    
    return ("Benign", 0.5, "fusion", "Default to Benign")


def get_enriched_threats(
    fusion_result: FusionResult,
    suricata_result: Optional[SuricataParseResult]
) -> List[Dict]:
    """Get threats with enriched context from Suricata."""
    threats = []
    
    for detection in fusion_result.detections:
        if detection.final_label in ("Benign", "Unknown"):
            continue
        
        threat_info = detection.to_dict()
        
        # Enrich with additional context
        if suricata_result and detection.suricata_alerts:
            flow_ips = set()
            for alert in detection.suricata_alerts:
                if isinstance(alert, dict):
                    flow_ips.add(alert.get("src_ip", ""))
                    flow_ips.add(alert.get("dest_ip", ""))
            
            # Add DNS context
            related_dns = [
                dns.to_dict() for dns in suricata_result.dns_records
                if dns.src_ip in flow_ips or dns.dest_ip in flow_ips
            ][:3]
            if related_dns:
                threat_info["dns_context"] = related_dns
            
            # Add HTTP context
            related_http = [
                http.to_dict() for http in suricata_result.http_records
                if http.src_ip in flow_ips or http.dest_ip in flow_ips
            ][:3]
            if related_http:
                threat_info["http_context"] = related_http
        
        threats.append(threat_info)
    
    return threats


if __name__ == "__main__":
    print("=" * 60)
    print("Suricata-First Fusion Engine")
    print("=" * 60)
    print("\nPipeline Flow:")
    print("  1. Suricata IDS → Signature detection")
    print("  2. If HIGH confidence → Trust Suricata")
    print("  3. If LOW/NO detection → Run ML + Heuristics")
    print("  4. Fusion combines results")
    print("\nReady for CCTV/IoT malware detection!")

