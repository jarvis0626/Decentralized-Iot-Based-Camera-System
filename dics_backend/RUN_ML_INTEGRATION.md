# 🚀 How to Run ML Integration

## Quick Start (3 Steps)

### Step 1: Start TensorFlow Serving Wrapper

**Option A: Python (Recommended for Development)**
```bash
cd ml-engine
python tf_serving_wrapper.py
```

You should see:
```
[INFO] Starting TensorFlow Serving-compatible wrapper
[INFO] Artifacts directory: D:\Downloads\CCTV\dics_backend\ml-engine\models\vuln_predictor\1\artifacts
[INFO] Loaded model successfully. Features: XX
[INFO] Starting server on port 8501
```

**Option B: Docker**
```bash
docker-compose -f docker-compose.ml.yml --profile wrapper up -d tf-serving-wrapper
```

### Step 2: Start Backend

**Option A: Maven (Development)**
```bash
mvn spring-boot:run
```

**Option B: Docker**
```bash
docker-compose -f docker-compose.ml.yml up -d backend
```

### Step 3: Verify It's Working

```bash
# Check TF Serving
curl http://localhost:8501/v1/models/vuln_predictor

# Check Backend
curl http://localhost:8080/api/ml/health

# Test Prediction
curl -X POST http://localhost:8080/api/ml/predict \
  -H "Content-Type: application/json" \
  -d '{"device_id":"test","open_ports":5,"cve_count":3,"max_cvss_score":7.5}'
```

## Troubleshooting

### Issue: Python wrapper can't find model files

**Solution:** The wrapper expects files in `ml-engine/models/vuln_predictor/1/artifacts/`

Create the directory structure:
```bash
cd ml-engine
mkdir -p models/vuln_predictor/1/artifacts
copy models\*.pkl models\vuln_predictor\1\artifacts\
```

Or on Windows PowerShell:
```powershell
cd ml-engine
New-Item -ItemType Directory -Force -Path "models\vuln_predictor\1\artifacts"
Copy-Item "models\*.pkl" -Destination "models\vuln_predictor\1\artifacts\"
```

### Issue: Port 8501 already in use

**Solution:** Change port in `tf_serving_wrapper.py`:
```python
port = int(os.environ.get("PORT", 8502))  # Change to 8502
```

And update `application.yml`:
```yaml
dics:
  ml:
    tf-serving-url: http://localhost:8502
```

### Issue: Backend can't connect to TF Serving

**Solution:** 
1. Check TF Serving is running: `curl http://localhost:8501/health`
2. Check backend logs for connection errors
3. Verify `TF_SERVING_URL` in application.yml matches the actual URL

## Full Docker Compose (All Services)

```bash
# Start everything
docker-compose -f docker-compose.ml.yml --profile wrapper up -d

# View logs
docker-compose -f docker-compose.ml.yml logs -f

# Stop everything
docker-compose -f docker-compose.ml.yml down
```

