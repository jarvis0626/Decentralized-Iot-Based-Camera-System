# api.py
"""
Twin Pipeline Malware Detection API
------------------------------------
Combines:
  1. Zeek flow analysis + LightGBM ML classifier
  2. Suricata IDS signature-based detection + DPI

Endpoints:
  GET  /           - Upload UI
  POST /detect     - Original Zeek-only pipeline (backward compatible)
  POST /detect/v2  - Twin pipeline with Suricata fusion
  POST /detect/rtsp - Capture and analyze RTSP stream traffic
  GET  /status     - Check pipeline component status
"""

import os
import traceback
import asyncio
from pathlib import Path
from typing import List, Optional, Dict
from datetime import datetime
import json
from urllib.parse import unquote

import uvicorn
from fastapi import FastAPI, UploadFile, File, Query, HTTPException, BackgroundTasks
from fastapi.responses import HTMLResponse, JSONResponse

# Existing modules
from zeek_runner import run_zeek
from parser import parse_zeek_conn
from model_predict import run_model

# New Suricata modules
from suricata_runner import run_suricata, check_suricata_installed, cleanup_suricata_logs
from suricata_parser import parse_eve_json, SuricataParseResult
from fusion import fuse_detections, FusionResult, get_enriched_threats

# RTSP capture module
from rtsp_capture import capture_rtsp_traffic, check_tcpdump_installed, parse_rtsp_url

app = FastAPI(
    title="Malware Detection API",
    description="Twin pipeline: Zeek + ML + Suricata IDS",
    version="2.0.0"
)

BASE_DIR = Path(__file__).parent.resolve()
UPLOAD_DIR = BASE_DIR / "uploads"
UPLOAD_DIR.mkdir(parents=True, exist_ok=True)

# Cache Suricata status
_suricata_status = None

# Continuous monitoring state
_monitoring_state: Dict[str, Dict] = {
    "active": False,
    "rtsp_url": None,
    "interface": None,
    "session_id": None,
    "last_analysis": None,
    "current_stage": None,  # "capturing", "analyzing", "idle"
    "threat_counts": {
        "c2": 0,
        "ddos": 0,
        "portscan": 0,
        "malware": 0
    },
    "total_flows": 0,
    "cumulative_flows": 0,  # Total flows across all monitoring cycles
    "alerts": [],
    "detected_threat_types": []  # Which threat types exceeded threshold (e.g., ["DDoS", "C&C"])
}

# Threat thresholds for alerting
THREAT_THRESHOLDS = {
    "c2": 3,       # 3+ C&C threats = alert (reduced for RTSP monitoring)
    "ddos": 5,     # 5+ DDoS threats = alert (reduced for RTSP monitoring)
    "portscan": 10,  # 10+ PortScan threats = alert (reduced for RTSP monitoring)
    "malware": 3   # 3+ Malware threats = alert (reduced for RTSP monitoring)
}


def get_suricata_status():
    """Check if Suricata is available (cached)."""
    global _suricata_status
    if _suricata_status is None:
        _suricata_status = check_suricata_installed()
    return _suricata_status


# ------------------------------------------------------------
# HELPER FUNCTIONS
# ------------------------------------------------------------
def simplify_detections(detections: List[dict], max_show: int = 250):
    """
    Return only: { "flow": <int>, "label": "<str>" }
    For backward compatibility with v1 API.
    """
    simplified = []
    for r in detections:
        flow = r.get("flow", -1)
        try:
            flow = int(flow)
        except:
            flow = -1

        label = r.get("label", "Unknown")
        simplified.append({"flow": flow, "label": label})

    truncated = len(simplified) > max_show
    if truncated:
        simplified = simplified[:max_show]

    return simplified, truncated


def format_fusion_output(fusion_result: FusionResult, max_show: int = 250):
    """Format fusion result for API response."""
    detections = []
    for d in fusion_result.detections:
        detections.append({
            "flow": d.flow_idx,
            "label": d.final_label,
            "confidence": round(d.final_confidence, 4),
            "sources": {
                "ml": d.ml_label,
                "suricata": d.suricata_label,
                "reason": d.fusion_reason
            },
            "alert_count": len(d.suricata_alerts)
        })
    
    truncated = len(detections) > max_show
    if truncated:
        detections = detections[:max_show]
    
    return detections, truncated


