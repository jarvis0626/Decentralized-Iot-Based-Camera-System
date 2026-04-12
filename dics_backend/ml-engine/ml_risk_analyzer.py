"""
ML Risk Analyzer with False Positive Detection
==============================================
Enhanced ML model analysis that:
1. Analyzes device data from Masscan + Nmap
2. Detects false positives based on confidence thresholds
3. Provides comprehensive risk analysis
4. Filters uncertain predictions
"""

import numpy as np
from typing import Dict, List, Optional
from vulnerability_model import predict_vulnerabilities, get_predictor

# Confidence thresholds for false positive detection
CONFIDENCE_THRESHOLD = 0.6  # Above this = confirmed vulnerability
FALSE_POSITIVE_THRESHOLD = 0.3  # Below this = likely false positive
UNCERTAIN_THRESHOLD = 0.4  # Between thresholds = uncertain


def analyze_device_risk(manufacturer: str, model: str, firmware: str = None,
                       open_ports: List[int] = None, device_details: Dict = None) -> Dict:
    """
    Comprehensive risk analysis using ML model with false positive detection.
    
    Args:
        manufacturer: Device manufacturer
        model: Device model
        firmware: Firmware version
        open_ports: List of open ports
        device_details: Additional device details from Masscan/Nmap
    
    Returns:
        Comprehensive risk analysis with false positive filtering
    """
    # Get ML predictions
    ml_predictions = predict_vulnerabilities(
        manufacturer=manufacturer,
        model=model,
        firmware=firmware,
        open_ports=open_ports
    )
    
    # Extract predictions
    vuln_type_predictions = ml_predictions.get("ml_predictions", {}).get("vulnerability_types", [])
    severity_predictions = ml_predictions.get("ml_predictions", {}).get("severity_levels", [])
    exploit_predictions = ml_predictions.get("ml_predictions", {}).get("exploit_types", [])
    known_vulns = ml_predictions.get("known_vulnerabilities", [])
    
    # Calculate overall confidence
    overall_confidence = calculate_overall_confidence(vuln_type_predictions, severity_predictions)
    
    # Filter false positives
    filtered_results = filter_false_positives(
        vuln_type_predictions,
        severity_predictions,
        exploit_predictions,
        known_vulns,
        overall_confidence,
        device_details
    )
    
    # Calculate risk analysis
    risk_analysis = calculate_risk_analysis(
        filtered_results,
        ml_predictions.get("risk_assessment", {}),
        open_ports,
        device_details
    )
    
    return {
        "ml_predictions": ml_predictions,
        "overall_confidence": overall_confidence,
        "filtered_results": filtered_results,
        "risk_analysis": risk_analysis,
        "device_details": device_details or {}
    }


def calculate_overall_confidence(vuln_types: List[Dict], severities: List[Dict]) -> float:
    """Calculate overall ML model confidence."""
    if not vuln_types and not severities:
        return 0.0
    
    total_confidence = 0.0
    count = 0
    
    for pred in vuln_types:
        total_confidence += pred.get("probability", 0.0)
        count += 1
    
    for pred in severities:
        total_confidence += pred.get("probability", 0.0)
        count += 1
    
    return total_confidence / count if count > 0 else 0.0


def filter_false_positives(vuln_types: List[Dict], severities: List[Dict],
                           exploits: List[Dict], known_vulns: List[Dict],
                           overall_confidence: float, device_details: Dict = None) -> Dict:
    """
    Filter false positives based on ML confidence and device details.
    
    Returns:
        Dictionary with confirmed_vulnerabilities, false_positives, and uncertain
    """
    confirmed = []
    false_positives = []
    uncertain = []
    
    # Process vulnerability type predictions
    for vuln in vuln_types:
        prob = vuln.get("probability", 0.0)
        
        if prob >= CONFIDENCE_THRESHOLD and overall_confidence >= 0.5:
            # High confidence - confirmed
            vuln_copy = vuln.copy()
            vuln_copy["status"] = "confirmed"
            vuln_copy["confidence"] = prob
            confirmed.append(vuln_copy)
        elif prob < FALSE_POSITIVE_THRESHOLD or overall_confidence < 0.3:
            # Low confidence - false positive
            vuln_copy = vuln.copy()
            vuln_copy["status"] = "false_positive"
            vuln_copy["confidence"] = prob
            vuln_copy["reason"] = "Low ML confidence or insufficient device data"
            false_positives.append(vuln_copy)
        else:
            # Medium confidence - uncertain
            vuln_copy = vuln.copy()
            vuln_copy["status"] = "uncertain"
            vuln_copy["confidence"] = prob
            vuln_copy["reason"] = "Medium confidence - requires manual review"
            uncertain.append(vuln_copy)
    
    # Process known CVEs (these are confirmed if device details match)
    for cve in known_vulns:
        # Known CVEs are confirmed if we have manufacturer info
        if device_details and device_details.get("manufacturer") and \
           device_details.get("manufacturer") != "Unknown":
            cve_copy = cve.copy()
            cve_copy["status"] = "confirmed"
            cve_copy["confidence"] = 0.95  # High confidence for known CVEs
            confirmed.append(cve_copy)
        else:
            cve_copy = cve.copy()
            cve_copy["status"] = "uncertain"
            cve_copy["confidence"] = 0.5
            cve_copy["reason"] = "Device manufacturer/model not fully identified"
            uncertain.append(cve_copy)
    
    return {
        "confirmed_vulnerabilities": confirmed,
        "false_positives": false_positives,
        "uncertain_vulnerabilities": uncertain,
        "confidence_threshold": CONFIDENCE_THRESHOLD,
        "false_positive_threshold": FALSE_POSITIVE_THRESHOLD
    }


