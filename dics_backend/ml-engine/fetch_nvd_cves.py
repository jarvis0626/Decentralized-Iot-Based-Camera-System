"""
NVD CVE Fetcher for CCTV/IP Camera Vulnerabilities

Fetches real CVE data from the National Vulnerability Database (NVD) API
for major CCTV and IP camera manufacturers.

The NVD API is free and public: https://nvd.nist.gov/developers/vulnerabilities
Rate limit: 5 requests per 30 seconds (without API key), 50 with API key

Usage:
    python fetch_nvd_cves.py
    
This will create an expanded vulnerability database with real CVEs.
"""

import requests
import json
import time
import os
from datetime import datetime
from typing import List, Dict, Optional
import re

# NVD API Configuration
NVD_API_BASE = "https://services.nvd.nist.gov/rest/json/cves/2.0"
# Get a free API key from: https://nvd.nist.gov/developers/request-an-api-key
NVD_API_KEY = os.environ.get("NVD_API_KEY", None)

# CCTV Manufacturers and related keywords to search
SEARCH_KEYWORDS = [
    # Major CCTV manufacturers
    "Hikvision",
    "Dahua",
    "Axis Communications",
    "Hanwha Techwin",
    "Bosch Security",
    "Honeywell Security",
    "Panasonic i-PRO",
    "Vivotek",
    "Uniview",
    "FLIR Systems",
    "Avigilon",
    "Genetec",
    "Milestone Systems",
    
    # Consumer/Prosumer brands
    "TP-Link Tapo",
    "Reolink",
    "Amcrest",
    "Foscam",
    "Wyze Cam",
    "Ring Camera",
    "Arlo Camera",
    "Nest Cam",
    "Eufy Camera",
    "Blink Camera",
    "Lorex",
    "Swann Security",
    
    # Generic/OEM chipsets
    "HiSilicon",
    "XMEye",
    "ONVIF",
    "RTSP camera",
    "IP camera",
    "network camera",
    "surveillance camera",
    "DVR NVR",
    "video management system",
    
    # Chinese brands (many OEM cameras)
    "Xiaomi Camera",
    "Imou",
    "EZVIZ",
]

# Map search terms to standardized manufacturer names
MANUFACTURER_MAP = {
    "hikvision": "Hikvision",
    "dahua": "Dahua",
    "axis": "Axis",
    "axis communications": "Axis",
    "hanwha": "Hanwha",
    "hanwha techwin": "Hanwha",
    "samsung techwin": "Hanwha",
    "bosch": "Bosch",
    "bosch security": "Bosch",
    "honeywell": "Honeywell",
    "panasonic": "Panasonic",
    "i-pro": "Panasonic",
    "vivotek": "Vivotek",
    "uniview": "Uniview",
    "flir": "FLIR",
    "avigilon": "Avigilon",
    "genetec": "Genetec",
    "milestone": "Milestone",
    "tp-link": "TP-Link",
    "tapo": "TP-Link",
    "reolink": "Reolink",
    "amcrest": "Amcrest",
    "foscam": "Foscam",
    "wyze": "Wyze",
    "ring": "Ring",
    "arlo": "Arlo",
    "nest": "Google Nest",
    "eufy": "Eufy",
    "blink": "Amazon Blink",
    "lorex": "Lorex",
    "swann": "Swann",
    "hisilicon": "HiSilicon (Generic)",
    "xmeye": "XMEye (Generic)",
    "onvif": "ONVIF (Protocol)",
    "xiaomi": "Xiaomi",
    "imou": "Imou",
    "ezviz": "EZVIZ",
}


def get_nvd_cves(keyword: str, results_per_page: int = 100, start_index: int = 0) -> Dict:
    """
    Fetch CVEs from NVD API for a given keyword.
    
    Args:
        keyword: Search keyword
        results_per_page: Number of results per page (max 2000)
        start_index: Starting index for pagination
    
    Returns:
        API response as dictionary
    """
    params = {
        "keywordSearch": keyword,
        "resultsPerPage": results_per_page,
        "startIndex": start_index,
    }
    
    headers = {}
    if NVD_API_KEY:
        headers["apiKey"] = NVD_API_KEY
    
    try:
        response = requests.get(NVD_API_BASE, params=params, headers=headers, timeout=30)
        response.raise_for_status()
        return response.json()
    except requests.exceptions.RequestException as e:
        print(f"  ❌ Error fetching CVEs for '{keyword}': {e}")
        return {"vulnerabilities": [], "totalResults": 0}