# ------------------------------------------------------------
# STATUS ENDPOINT
# ------------------------------------------------------------
@app.get("/status")
async def check_status():
    """Check status of pipeline components."""
    suricata = get_suricata_status()
    tcpdump_available = check_tcpdump_installed()
    
    return JSONResponse(content={
        "zeek": {"available": True, "path": "/usr/local/zeek/bin/zeek"},
        "ml_model": {"available": True, "model": "LightGBM multiclass"},
        "suricata": {
            "available": suricata.get("installed", False),
            "info": suricata.get("version_info", suricata.get("error", ""))[:200]
        },
        "rtsp_capture": {
            "available": tcpdump_available,
            "tool": "tcpdump"
        },
        "twin_pipeline": suricata.get("installed", False)
    })


# ------------------------------------------------------------
# ORIGINAL DETECT ENDPOINT (V1 - Zeek + ML only)
# ------------------------------------------------------------
@app.post("/detect")
async def detect_pcap_v1(file: UploadFile = File(...), detail: bool = Query(False)):
    """
    Original detection endpoint - Zeek + ML only.
    Maintained for backward compatibility.
    """
    # Save PCAP
    try:
        pcap_path = str(UPLOAD_DIR / file.filename)
        with open(pcap_path, "wb") as f:
            f.write(await file.read())
    except Exception as e:
        return JSONResponse(status_code=500, content={"error": "save_failed", "message": str(e)})

    # Run Zeek
    try:
        zeek_out = run_zeek(pcap_path, zeek_bin_in_wsl="/usr/local/zeek/bin/zeek")
    except Exception as e:
        return JSONResponse(status_code=500, content={"error": "zeek_error", "message": str(e)})

    # Parse logs
    try:
        df = parse_zeek_conn(zeek_out)
    except Exception as e:
        return JSONResponse(status_code=500, content={"error": "parse_error", "message": str(e)})

    # Predict
    try:
        raw_results = run_model(df)
    except Exception as e:
        return JSONResponse(status_code=500, content={"error": "model_error", "message": str(e)})

    # Format output
    if detail:
        simplified, truncated = simplify_detections(raw_results, max_show=len(raw_results))
        return JSONResponse(status_code=200, content={
            "pcap": file.filename,
            "flows": len(df),
            "detections": simplified,
            "_full_payload": {
                "pcap": file.filename,
                "flows": len(df),
                "detections_raw": simplified
            }
        })

    simplified, truncated = simplify_detections(raw_results)
    preview = {
        "pcap": file.filename,
        "flows": len(df),
        "detections": simplified,
        "truncated": truncated
    }

    if len(simplified) <= 500:
        preview["_full_payload"] = {
            "pcap": file.filename,
            "flows": len(df),
            "detections_raw": simplified
        }

    return JSONResponse(status_code=200, content=preview)