def calculate_risk_analysis(filtered_results: Dict, risk_assessment: Dict,
                           open_ports: List[int] = None, device_details: Dict = None) -> Dict:
    """Calculate comprehensive risk analysis."""
    confirmed = filtered_results.get("confirmed_vulnerabilities", [])
    
    risk_score = 0
    severity_counts = {"Critical": 0, "High": 0, "Medium": 0, "Low": 0}
    
    # Calculate risk from confirmed vulnerabilities
    for vuln in confirmed:
        severity = vuln.get("severity", "Medium")
        severity_counts[severity] = severity_counts.get(severity, 0) + 1
        
        if severity == "Critical":
            risk_score += 25
        elif severity == "High":
            risk_score += 15
        elif severity == "Medium":
            risk_score += 10
        else:
            risk_score += 5
        
        # Add CVSS score if available
        if "cvss_score" in vuln:
            risk_score += int(vuln["cvss_score"] * 2)
    
    # Factor in ML risk score
    ml_risk = risk_assessment.get("risk_score", 0)
    if isinstance(ml_risk, (int, float)):
        risk_score = max(risk_score, int(ml_risk))
    
    # Factor in device characteristics
    if open_ports:
        if 23 in open_ports:  # Telnet
            risk_score += 10
        if 554 in open_ports and 80 not in open_ports:  # RTSP without web
            risk_score += 5
        if len(open_ports) > 5:  # Many open ports
            risk_score += 5
    
    # Cap at 100
    risk_score = min(risk_score, 100)
    
    # Determine risk level
    if risk_score >= 80:
        risk_level = "Critical"
    elif risk_score >= 60:
        risk_level = "High"
    elif risk_score >= 40:
        risk_level = "Medium"
    elif risk_score >= 20:
        risk_level = "Low"
    else:
        risk_level = "Minimal"
    
    return {
        "final_risk_score": risk_score,
        "risk_level": risk_level,
        "severity_breakdown": severity_counts,
        "total_confirmed_vulnerabilities": len(confirmed),
        "ml_risk_score": ml_risk,
        "risk_factors": [
            {"factor": "Confirmed Vulnerabilities", "impact": len(confirmed) * 10},
            {"factor": "ML Risk Score", "impact": ml_risk},
            {"factor": "Open Ports", "impact": len(open_ports) if open_ports else 0}
        ]
    }


if __name__ == "__main__":
    # Test the analyzer
    result = analyze_device_risk(
        manufacturer="Hikvision",
        model="DS-2CD2142FWD-I",
        firmware="V5.4.5",
        open_ports=[80, 443, 554],
        device_details={
            "manufacturer": "Hikvision",
            "model": "DS-2CD2142FWD-I",
            "port_count": 3
        }
    )
    
    print("\n" + "="*60)
    print("ML RISK ANALYSIS RESULTS")
    print("="*60)
    print(f"Overall Confidence: {result['overall_confidence']:.2%}")
    print(f"Final Risk Score: {result['risk_analysis']['final_risk_score']}/100")
    print(f"Risk Level: {result['risk_analysis']['risk_level']}")
    print(f"Confirmed Vulnerabilities: {len(result['filtered_results']['confirmed_vulnerabilities'])}")
    print(f"False Positives Filtered: {len(result['filtered_results']['false_positives'])}")
    print(f"Uncertain: {len(result['filtered_results']['uncertain_vulnerabilities'])}")


