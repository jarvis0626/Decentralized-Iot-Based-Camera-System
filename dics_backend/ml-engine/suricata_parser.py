# suricata_parser.py
"""
Suricata EVE JSON Parser
------------------------
Parses Suricata's eve.json log file to extract:
  - Alerts (signature-based detections)
  - DNS queries/responses
  - HTTP requests/responses
  - TLS handshake info
  - Flow metadata
  - Anomalies
  - File info (hashes, types)
"""

import json
from pathlib import Path
from typing import List, Dict, Any, Optional, Tuple
from collections import defaultdict
from dataclasses import dataclass, field, asdict
import re


@dataclass
class SuricataAlert:
    """Represents a Suricata signature alert."""
    timestamp: str
    src_ip: str
    src_port: int
    dest_ip: str
    dest_port: int
    proto: str
    signature_id: int
    signature: str
    category: str
    severity: int
    action: str = "allowed"
    flow_id: Optional[int] = None
    
    def to_dict(self) -> dict:
        return asdict(self)


@dataclass
class SuricataFlow:
    """Represents a Suricata flow record."""
    timestamp: str
    flow_id: int
    src_ip: str
    src_port: int
    dest_ip: str
    dest_port: int
    proto: str
    app_proto: str = ""
    bytes_toserver: int = 0
    bytes_toclient: int = 0
    pkts_toserver: int = 0
    pkts_toclient: int = 0
    state: str = ""
    reason: str = ""
    
    def to_dict(self) -> dict:
        return asdict(self)


@dataclass
class SuricataDNS:
    """Represents a DNS query/response from Suricata."""
    timestamp: str
    src_ip: str
    dest_ip: str
    query: str
    query_type: str = "A"
    rcode: str = ""
    answers: List[str] = field(default_factory=list)
    flow_id: Optional[int] = None
    
    def to_dict(self) -> dict:
        return asdict(self)


@dataclass  
class SuricataHTTP:
    """Represents an HTTP transaction from Suricata."""
    timestamp: str
    src_ip: str
    dest_ip: str
    hostname: str
    url: str
    method: str = "GET"
    status: int = 0
    user_agent: str = ""
    content_type: str = ""
    length: int = 0
    flow_id: Optional[int] = None
    
    def to_dict(self) -> dict:
        return asdict(self)


@dataclass
class SuricataTLS:
    """Represents a TLS handshake from Suricata."""
    timestamp: str
    src_ip: str
    dest_ip: str
    sni: str  # Server Name Indication
    version: str = ""
    subject: str = ""
    issuer: str = ""
    ja3_hash: str = ""
    ja3s_hash: str = ""
    flow_id: Optional[int] = None
    
    def to_dict(self) -> dict:
        return asdict(self)


@dataclass
class SuricataFileInfo:
    """Represents file extraction info from Suricata."""
    timestamp: str
    src_ip: str
    dest_ip: str
    filename: str
    magic: str = ""
    md5: str = ""
    sha256: str = ""
    size: int = 0
    stored: bool = False
    flow_id: Optional[int] = None
    
    def to_dict(self) -> dict:
        return asdict(self)


@dataclass
class SuricataParseResult:
    """Complete parsed result from eve.json."""
    alerts: List[SuricataAlert] = field(default_factory=list)
    flows: List[SuricataFlow] = field(default_factory=list)
    dns_records: List[SuricataDNS] = field(default_factory=list)
    http_records: List[SuricataHTTP] = field(default_factory=list)
    tls_records: List[SuricataTLS] = field(default_factory=list)
    file_infos: List[SuricataFileInfo] = field(default_factory=list)
    stats: Dict[str, int] = field(default_factory=dict)
    
    def to_dict(self) -> dict:
        return {
            "alerts": [a.to_dict() for a in self.alerts],
            "flows": [f.to_dict() for f in self.flows],
            "dns_records": [d.to_dict() for d in self.dns_records],
            "http_records": [h.to_dict() for h in self.http_records],
            "tls_records": [t.to_dict() for t in self.tls_records],
            "file_infos": [f.to_dict() for f in self.file_infos],
            "stats": self.stats
        }
    
    def summary(self) -> dict:
        """Return a summary of what was parsed."""
        # Count only REAL alerts (severity 1-2, not protocol anomalies)
        real_alerts = [a for a in self.alerts if a.severity <= 2 and not is_protocol_anomaly(a)]
        
        return {
            "total_alerts": len(self.alerts),
            "real_threat_alerts": len(real_alerts),
            "total_flows": len(self.flows),
            "total_dns": len(self.dns_records),
            "total_http": len(self.http_records),
            "total_tls": len(self.tls_records),
            "total_files": len(self.file_infos),
            "alert_categories": self._count_alert_categories(),
            "severity_breakdown": self._count_severities(),
            "unique_signatures": len(set(a.signature_id for a in self.alerts))
        }
    
    def _count_alert_categories(self) -> Dict[str, int]:
        counts = defaultdict(int)
        for a in self.alerts:
            counts[a.category] += 1
        return dict(counts)
    
    def _count_severities(self) -> Dict[str, int]:
        counts = defaultdict(int)
        for a in self.alerts:
            sev_name = {1: "high", 2: "medium", 3: "low"}.get(a.severity, "unknown")
            counts[sev_name] += 1
        return dict(counts)