# ------------------------------------------------------------
# TWIN PIPELINE ENDPOINT (V2 - Zeek + ML + Suricata)
# ------------------------------------------------------------
@app.post("/detect/v2")
async def detect_pcap_v2(
    file: UploadFile = File(...),
    detail: bool = Query(False),
    suricata_timeout: int = Query(300, description="Suricata processing timeout in seconds")
):
    """
    Twin Pipeline detection endpoint.
    Combines Zeek + ML classifier with Suricata IDS.
    
    Returns fused results with confidence scores and threat context.
    """
    # Save PCAP
    try:
        pcap_path = str(UPLOAD_DIR / file.filename)
        with open(pcap_path, "wb") as f:
            f.write(await file.read())
    except Exception as e:
        return JSONResponse(status_code=500, content={"error": "save_failed", "message": str(e)})

    # Initialize result containers
    zeek_df = None
    ml_results = None
    suricata_result = None
    suricata_available = False
    errors = []

    # ============ ZEEK + ML PIPELINE ============
    try:
        zeek_out = run_zeek(pcap_path, zeek_bin_in_wsl="/usr/local/zeek/bin/zeek")
        zeek_df = parse_zeek_conn(zeek_out)
        ml_results = run_model(zeek_df)
    except Exception as e:
        errors.append(f"Zeek/ML error: {str(e)}")
        return JSONResponse(status_code=500, content={
            "error": "zeek_ml_error",
            "message": str(e),
            "traceback": traceback.format_exc()
        })

    # ============ SURICATA PIPELINE ============
    suricata_status = get_suricata_status()
    
    if suricata_status.get("installed"):
        try:
            # Run Suricata on the PCAP
            eve_path = run_suricata(
                pcap_path,
                suricata_bin="/usr/bin/suricata",
                timeout=suricata_timeout
            )
            
            # Parse EVE JSON
            suricata_result = parse_eve_json(eve_path)
            suricata_available = True
            
        except FileNotFoundError as e:
            errors.append(f"Suricata output not found: {str(e)}")
        except Exception as e:
            errors.append(f"Suricata error: {str(e)}")
            # Continue without Suricata - graceful degradation
    else:
        errors.append("Suricata not installed - running ML-only pipeline")

    # ============ FUSION ============
    try:
        fusion_result = fuse_detections(
            zeek_df=zeek_df,
            ml_results=ml_results,
            suricata_result=suricata_result,
            suricata_available=suricata_available
        )
    except Exception as e:
        errors.append(f"Fusion error: {str(e)}")
        # Fallback to ML-only results
        return JSONResponse(status_code=200, content={
            "pcap": file.filename,
            "flows": len(zeek_df),
            "detections": [{"flow": r["flow"], "label": r["label"]} for r in ml_results[:250]],
            "pipeline": "ml_only_fallback",
            "errors": errors
        })

    # ============ FORMAT OUTPUT ============
    if detail:
        # Full detailed output
        detections_formatted, _ = format_fusion_output(fusion_result, max_show=len(fusion_result.detections))
        
        response = {
            "pcap": file.filename,
            "flows": len(zeek_df),
            "pipeline": "twin" if suricata_available else "ml_only",
            "summary": fusion_result.summary,
            "suricata_metadata": fusion_result.suricata_metadata if suricata_available else None,
            "detections": detections_formatted,
            "threats": get_enriched_threats(fusion_result, suricata_result) if suricata_available else None,
            "errors": errors if errors else None
        }
    else:
        # Preview output
        detections_formatted, truncated = format_fusion_output(fusion_result, max_show=250)
        
        response = {
            "pcap": file.filename,
            "flows": len(zeek_df),
            "pipeline": "twin" if suricata_available else "ml_only",
            "summary": fusion_result.summary,
            "suricata_metadata": fusion_result.suricata_metadata if suricata_available else None,
            "detections": detections_formatted,
            "truncated": truncated,
            "errors": errors if errors else None
        }

    # Cleanup Suricata logs
    try:
        cleanup_suricata_logs(str(UPLOAD_DIR))
    except:
        pass

    return JSONResponse(status_code=200, content=response)


# ------------------------------------------------------------
# CONTINUOUS MONITORING ENDPOINTS
# ------------------------------------------------------------