def parse_cvss_score(cve_item: Dict) -> tuple:
    """Extract CVSS score and severity from CVE item."""
    metrics = cve_item.get("cve", {}).get("metrics", {})
    
    # Try CVSS 3.1 first, then 3.0, then 2.0
    for version in ["cvssMetricV31", "cvssMetricV30", "cvssMetricV2"]:
        if version in metrics and metrics[version]:
            metric = metrics[version][0]
            cvss_data = metric.get("cvssData", {})
            base_score = cvss_data.get("baseScore", 0)
            base_severity = cvss_data.get("baseSeverity", metric.get("baseSeverity", "UNKNOWN"))
            return base_score, base_severity
    
    return 0, "UNKNOWN"


def extract_affected_products(cve_item: Dict) -> List[str]:
    """Extract affected product names from CVE configurations."""
    products = []
    configurations = cve_item.get("cve", {}).get("configurations", [])
    
    for config in configurations:
        for node in config.get("nodes", []):
            for cpe_match in node.get("cpeMatch", []):
                criteria = cpe_match.get("criteria", "")
                # CPE format: cpe:2.3:a:vendor:product:version:...
                parts = criteria.split(":")
                if len(parts) >= 5:
                    vendor = parts[3]
                    product = parts[4]
                    products.append(f"{vendor}:{product}")
    
    return list(set(products))


def classify_vulnerability_type(description: str) -> str:
    """Classify vulnerability type based on description."""
    desc_lower = description.lower()
    
    # Check for specific vulnerability types
    if any(x in desc_lower for x in ["buffer overflow", "stack overflow", "heap overflow"]):
        return "Buffer Overflow"
    elif any(x in desc_lower for x in ["command injection", "os command", "shell command"]):
        return "Command Injection"
    elif any(x in desc_lower for x in ["sql injection"]):
        return "SQL Injection"
    elif any(x in desc_lower for x in ["authentication bypass", "auth bypass", "bypass authentication"]):
        return "Authentication Bypass"
    elif any(x in desc_lower for x in ["hardcoded", "hard-coded", "default password", "default credential"]):
        return "Hardcoded Credentials"
    elif any(x in desc_lower for x in ["information disclosure", "information leak", "sensitive information"]):
        return "Information Disclosure"
    elif any(x in desc_lower for x in ["remote code execution", "rce", "arbitrary code"]):
        return "Remote Code Execution"
    elif any(x in desc_lower for x in ["denial of service", "dos", "crash"]):
        return "Denial of Service"
    elif any(x in desc_lower for x in ["cross-site scripting", "xss"]):
        return "Cross-Site Scripting"
    elif any(x in desc_lower for x in ["path traversal", "directory traversal"]):
        return "Path Traversal"
    elif any(x in desc_lower for x in ["improper access", "access control", "unauthorized access"]):
        return "Access Control"
    elif any(x in desc_lower for x in ["privilege escalation"]):
        return "Privilege Escalation"
    elif any(x in desc_lower for x in ["backdoor"]):
        return "Backdoor"
    elif any(x in desc_lower for x in ["cryptographic", "weak encryption", "insecure crypto"]):
        return "Cryptographic Weakness"
    else:
        return "Other"


def classify_exploit_type(vuln_type: str, description: str) -> str:
    """Classify exploit type based on vulnerability type and description."""
    desc_lower = description.lower()
    
    if vuln_type in ["Remote Code Execution", "Command Injection", "Buffer Overflow"]:
        return "Remote Code Execution"
    elif vuln_type == "Authentication Bypass":
        return "Authentication Bypass"
    elif vuln_type in ["Hardcoded Credentials", "Backdoor"]:
        return "Backdoor Access"
    elif vuln_type == "Information Disclosure":
        return "Information Disclosure"
    elif vuln_type == "Denial of Service":
        return "Denial of Service"
    elif vuln_type == "Privilege Escalation":
        return "Privilege Escalation"
    elif "unauthorized" in desc_lower or "unauthenticated" in desc_lower:
        return "Unauthorized Access"
    else:
        return "Unknown"


def identify_manufacturer(cve_item: Dict, search_keyword: str) -> str:
    """Identify manufacturer from CVE data."""
    # Check affected products first
    products = extract_affected_products(cve_item)
    for product in products:
        vendor = product.split(":")[0].lower()
        for key, value in MANUFACTURER_MAP.items():
            if key in vendor:
                return value
    
    # Check description
    description = cve_item.get("cve", {}).get("descriptions", [{}])[0].get("value", "")
    desc_lower = description.lower()
    
    for key, value in MANUFACTURER_MAP.items():
        if key in desc_lower:
            return value
    
    # Fall back to search keyword
    for key, value in MANUFACTURER_MAP.items():
        if key in search_keyword.lower():
            return value
    
    return "Generic"


