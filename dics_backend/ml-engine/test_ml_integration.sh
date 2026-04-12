#!/bin/bash
# Test script for ML integration

echo "=========================================="
echo "DICS ML Integration Test Script"
echo "=========================================="

BASE_URL="${1:-http://localhost:8080}"
TF_SERVING_URL="${2:-http://localhost:8501}"

echo ""
echo "1. Testing TensorFlow Serving Health..."
echo "----------------------------------------"
curl -s "$TF_SERVING_URL/v1/models/vuln_predictor" | jq '.' || echo "ERROR: TF Serving not available"

echo ""
echo "2. Testing Backend ML Health..."
echo "----------------------------------------"
curl -s "$BASE_URL/api/ml/health" | jq '.' || echo "ERROR: Backend not available"

echo ""
echo "3. Testing ML Prediction Endpoint..."
echo "----------------------------------------"
curl -X POST "$BASE_URL/api/ml/predict" \
  -H "Content-Type: application/json" \
  -d '{
    "device_id": "test-device-001",
    "ip_address": "192.168.1.100",
    "vendor": "Hikvision",
    "model": "DS-2CD2T47G1-L",
    "firmware_version": "v5.6.0",
    "firmware_age_days": 180,
    "open_ports": 5,
    "cve_count": 3,
    "max_cvss_score": 7.5,
    "port_list": [80, 443, 554, 8000, 8080],
    "network_flows": 1000,
    "bytes_sent": 1048576,
    "bytes_received": 2097152,
    "packets_sent": 5000,
    "packets_received": 10000,
    "duration_seconds": 3600.0,
    "protocol": "TCP",
    "service": "HTTP"
  }' | jq '.'

echo ""
echo "4. Testing Model Status..."
echo "----------------------------------------"
curl -s "$BASE_URL/api/ml/status" | jq '.'

echo ""
echo "=========================================="
echo "Test completed!"
echo "=========================================="