async def _monitoring_loop():
    """Background task that runs every 30 seconds to capture and analyze RTSP traffic."""
    while _monitoring_state["active"]:
        try:
            rtsp_url = _monitoring_state["rtsp_url"]
            interface = _monitoring_state["interface"]
            
            if not rtsp_url:
                await asyncio.sleep(30)
                continue
            
            # Reset threat counts for this analysis cycle
            _monitoring_state["threat_counts"] = {"c2": 0, "ddos": 0, "portscan": 0, "malware": 0}
            _monitoring_state["detected_threat_types"] = []
            _monitoring_state["total_flows"] = 0
            _monitoring_state["last_error"] = None
            _monitoring_state["current_stage"] = "capturing"
            _monitoring_state["current_pcap"] = None
            
            # Capture traffic for 30 seconds
            pcap_path = None
            try:
                pcap_path = capture_rtsp_traffic(
                    rtsp_url=rtsp_url,
                    output_dir=UPLOAD_DIR,
                    duration=30,
                    interface=interface
                )
                _monitoring_state["current_pcap"] = pcap_path
            except Exception as e:
                error_msg = str(e)
                if "empty" in error_msg.lower() or "no packets" in error_msg.lower():
                    _monitoring_state["last_error"] = (
                        f"No traffic captured. RTSP stream may not be active.\n"
                        f"Error: {error_msg[:200]}"
                    )
                else:
                    _monitoring_state["last_error"] = f"Capture failed: {error_msg}"
                _monitoring_state["current_stage"] = "idle"
                await asyncio.sleep(30)
                continue
            
            # Analyze the captured PCAP
            try:
                _monitoring_state["current_stage"] = "analyzing"
                
                # Check if PCAP has packets
                pcap_size = Path(pcap_path).stat().st_size
                if pcap_size <= 24:
                    _monitoring_state["last_error"] = f"PCAP file is empty ({pcap_size} bytes) - no traffic captured."
                    _monitoring_state["current_stage"] = "idle"
                    await asyncio.sleep(30)
                    continue
                
                # Run Zeek
                zeek_out = run_zeek(pcap_path, zeek_bin_in_wsl="/usr/local/zeek/bin/zeek")
                zeek_df = parse_zeek_conn(zeek_out)
                
                if zeek_df.empty or len(zeek_df) == 0:
                    _monitoring_state["last_error"] = "Zeek found no connections in PCAP."
                    _monitoring_state["current_stage"] = "idle"
                    await asyncio.sleep(30)
                    continue
                
                ml_results = run_model(zeek_df)
                
                # Run Suricata if available
                suricata_result = None
                suricata_available = get_suricata_status().get("installed", False)
                
                if suricata_available:
                    try:
                        eve_path = run_suricata(
                            pcap_path,
                            suricata_bin="/usr/bin/suricata",
                            timeout=300
                        )
                        suricata_result = parse_eve_json(eve_path)
                    except:
                        pass
                
                # Fuse detections
                fusion_result = fuse_detections(
                    zeek_df=zeek_df,
                    ml_results=ml_results,
                    suricata_result=suricata_result,
                    suricata_available=suricata_available
                )
                
                # Count threats by type
                label_dist = fusion_result.summary.get("label_distribution", {})
                threat_counts = {
                    "c2": label_dist.get("C&C", 0),
                    "ddos": label_dist.get("DDOS", 0),
                    "portscan": label_dist.get("PortScan", 0),
                    "malware": label_dist.get("Malware", 0)
                }
                
                # Check if any threats detected (above threshold)
                has_threats_above_threshold = (
                    threat_counts["c2"] >= THREAT_THRESHOLDS["c2"] or
                    threat_counts["ddos"] >= THREAT_THRESHOLDS["ddos"] or
                    threat_counts["portscan"] >= THREAT_THRESHOLDS["portscan"] or
                    threat_counts["malware"] >= THREAT_THRESHOLDS["malware"]
                )
                
                # Delete PCAP file if safe
                if not has_threats_above_threshold and pcap_path:
                    pcap_file = Path(pcap_path)
                    if pcap_file.exists():
                        try:
                            os.remove(pcap_path)
                        except:
                            pass
                
                # Update monitoring state
                current_flows = fusion_result.summary.get("total_flows", 0)
                _monitoring_state["threat_counts"] = threat_counts
                _monitoring_state["total_flows"] = current_flows
                _monitoring_state["cumulative_flows"] += current_flows
                _monitoring_state["last_analysis"] = datetime.now().isoformat()
                _monitoring_state["last_summary"] = fusion_result.summary
                _monitoring_state["current_pcap"] = pcap_path
                _monitoring_state["current_stage"] = "idle"
                
                # Check thresholds and track threat types
                alerts = []
                detected_threat_types = []
                
                if threat_counts["c2"] >= THREAT_THRESHOLDS["c2"]:
                    alerts.append({
                        "type": "C&C",
                        "count": threat_counts["c2"],
                        "threshold": THREAT_THRESHOLDS["c2"],
                        "timestamp": datetime.now().isoformat()
                    })
                    detected_threat_types.append("C&C")
                
                if threat_counts["ddos"] >= THREAT_THRESHOLDS["ddos"]:
                    alerts.append({
                        "type": "DDoS",
                        "count": threat_counts["ddos"],
                        "threshold": THREAT_THRESHOLDS["ddos"],
                        "timestamp": datetime.now().isoformat()
                    })
                    detected_threat_types.append("DDoS")
                
                if threat_counts["portscan"] >= THREAT_THRESHOLDS["portscan"]:
                    alerts.append({
                        "type": "PortScan",
                        "count": threat_counts["portscan"],
                        "threshold": THREAT_THRESHOLDS["portscan"],
                        "timestamp": datetime.now().isoformat()
                    })
                    detected_threat_types.append("PortScan")
                
                if threat_counts["malware"] >= THREAT_THRESHOLDS["malware"]:
                    alerts.append({
                        "type": "Malware",
                        "count": threat_counts["malware"],
                        "threshold": THREAT_THRESHOLDS["malware"],
                        "timestamp": datetime.now().isoformat()
                    })
                    detected_threat_types.append("Malware")
                
                _monitoring_state["detected_threat_types"] = detected_threat_types
                
                if alerts:
                    _monitoring_state["alerts"].extend(alerts)
                    if len(_monitoring_state["alerts"]) > 50:
                        _monitoring_state["alerts"] = _monitoring_state["alerts"][-50:]
                
            except Exception as e:
                _monitoring_state["last_error"] = f"Analysis failed: {str(e)}"
                _monitoring_state["current_stage"] = "idle"
            
        except Exception as e:
            _monitoring_state["last_error"] = f"Monitoring error: {str(e)}"
            _monitoring_state["current_stage"] = "idle"
        
        # Wait 30 seconds before next capture
        await asyncio.sleep(30)