def extract_model_series(cve_item: Dict) -> str:
    """Extract model series from CVE data."""
    description = cve_item.get("cve", {}).get("descriptions", [{}])[0].get("value", "")
    
    # Common model patterns
    patterns = [
        r"DS-\d+[A-Z\-\d]+",  # Hikvision
        r"DH-[A-Z]+-[A-Z\d]+",  # Dahua
        r"IPC-[A-Z\d]+",  # Generic IP Camera
        r"DVR-\d+",  # DVR
        r"NVR-\d+",  # NVR
        r"[A-Z]{2,3}-\d{4,}[A-Z\-]*",  # Generic model pattern
    ]
    
    for pattern in patterns:
        match = re.search(pattern, description, re.IGNORECASE)
        if match:
            return match.group(0)
    
    return "Unknown Model"


def extract_affected_ports(description: str) -> List[int]:
    """Extract affected ports from description."""
    ports = []
    desc_lower = description.lower()
    
    # Common CCTV ports
    port_keywords = {
        80: ["http", "web interface", "port 80"],
        443: ["https", "ssl", "tls", "port 443"],
        554: ["rtsp", "streaming", "port 554"],
        8080: ["port 8080", "alternate http"],
        37777: ["port 37777", "dahua"],
        8000: ["port 8000", "hikvision"],
        23: ["telnet", "port 23"],
        22: ["ssh", "port 22"],
        21: ["ftp", "port 21"],
    }
    
    for port, keywords in port_keywords.items():
        if any(kw in desc_lower for kw in keywords):
            ports.append(port)
    
    # If no specific ports found, add common web ports
    if not ports:
        ports = [80, 443]
    
    return ports


def process_cve_item(cve_item: Dict, search_keyword: str) -> Optional[Dict]:
    """Process a single CVE item into our database format."""
    cve_data = cve_item.get("cve", {})
    cve_id = cve_data.get("id", "")
    
    # Get description (English)
    descriptions = cve_data.get("descriptions", [])
    description = ""
    for desc in descriptions:
        if desc.get("lang") == "en":
            description = desc.get("value", "")
            break
    
    if not description:
        return None
    
    # Get CVSS score and severity
    cvss_score, severity = parse_cvss_score(cve_item)
    
    # Map NVD severity to our format
    severity_map = {
        "CRITICAL": "Critical",
        "HIGH": "High",
        "MEDIUM": "Medium",
        "LOW": "Low",
        "UNKNOWN": "Medium"
    }
    severity = severity_map.get(severity.upper(), "Medium")
    
    # Get published date
    published = cve_data.get("published", "")
    year = int(published[:4]) if published else 2020
    
    # Classify vulnerability and exploit types
    vuln_type = classify_vulnerability_type(description)
    exploit_type = classify_exploit_type(vuln_type, description)
    
    # Identify manufacturer and model
    manufacturer = identify_manufacturer(cve_item, search_keyword)
    model_series = extract_model_series(cve_item)
    
    # Extract affected ports
    affected_ports = extract_affected_ports(description)
    
    return {
        "manufacturer": manufacturer,
        "model_series": model_series,
        "firmware_version": "Multiple versions",
        "cve_id": cve_id,
        "vulnerability_type": vuln_type,
        "severity": severity,
        "cvss_score": cvss_score,
        "description": description[:500],  # Truncate long descriptions
        "exploit_type": exploit_type,
        "affected_ports": affected_ports,
        "remediation": "Update to latest firmware version from manufacturer",
        "year_discovered": year
    }


