#!/usr/bin/env python3
"""Quick test script to verify prediction endpoint works."""

import requests
import json

# Test data matching what Java backend sends
test_data = {
    "instances": [
        [
            1732800000.0,  # ts
            0.0,           # duration
            0.0,           # orig_bytes
            0.0,           # resp_bytes
            0.0,           # missed_bytes
            0.0,           # orig_pkts
            0.0,           # orig_ip_bytes
            0.0,           # resp_pkts
            0.0,           # resp_ip_bytes
            0.0,           # id.orig_p
            0.0,           # id.resp_p
            1.0,           # bytes_ratio
            1.0,           # pkt_ratio
            0.0,           # hour_sin
            1.0,           # hour_cos
            5.0,           # open_ports_count
            3.0,           # cve_count
            7.5,           # max_cvss_score
            120.0,         # firmware_age_days
            0.0,           # vendor_encoded
            0.0,           # model_encoded
            0.0,           # protocol_encoded
            0.0            # service_encoded
        ]
    ]
}

print("Testing ML prediction endpoint...")
print(f"Request: {json.dumps(test_data, indent=2)}")

try:
    response = requests.post(
        "http://localhost:8501/v1/models/vuln_predictor:predict",
        json=test_data,
        timeout=10
    )
    
    print(f"\nStatus Code: {response.status_code}")
    print(f"Response: {json.dumps(response.json(), indent=2)}")
    
    if response.status_code == 200:
        print("\n✅ Prediction successful!")
    else:
        print(f"\n❌ Prediction failed: {response.text}")
        
except Exception as e:
    print(f"\n❌ Error: {e}")