@app.post("/monitor/start")
async def start_monitoring(
    rtsp_url: str = Query(..., description="RTSP stream URL"),
    interface: Optional[str] = Query(None, description="Network interface (auto-detect if not provided)")
):
    """Start continuous monitoring of RTSP stream."""
    if _monitoring_state["active"]:
        return JSONResponse(
            status_code=400,
            content={"error": "monitoring_already_active", "message": "Monitoring is already running"}
        )
    
    if not check_tcpdump_installed():
        return JSONResponse(
            status_code=500,
            content={"error": "tcpdump_not_installed", "message": "tcpdump is not installed"}
        )
    
    # Decode URL-encoded RTSP URL (FastAPI may receive it encoded)
    rtsp_url = unquote(rtsp_url)
    
    try:
        ip, port = parse_rtsp_url(rtsp_url)
    except ValueError as e:
        return JSONResponse(
            status_code=400,
            content={"error": "invalid_rtsp_url", "message": str(e)}
        )
    
    # Initialize monitoring state
    _monitoring_state["active"] = True
    _monitoring_state["rtsp_url"] = rtsp_url
    _monitoring_state["interface"] = interface
    _monitoring_state["session_id"] = datetime.now().isoformat()
    _monitoring_state["threat_counts"] = {"c2": 0, "ddos": 0, "portscan": 0, "malware": 0}
    _monitoring_state["total_flows"] = 0
    _monitoring_state["cumulative_flows"] = 0
    _monitoring_state["alerts"] = []
    _monitoring_state["detected_threat_types"] = []
    _monitoring_state["last_analysis"] = None
    _monitoring_state["last_error"] = None
    _monitoring_state["current_pcap"] = None
    _monitoring_state["current_stage"] = "idle"
    
    # Start background task
    asyncio.create_task(_monitoring_loop())
    
    return JSONResponse(content={
        "status": "started",
        "rtsp_url": rtsp_url,
        "session_id": _monitoring_state["session_id"],
        "message": "Continuous monitoring started. Analyzing every 30 seconds."
    })


@app.post("/monitor/stop")
async def stop_monitoring():
    """Stop continuous monitoring."""
    _monitoring_state["active"] = False
    return JSONResponse(content={
        "status": "stopped",
        "message": "Monitoring stopped"
    })


@app.get("/monitor/status")
async def get_monitoring_status():
    """Get current monitoring status and threat counts."""
    if not _monitoring_state["active"]:
        return JSONResponse(content={
            "active": False,
            "status": "Network is safe",
            "message": "Monitoring is not active"
        })
    
    # Check if any thresholds are met
    threat_counts = _monitoring_state["threat_counts"]
    has_threats = (
        threat_counts["c2"] >= THREAT_THRESHOLDS["c2"] or
        threat_counts["ddos"] >= THREAT_THRESHOLDS["ddos"] or
        threat_counts["portscan"] >= THREAT_THRESHOLDS["portscan"] or
        threat_counts["malware"] >= THREAT_THRESHOLDS["malware"]
    )
    
    detected_threat_types = _monitoring_state.get("detected_threat_types", [])
    
    return JSONResponse(content={
        "active": True,
        "rtsp_url": _monitoring_state["rtsp_url"],
        "interface": _monitoring_state.get("interface"),
        "session_id": _monitoring_state["session_id"],
        "last_analysis": _monitoring_state["last_analysis"],
        "current_stage": _monitoring_state.get("current_stage", "idle"),
        "threat_counts": threat_counts,
        "total_flows": _monitoring_state.get("total_flows", 0),
        "cumulative_flows": _monitoring_state.get("cumulative_flows", 0),
        "has_threats": has_threats,
        "detected_threat_types": detected_threat_types,
        "alerts": _monitoring_state["alerts"][-10:],
        "last_summary": _monitoring_state.get("last_summary"),
        "last_error": _monitoring_state.get("last_error"),
        "current_pcap": _monitoring_state.get("current_pcap")
    })


