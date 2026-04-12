# 🚀 DICS ML Integration Guide - TensorFlow Serving

Complete guide for integrating the ML model with TensorFlow Serving in the DICS backend.

## 📋 Table of Contents

1. [Overview](#overview)
2. [Prerequisites](#prerequisites)
3. [Model Setup](#model-setup)
4. [Docker Compose Setup](#docker-compose-setup)
5. [Running the System](#running-the-system)
6. [Testing](#testing)
7. [API Endpoints](#api-endpoints)
8. [Troubleshooting](#troubleshooting)

## 🎯 Overview

This integration provides:
- ✅ TensorFlow Serving for production ML inference
- ✅ Spring Boot REST API (`/api/ml/predict`)
- ✅ Automatic model warmup on startup
- ✅ Health checks and monitoring
- ✅ Error handling and retry logic
- ✅ Preprocessing pipeline matching training

## 📦 Prerequisites

- Docker and Docker Compose
- Java 21+
- Maven 3.9+
- Python 3.10+ (for model conversion, optional)
- 8GB+ RAM (for 20GB models, 16GB+ recommended)

## 🔧 Model Setup

### Option 1: Use Python Wrapper (Recommended for LightGBM)

The model is a LightGBM model (joblib pickle), not a native TensorFlow model. We provide a Python wrapper that mimics TensorFlow Serving's API.

1. **Install Python dependencies:**
```bash
cd ml-engine
pip install -r requirements.txt
```

2. **Test the wrapper locally:**
```bash
python tf_serving_wrapper.py
```

The wrapper will be available at `http://localhost:8501`

### Option 2: Convert to TensorFlow SavedModel (Advanced)

If you want to use native TensorFlow Serving:

```bash
cd ml-engine
python convert_to_tf_serving.py
```

This creates a SavedModel at `ml-engine/models/vuln_predictor/1/`

## 🐳 Docker Compose Setup

### Start All Services

```bash
# Start TensorFlow Serving + Backend + PostgreSQL
docker-compose -f docker-compose.ml.yml up -d

# Or use the Python wrapper instead:
docker-compose -f docker-compose.ml.yml --profile wrapper up -d
```

### Check Service Status

```bash
# Check all services
docker-compose -f docker-compose.ml.yml ps

# Check logs
docker-compose -f docker-compose.ml.yml logs -f tf-serving
docker-compose -f docker-compose.ml.yml logs -f backend
```

### Stop Services

```bash
docker-compose -f docker-compose.ml.yml down
```

## 🚀 Running the System

### Step 1: Start TensorFlow Serving

**Option A: Using Docker (Recommended)**
```bash
docker-compose -f docker-compose.ml.yml up -d tf-serving
```

**Option B: Using Python Wrapper**
```bash
cd ml-engine
python tf_serving_wrapper.py
```

### Step 2: Start Backend

**Option A: Using Docker**
```bash
docker-compose -f docker-compose.ml.yml up -d backend
```

**Option B: Using Maven**
```bash
mvn spring-boot:run
```

### Step 3: Verify Services

```bash
# Check TF Serving
curl http://localhost:8501/v1/models/vuln_predictor

# Check Backend
curl http://localhost:8080/api/ml/health
```

## 🧪 Testing

### Quick Test (PowerShell)

```powershell
cd ml-engine
.\test_ml_integration.ps1
```

### Quick Test (Bash)

```bash
cd ml-engine
chmod +x test_ml_integration.sh
./test_ml_integration.sh
```

### Manual cURL Test

```bash
curl -X POST http://localhost:8080/api/ml/predict \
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
  }'
```

### Expected Response

```json
{
  "success": true,
  "message": "Prediction successful",
  "predictions": [
    {
      "predicted_label": "PortScan",
      "confidence": 0.85,
      "top_predictions": [
        {"label": "PortScan", "probability": 0.85},
        {"label": "Benign", "probability": 0.10},
        {"label": "DDOS", "probability": 0.05}
      ],
      "recommendations": [
        "Block suspicious IP addresses",
        "Review firewall rules and restrict unnecessary ports",
        "Enable intrusion detection system (IDS)"
      ]
    }
  ],
  "timestamp": 1234567890123
}
```

## 📡 API Endpoints

### 1. Health Check

```http
GET /api/ml/health
```

**Response:**
```json
{
  "status": "healthy",
  "model_available": true,
  "timestamp": 1234567890123
}
```

### 2. Model Status

```http
GET /api/ml/status
```

**Response:**
```json
{
  "model_available": true,
  "timestamp": 1234567890123
}
```

### 3. Prediction

```http
POST /api/ml/predict
Content-Type: application/json
```

**Request Body:**
```json
{
  "device_id": "string (required)",
  "ip_address": "string (optional)",
  "vendor": "string (optional)",
  "model": "string (optional)",
  "firmware_version": "string (optional)",
  "firmware_age_days": "integer (optional)",
  "open_ports": "integer (required)",
  "cve_count": "integer (required)",
  "max_cvss_score": "double (optional)",
  "port_list": ["integer array (optional)"],
  "network_flows": "integer (optional)",
  "bytes_sent": "long (optional)",
  "bytes_received": "long (optional)",
  "packets_sent": "long (optional)",
  "packets_received": "long (optional)",
  "duration_seconds": "double (optional)",
  "protocol": "string (optional)",
  "service": "string (optional)"
}
```

## 🔍 Troubleshooting

### Issue: TensorFlow Serving Not Available

**Symptoms:**
- `503 Service Unavailable` from `/api/ml/predict`
- `model_available: false` in health check

**Solutions:**
1. Check if TF Serving is running:
   ```bash
   docker ps | grep tf-serving
   ```

2. Check TF Serving logs:
   ```bash
   docker-compose -f docker-compose.ml.yml logs tf-serving
   ```

3. Verify model path:
   ```bash
   ls -la ml-engine/models/vuln_predictor/1/
   ```

4. Use Python wrapper instead:
   ```bash
   docker-compose -f docker-compose.ml.yml --profile wrapper up -d
   ```

### Issue: Model Too Large (20GB+)

**Symptoms:**
- Out of memory errors
- Container crashes

**Solutions:**
1. Increase Docker memory limit (Docker Desktop → Settings → Resources)
2. Use model quantization (reduce precision)
3. Use the Python wrapper (lighter than full TF Serving)

### Issue: Windows Path Mounting

**Symptoms:**
- Model not found in container
- Permission denied errors

**Solutions:**
1. Use forward slashes in docker-compose.yml:
   ```yaml
   volumes:
     - ./ml-engine/models:/models
   ```

2. Use absolute Windows path:
   ```yaml
   volumes:
     - D:/Downloads/CCTV/dics_backend/ml-engine/models:/models
   ```

3. Check Docker Desktop file sharing settings

### Issue: Port Conflicts

**Symptoms:**
- `Address already in use` errors

**Solutions:**
1. Change ports in docker-compose.ml.yml:
   ```yaml
   ports:
     - "8502:8501"  # Change host port
   ```

2. Update backend config:
   ```yaml
   dics:
     ml:
       tf-serving-url: http://localhost:8502
   ```

### Issue: Slow Predictions

**Symptoms:**
- Predictions take > 5 seconds

**Solutions:**
1. Enable model warmup (already enabled by default)
2. Increase timeout in application.yml:
   ```yaml
   dics:
     ml:
       timeout-seconds: 60
   ```
3. Check network latency between backend and TF Serving
4. Consider using gRPC instead of REST (faster)

## 📊 Monitoring

### Check Model Load Status

```bash
curl http://localhost:8501/v1/models/vuln_predictor
```

### Check Backend Health

```bash
curl http://localhost:8080/api/ml/health
```

### View Logs

```bash
# TF Serving logs
docker-compose -f docker-compose.ml.yml logs -f tf-serving

# Backend logs
docker-compose -f docker-compose.ml.yml logs -f backend

# Or if running locally
tail -f logs/application.log
```

## 🎯 Production Deployment

### Environment Variables

Set these in your production environment:

```bash
TF_SERVING_URL=http://tf-serving:8501
TF_SERVING_MODEL_NAME=vuln_predictor
TF_SERVING_TIMEOUT=30
ML_WARMUP_ENABLED=true
```

### Kubernetes Deployment

See `k8s/` directory for Kubernetes manifests (if provided).

### Health Checks

The system includes health checks:
- TF Serving: `/v1/models/vuln_predictor`
- Backend: `/api/ml/health`
- Actuator: `/actuator/health`

## 📝 Notes

- The model is a LightGBM model, not native TensorFlow
- We use a Python wrapper to mimic TensorFlow Serving's API
- For production, consider converting to ONNX or TensorFlow Lite
- Model warmup runs automatically on backend startup
- All predictions are logged for monitoring

## 🆘 Support

For issues:
1. Check logs: `docker-compose -f docker-compose.ml.yml logs`
2. Verify model files exist: `ls -la ml-engine/models/`
3. Test TF Serving directly: `curl http://localhost:8501/v1/models/vuln_predictor`
4. Check backend config: `application.yml`

---

**Last Updated:** 2025-01-XX
**Version:** 1.0.0