def fetch_all_cves() -> List[Dict]:
    """Fetch all CVEs for CCTV-related keywords."""
    all_cves = []
    seen_cve_ids = set()
    
    print("=" * 70)
    print("NVD CVE Fetcher for CCTV/IP Camera Vulnerabilities")
    print("=" * 70)
    print(f"API Key: {'Configured' if NVD_API_KEY else 'Not configured (rate limited)'}")
    print(f"Keywords to search: {len(SEARCH_KEYWORDS)}")
    print()
    
    for i, keyword in enumerate(SEARCH_KEYWORDS, 1):
        print(f"[{i}/{len(SEARCH_KEYWORDS)}] Searching: '{keyword}'...")
        
        # Fetch CVEs
        result = get_nvd_cves(keyword, results_per_page=100)
        total_results = result.get("totalResults", 0)
        vulnerabilities = result.get("vulnerabilities", [])
        
        print(f"  Found {total_results} total results, processing {len(vulnerabilities)}...")
        
        # Process each CVE
        new_count = 0
        for vuln in vulnerabilities:
            cve_data = process_cve_item(vuln, keyword)
            if cve_data and cve_data["cve_id"] not in seen_cve_ids:
                all_cves.append(cve_data)
                seen_cve_ids.add(cve_data["cve_id"])
                new_count += 1
        
        print(f"  ✓ Added {new_count} new CVEs (Total: {len(all_cves)})")
        
        # Rate limiting: wait between requests
        if NVD_API_KEY:
            time.sleep(0.6)  # 50 requests per 30 seconds with API key
        else:
            time.sleep(6)  # 5 requests per 30 seconds without API key
    
    print()
    print("=" * 70)
    print(f"Fetching complete! Total unique CVEs: {len(all_cves)}")
    print("=" * 70)
    
    return all_cves


def save_database(cves: List[Dict], output_file: str = "data/nvd_cctv_cves.json"):
    """Save CVE database to JSON file."""
    os.makedirs(os.path.dirname(output_file), exist_ok=True)
    
    with open(output_file, "w") as f:
        json.dump({
            "metadata": {
                "source": "National Vulnerability Database (NVD)",
                "fetched_at": datetime.now().isoformat(),
                "total_cves": len(cves),
            },
            "vulnerabilities": cves
        }, f, indent=2)
    
    print(f"Saved {len(cves)} CVEs to {output_file}")


def generate_python_database(cves: List[Dict], output_file: str = "cctv_vulnerability_database_extended.py"):
    """Generate a Python file with the extended database."""
    
    # Group by manufacturer
    by_manufacturer = {}
    for cve in cves:
        mfr = cve["manufacturer"]
        if mfr not in by_manufacturer:
            by_manufacturer[mfr] = []
        by_manufacturer[mfr].append(cve)
    
    with open(output_file, "w") as f:
        f.write('"""\n')
        f.write('Extended CCTV Vulnerability Database\n')
        f.write('=====================================\n')
        f.write(f'Auto-generated from NVD API on {datetime.now().isoformat()}\n')
        f.write(f'Total CVEs: {len(cves)}\n')
        f.write(f'Manufacturers: {len(by_manufacturer)}\n')
        f.write('"""\n\n')
        f.write('EXTENDED_VULNERABILITY_DATABASE = [\n')
        
        for cve in cves:
            f.write('    {\n')
            f.write(f'        "manufacturer": "{cve["manufacturer"]}",\n')
            f.write(f'        "model_series": "{cve["model_series"]}",\n')
            f.write(f'        "firmware_version": "{cve["firmware_version"]}",\n')
            f.write(f'        "cve_id": "{cve["cve_id"]}",\n')
            f.write(f'        "vulnerability_type": "{cve["vulnerability_type"]}",\n')
            f.write(f'        "severity": "{cve["severity"]}",\n')
            f.write(f'        "cvss_score": {cve["cvss_score"]},\n')
            # Escape description for Python string
            desc = cve["description"].replace('\\', '\\\\').replace('"', '\\"').replace('\n', ' ')
            f.write(f'        "description": "{desc}",\n')
            f.write(f'        "exploit_type": "{cve["exploit_type"]}",\n')
            f.write(f'        "affected_ports": {cve["affected_ports"]},\n')
            f.write(f'        "remediation": "{cve["remediation"]}",\n')
            f.write(f'        "year_discovered": {cve["year_discovered"]}\n')
            f.write('    },\n')
        
        f.write(']\n')
    
    print(f"Generated Python database: {output_file}")
    
    # Print summary
    print("\nManufacturer Summary:")
    for mfr, cve_list in sorted(by_manufacturer.items(), key=lambda x: -len(x[1])):
        print(f"  {mfr}: {len(cve_list)} CVEs")


if __name__ == "__main__":
    print("\n" + "=" * 70)
    print("Starting NVD CVE fetch for CCTV/IP Camera vulnerabilities...")
    print("This may take several minutes due to API rate limits.")
    print("=" * 70 + "\n")
    
    # Fetch all CVEs
    cves = fetch_all_cves()
    
    if cves:
        # Save to JSON
        save_database(cves)
        
        # Generate Python file
        generate_python_database(cves)
        
        print("\n✅ Database generation complete!")
        print("To use the extended database, update cctv_vulnerability_dataset.py to import from")
        print("cctv_vulnerability_database_extended.py")
    else:
        print("\n❌ No CVEs fetched. Check your internet connection and API key.")