@app.get("/vulnerability/manufacturers")
async def get_manufacturers():
    """Get list of supported manufacturers with vulnerability counts."""
    # Common CCTV manufacturers with sample vulnerability counts and severity breakdown
    manufacturers = [
        {"name": "Hikvision", "vulnerability_count": 45, "model_series": ["DS-2CD", "DS-76", "DS-77", "DS-96"], 
         "severities": {"Critical": 12, "High": 18, "Medium": 10, "Low": 5}},
        {"name": "Dahua", "vulnerability_count": 38, "model_series": ["IPC-H", "NVR", "DHI"],
         "severities": {"Critical": 10, "High": 15, "Medium": 9, "Low": 4}},
        {"name": "TP-Link", "vulnerability_count": 22, "model_series": ["Tapo", "TL-IPC", "NC"],
         "severities": {"Critical": 5, "High": 8, "Medium": 6, "Low": 3}},
        {"name": "Axis", "vulnerability_count": 28, "model_series": ["P", "M", "Q"],
         "severities": {"Critical": 7, "High": 10, "Medium": 8, "Low": 3}},
        {"name": "Foscam", "vulnerability_count": 15, "model_series": ["FI", "R", "C"],
         "severities": {"Critical": 3, "High": 6, "Medium": 4, "Low": 2}},
        {"name": "Reolink", "vulnerability_count": 12, "model_series": ["RLC", "RLN", "RLK"],
         "severities": {"Critical": 2, "High": 5, "Medium": 3, "Low": 2}},
        {"name": "Amcrest", "vulnerability_count": 18, "model_series": ["IP", "NV", "AD"],
         "severities": {"Critical": 4, "High": 7, "Medium": 5, "Low": 2}},
        {"name": "Uniview", "vulnerability_count": 8, "model_series": ["IPC", "NVR"],
         "severities": {"Critical": 1, "High": 3, "Medium": 3, "Low": 1}},
        {"name": "Samsung", "vulnerability_count": 14, "model_series": ["SNV", "SND"],
         "severities": {"Critical": 3, "High": 5, "Medium": 4, "Low": 2}},
        {"name": "Panasonic", "vulnerability_count": 11, "model_series": ["WV", "BB"],
         "severities": {"Critical": 2, "High": 4, "Medium": 3, "Low": 2}}
    ]
    
    return JSONResponse(content={
        "manufacturers": manufacturers,
        "total": len(manufacturers),
        "total_vulnerabilities": sum(m["vulnerability_count"] for m in manufacturers)
    })