def parse_eve_json(eve_path: str) -> SuricataParseResult:
    """
    Parse Suricata eve.json file.
    
    Args:
        eve_path: Path to eve.json file
        
    Returns:
        SuricataParseResult containing all parsed data
    """
    result = SuricataParseResult()
    eve_file = Path(eve_path)
    
    if not eve_file.exists():
        raise FileNotFoundError(f"EVE JSON not found: {eve_path}")
    
    stats = {
        "total_lines": 0,
        "parse_errors": 0,
        "event_types": defaultdict(int)
    }
    
    with open(eve_file, "r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            stats["total_lines"] += 1
            line = line.strip()
            if not line:
                continue
                
            try:
                event = json.loads(line)
            except json.JSONDecodeError:
                stats["parse_errors"] += 1
                continue
            
            event_type = event.get("event_type", "")
            stats["event_types"][event_type] += 1
            
            # Parse based on event type
            if event_type == "alert":
                alert = _parse_alert(event)
                if alert:
                    result.alerts.append(alert)
                    
            elif event_type == "flow":
                flow = _parse_flow(event)
                if flow:
                    result.flows.append(flow)
                    
            elif event_type == "dns":
                dns = _parse_dns(event)
                if dns:
                    result.dns_records.append(dns)
                    
            elif event_type == "http":
                http = _parse_http(event)
                if http:
                    result.http_records.append(http)
                    
            elif event_type == "tls":
                tls = _parse_tls(event)
                if tls:
                    result.tls_records.append(tls)
                    
            elif event_type == "fileinfo":
                file_info = _parse_fileinfo(event)
                if file_info:
                    result.file_infos.append(file_info)
    
    result.stats = {
        "total_lines": stats["total_lines"],
        "parse_errors": stats["parse_errors"],
        "event_types": dict(stats["event_types"])
    }
    
    return result


def _parse_alert(event: dict) -> Optional[SuricataAlert]:
    """Parse an alert event."""
    try:
        alert_data = event.get("alert", {})
        return SuricataAlert(
            timestamp=event.get("timestamp", ""),
            src_ip=event.get("src_ip", ""),
            src_port=event.get("src_port", 0),
            dest_ip=event.get("dest_ip", ""),
            dest_port=event.get("dest_port", 0),
            proto=event.get("proto", ""),
            signature_id=alert_data.get("signature_id", 0),
            signature=alert_data.get("signature", ""),
            category=alert_data.get("category", ""),
            severity=alert_data.get("severity", 3),
            action=alert_data.get("action", "allowed"),
            flow_id=event.get("flow_id")
        )
    except Exception:
        return None


def _parse_flow(event: dict) -> Optional[SuricataFlow]:
    """Parse a flow event."""
    try:
        flow_data = event.get("flow", {})
        return SuricataFlow(
            timestamp=event.get("timestamp", ""),
            flow_id=event.get("flow_id", 0),
            src_ip=event.get("src_ip", ""),
            src_port=event.get("src_port", 0),
            dest_ip=event.get("dest_ip", ""),
            dest_port=event.get("dest_port", 0),
            proto=event.get("proto", ""),
            app_proto=event.get("app_proto", ""),
            bytes_toserver=flow_data.get("bytes_toserver", 0),
            bytes_toclient=flow_data.get("bytes_toclient", 0),
            pkts_toserver=flow_data.get("pkts_toserver", 0),
            pkts_toclient=flow_data.get("pkts_toclient", 0),
            state=flow_data.get("state", ""),
            reason=flow_data.get("reason", "")
        )
    except Exception:
        return None


def _parse_dns(event: dict) -> Optional[SuricataDNS]:
    """Parse a DNS event."""
    try:
        dns_data = event.get("dns", {})
        answers = []
        
        # Handle both query and answer records
        if "answers" in dns_data:
            for ans in dns_data.get("answers", []):
                if "rdata" in ans:
                    answers.append(ans["rdata"])
        
        return SuricataDNS(
            timestamp=event.get("timestamp", ""),
            src_ip=event.get("src_ip", ""),
            dest_ip=event.get("dest_ip", ""),
            query=dns_data.get("rrname", dns_data.get("query", "")),
            query_type=dns_data.get("rrtype", dns_data.get("type", "A")),
            rcode=dns_data.get("rcode", ""),
            answers=answers,
            flow_id=event.get("flow_id")
        )
    except Exception:
        return None


def _parse_http(event: dict) -> Optional[SuricataHTTP]:
    """Parse an HTTP event."""
    try:
        http_data = event.get("http", {})
        return SuricataHTTP(
            timestamp=event.get("timestamp", ""),
            src_ip=event.get("src_ip", ""),
            dest_ip=event.get("dest_ip", ""),
            hostname=http_data.get("hostname", ""),
            url=http_data.get("url", ""),
            method=http_data.get("http_method", "GET"),
            status=http_data.get("status", 0),
            user_agent=http_data.get("http_user_agent", ""),
            content_type=http_data.get("http_content_type", ""),
            length=http_data.get("length", 0),
            flow_id=event.get("flow_id")
        )
    except Exception:
        return None


def _parse_tls(event: dict) -> Optional[SuricataTLS]:
    """Parse a TLS event."""
    try:
        tls_data = event.get("tls", {})
        return SuricataTLS(
            timestamp=event.get("timestamp", ""),
            src_ip=event.get("src_ip", ""),
            dest_ip=event.get("dest_ip", ""),
            sni=tls_data.get("sni", ""),
            version=tls_data.get("version", ""),
            subject=tls_data.get("subject", ""),
            issuer=tls_data.get("issuerdn", ""),
            ja3_hash=tls_data.get("ja3", {}).get("hash", "") if isinstance(tls_data.get("ja3"), dict) else "",
            ja3s_hash=tls_data.get("ja3s", {}).get("hash", "") if isinstance(tls_data.get("ja3s"), dict) else "",
            flow_id=event.get("flow_id")
        )
    except Exception:
        return None


def _parse_fileinfo(event: dict) -> Optional[SuricataFileInfo]:
    """Parse a fileinfo event."""
    try:
        file_data = event.get("fileinfo", {})
        return SuricataFileInfo(
            timestamp=event.get("timestamp", ""),
            src_ip=event.get("src_ip", ""),
            dest_ip=event.get("dest_ip", ""),
            filename=file_data.get("filename", ""),
            magic=file_data.get("magic", ""),
            md5=file_data.get("md5", ""),
            sha256=file_data.get("sha256", ""),
            size=file_data.get("size", 0),
            stored=file_data.get("stored", False),
            flow_id=event.get("flow_id")
        )
    except Exception:
        return None


# ============================================================
# THREAT INTELLIGENCE MAPPINGS
# ============================================================

# Known malicious signature categories
MALICIOUS_CATEGORIES = {
    "A Network Trojan was detected",
    "Malware Command and Control Activity Detected",
    "Attempted Administrator Privilege Gain",
    "Attempted User Privilege Gain",
    "Executable code was detected",
    "Potentially Bad Traffic",
    "Attempted Information Leak",
    "Web Application Attack",
    "Trojan",
    "Malware",
    "Command and Control",
    "C2",
    "Botnet",
    "Backdoor",
    "Ransomware",
    "Exploit Kit",
    "Phishing",
    "Crypto Miner",
    "Coinminer"
}

# Patterns in signature names indicating malicious activity
MALICIOUS_SIG_PATTERNS = [
    re.compile(r"trojan", re.I),
    re.compile(r"malware", re.I),
    re.compile(r"c2|c&c|command.?and.?control", re.I),
    re.compile(r"botnet", re.I),
    re.compile(r"backdoor", re.I),
    re.compile(r"ransomware", re.I),
    re.compile(r"exploit", re.I),
    re.compile(r"rat\b", re.I),  # Remote Access Trojan
    re.compile(r"miner|coinminer|crypto", re.I),
    re.compile(r"ddos|flood|amplification", re.I),
    re.compile(r"shellcode", re.I),
    re.compile(r"mirai|okiru|gafgyt|bashlite", re.I),
    re.compile(r"scan|portscan", re.I),
]


def is_protocol_anomaly(alert: SuricataAlert) -> bool:
    """Check if alert is just a protocol anomaly (not a real threat)."""
    sig = alert.signature.lower()
    cat = alert.category.lower()
    
    # Ignore these common false positives
    anomaly_patterns = [
        "suricata stream",
        "suricata http",
        "suricata udp",
        "suricata tcp",
        "suricata applayer",
        "invalid checksum",
        "invalid ack",
        "missing host header",
        "protocol command decode",
    ]
    
    for pattern in anomaly_patterns:
        if pattern in sig or pattern in cat:
            return True
    
    return False


def classify_alert(alert: SuricataAlert) -> Tuple[str, float]:
    """
    Classify a Suricata alert into threat category with confidence.
    
    Returns:
        Tuple of (threat_label, confidence)
        Returns ("Benign", 0) for protocol anomalies
    """
    # IGNORE protocol anomalies (severity 3 + generic category)
    if alert.severity >= 3 and is_protocol_anomaly(alert):
        return ("Benign", 0.0)
    
    category = alert.category.lower()
    signature = alert.signature.lower()
    
    # High severity = high confidence
    if alert.severity == 1:
        base_conf = 0.95
    elif alert.severity == 2:
        base_conf = 0.80
    else:
        base_conf = 0.40  # Low severity, low confidence
    
    # Check category matches
    for mal_cat in MALICIOUS_CATEGORIES:
        if mal_cat.lower() in category:
            if "c2" in category or "c&c" in category or "command" in category:
                return ("C&C", base_conf)
            elif "trojan" in category or "malware" in category:
                return ("Malware", base_conf)
            elif "ddos" in category or "flood" in category:
                return ("DDOS", base_conf)
            else:
                return ("Malware", base_conf * 0.9)
    
    # Check signature patterns
    for pattern in MALICIOUS_SIG_PATTERNS:
        if pattern.search(signature) or pattern.search(alert.category):
            if pattern.pattern in ["c2|c&c|command.?and.?control", "botnet", "backdoor", "rat\\b"]:
                return ("C&C", base_conf * 0.9)
            elif pattern.pattern in ["ddos|flood|amplification"]:
                return ("DDOS", base_conf * 0.9)
            elif pattern.pattern in ["scan|portscan"]:
                return ("PortScan", base_conf * 0.85)
            else:
                return ("Malware", base_conf * 0.85)
    
    # Check for specific botnet families
    botnet_families = ["mirai", "okiru", "gafgyt", "bashlite", "hajime", "brickerbot"]
    for family in botnet_families:
        if family in signature:
            return ("C&C", 0.95)
    
    # Default: suspicious but not definitively malicious
    if alert.severity <= 2:
        return ("Suspicious", base_conf * 0.6)
    
    return ("Unknown", 0.3)


def get_flow_threats(result: SuricataParseResult) -> Dict[int, List[Dict]]:
    """
    Map flow_ids to their associated threats from alerts.
    
    Returns:
        Dict mapping flow_id to list of threat info dicts
    """
    flow_threats = defaultdict(list)
    
    for alert in result.alerts:
        if alert.flow_id:
            label, conf = classify_alert(alert)
            flow_threats[alert.flow_id].append({
                "signature_id": alert.signature_id,
                "signature": alert.signature,
                "category": alert.category,
                "severity": alert.severity,
                "label": label,
                "confidence": conf
            })
    
    return dict(flow_threats)


if __name__ == "__main__":
    import sys
    
    if len(sys.argv) > 1:
        eve_path = sys.argv[1]
        print(f"Parsing {eve_path}...")
        result = parse_eve_json(eve_path)
        print("\n=== Summary ===")
        print(json.dumps(result.summary(), indent=2))
        
        if result.alerts:
            print(f"\n=== First 5 Alerts ===")
            for alert in result.alerts[:5]:
                label, conf = classify_alert(alert)
                print(f"  [{alert.severity}] {alert.signature[:60]} -> {label} ({conf:.2f})")
    else:
        print("Usage: python suricata_parser.py <eve.json>")