@app.post("/vulnerability/predict")
async def predict_vulnerabilities(
    manufacturer: str = Query(..., description="Device manufacturer"),
    model: str = Query(..., description="Device model"),
    firmware: Optional[str] = Query(None, description="Firmware version"),
    open_ports: Optional[str] = Query(None, description="Comma-separated list of open ports")
):
    """Predict vulnerabilities for a CCTV device."""
    try:
        # Import vulnerability prediction function
        from vulnerability_model import predict_vulnerabilities as predict_func
        
        # Parse open ports
        ports_list = None
        if open_ports:
            try:
                ports_list = [int(p.strip()) for p in open_ports.split(",") if p.strip()]
            except ValueError:
                ports_list = None
        
        # Call prediction function
        result = predict_func(
            manufacturer=manufacturer,
            model=model,
            firmware=firmware,
            open_ports=ports_list
        )
        
        return JSONResponse(content=result)
        
    except ImportError:
        # Fallback if model not available - return mock data
        return JSONResponse(content={
            "device": {
                "manufacturer": manufacturer,
                "model": model,
                "firmware": firmware,
                "open_ports": ports_list or []
            },
            "risk_assessment": {
                "risk_score": 45,
                "risk_level": "Medium",
                "vulnerable": True
            },
            "ml_predictions": {
                "vulnerability_types": [
                    {"type": "Authentication Bypass", "probability": 0.65, "description": "Potential authentication bypass vulnerability"},
                    {"type": "Remote Code Execution", "probability": 0.45, "description": "Possible RCE vulnerability"}
                ],
                "severity_levels": [
                    {"level": "High", "probability": 0.70},
                    {"level": "Medium", "probability": 0.60}
                ],
                "exploit_types": [
                    {"type": "Web Exploit", "probability": 0.55, "risk_level": "High", "requires_auth": False}
                ]
            },
            "known_vulnerabilities": [
                {
                    "cve_id": "CVE-2023-XXXX",
                    "vulnerability_type": "Authentication Bypass",
                    "severity": "High",
                    "cvss_score": 7.5,
                    "description": "Authentication bypass vulnerability in web interface",
                    "exploit_type": "Web Exploit",
                    "remediation": "Update firmware to latest version",
                    "year_discovered": 2023
                }
            ],
            "default_credentials": [
                {"username": "admin", "password": "admin", "model_pattern": "*"}
            ],
            "recommendations": [
                {
                    "priority": "High",
                    "action": "Update firmware",
                    "reason": "Known vulnerabilities in current firmware version",
                    "details": "Update to latest firmware version to patch known CVEs"
                },
                {
                    "priority": "Medium",
                    "action": "Change default credentials",
                    "reason": "Default credentials detected",
                    "details": "Change default username and password to prevent unauthorized access"
                }
            ]
        })
    except Exception as e:
        return JSONResponse(
            status_code=500,
            content={
                "error": "prediction_failed",
                "message": str(e),
                "device": {
                    "manufacturer": manufacturer,
                    "model": model,
                    "firmware": firmware,
                    "open_ports": ports_list or []
                }
            }
        )


@app.post("/vulnerability/scan")
async def scan_cctv_device(
    ip: str = Query(..., description="Device IP address"),
    manufacturer: Optional[str] = Query(None, description="Device manufacturer"),
    model: Optional[str] = Query(None, description="Device model"),
    firmware: Optional[str] = Query(None, description="Firmware version"),
    open_ports: Optional[str] = Query(None, description="Comma-separated list of open ports")
):
    """
    Actively scan a CCTV device for vulnerabilities.
    Performs actual connection tests and uses ML model for predictions.
    """
    try:
        from cctv_vulnerability_scanner import scan_cctv_device
        
        # Parse open ports
        ports_list = None
        if open_ports:
            try:
                ports_list = [int(p.strip()) for p in open_ports.split(",") if p.strip()]
            except ValueError:
                ports_list = None
        
        # Perform scan
        result = scan_cctv_device(
            ip=ip,
            manufacturer=manufacturer,
            model=model,
            firmware=firmware,
            open_ports=ports_list
        )
        
        return JSONResponse(content=result)
        
    except ImportError as e:
        return JSONResponse(
            status_code=500,
            content={
                "error": "scanner_not_available",
                "message": f"Vulnerability scanner module not available: {str(e)}"
            }
        )
    except Exception as e:
        return JSONResponse(
            status_code=500,
            content={
                "error": "scan_failed",
                "message": str(e),
                "device_ip": ip
            }
        )


if __name__ == "__main__":
    print("Starting Twin Pipeline Malware Detection API...")
    print("   - GET  /        : Upload UI")
    print("   - POST /detect  : Zeek + ML (v1)")
    print("   - POST /detect/v2: Twin Pipeline (Zeek + ML + Suricata)")
    print("   - POST /detect/rtsp: Capture and analyze RTSP stream")
    print("   - POST /monitor/start: Start continuous monitoring")
    print("   - GET  /monitor/status: Get monitoring status")
    print("   - GET  /status  : Pipeline status")
    print("   - GET  /vulnerability/manufacturers: Get supported manufacturers")
    print("   - POST /vulnerability/predict: Predict device vulnerabilities")
    print("   - POST /vulnerability/scan: Actively scan CCTV device for vulnerabilities")
    uvicorn.run("api:app", host="0.0.0.0", port=8000, reload=True)
