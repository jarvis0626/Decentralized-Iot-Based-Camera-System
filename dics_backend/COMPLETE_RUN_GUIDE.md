# 🚀 Complete Run Guide - ML Integration

## Quick Start (3 Steps)

### Step 1: Setup Model Files

**Windows:**
```powershell
cd ml-engine
.\setup_model_files.ps1
```

**Linux/Mac:**
```bash
cd ml-engine
chmod +x setup_model_files.sh
./setup_model_files.sh
```

This creates: `ml-engine/models/vuln_predictor/1/artifacts/` with all model files.

### Step 2: Start Services

**Terminal 1 - TensorFlow Serving Wrapper:**
```bash
cd ml-engine
python tf_serving_wrapper.py
```

Wait for: `[INFO] Starting server on port 8501`

**Terminal 2 - Backend:**
```bash
mvn spring-boot:run
```

Wait for: `Started DicsBackendApplication`

**Terminal 3 - Frontend:**
```bash
cd dics_frontend
npm run dev
```

Wait for: `Local: http://localhost:3000`

### Step 3: Test Everything

1. **Check TF Serving:**
   ```bash
   curl http://localhost:8501/health
   ```

2. **Check Backend:**
   ```bash
   curl http://localhost:8080/api/ml/health
   ```

3. **Open Frontend:**
   - Go to: `http://localhost:3000`
   - Click "ML Predictions" in sidebar
   - Fill form and click "Predict Threat"

## Using Docker Compose (Alternative)

```bash
# Setup model files first
cd ml-engine
.\setup_model_files.ps1  # Windows
# or
./setup_model_files.sh   # Linux/Mac

# Start everything
docker-compose -f docker-compose.ml.yml --profile wrapper up -d

# Check status
docker-compose -f docker-compose.ml.yml ps

# View logs
docker-compose -f docker-compose.ml.yml logs -f
```

## Frontend Access

1. Open: `http://localhost:3000`
2. Navigate to: **ML Predictions** (in sidebar)
3. Features:
   - Select device from dropdown (auto-fills form)
   - Or manually enter device details
   - Click "Predict Threat"
   - View results with:
     - Threat type (color-coded)
     - Confidence score
     - Top predictions
     - Mitigation recommendations

## API Testing

### cURL Example

```bash
curl -X POST http://localhost:8080/api/ml/predict \
  -H "Content-Type: application/json" \
  -d '{
    "device_id": "CAM-001",
    "open_ports": 5,
    "cve_count": 3,
    "max_cvss_score": 7.5
  }'
```

### PowerShell Example

```powershell
$body = @{
    device_id = "CAM-001"
    open_ports = 5
    cve_count = 3
    max_cvss_score = 7.5
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:8080/api/ml/predict" -Method Post -Body $body -ContentType "application/json"
```

## Troubleshooting

### Model Files Not Found

**Error:** `FileNotFoundError: Model not found`

**Solution:**
```powershell
cd ml-engine
.\setup_model_files.ps1
```

### Port Already in Use

**Error:** `Address already in use`

**Solution:**
- Change port in `tf_serving_wrapper.py`: `port = 8502`
- Update `application.yml`: `tf-serving-url: http://localhost:8502`

### Backend Can't Connect to TF Serving

**Error:** `503 Service Unavailable`

**Solution:**
1. Verify TF Serving is running: `curl http://localhost:8501/health`
2. Check backend logs for connection errors
3. Verify `TF_SERVING_URL` in `application.yml`

### Frontend Shows "Model Unavailable"

**Solution:**
1. Check backend health: `curl http://localhost:8080/api/ml/health`
2. Check TF Serving: `curl http://localhost:8501/health`
3. Restart backend if needed

## Complete Test Script

Run the provided test script:

**Windows:**
```powershell
cd ml-engine
.\test_ml_integration.ps1
```

**Linux/Mac:**
```bash
cd ml-engine
./test_ml_integration.sh
```

## Expected Output

### TF Serving Health
```json
{
  "status": "healthy",
  "model_loaded": true,
  "features_count": 14
}
```

### Backend Health
```json
{
  "status": "healthy",
  "model_available": true,
  "timestamp": 1234567890123
}
```

### Prediction Response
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
        {"label": "Benign", "probability": 0.10}
      ],
      "recommendations": [
        "Block suspicious IP addresses",
        "Review firewall rules"
      ]
    }
  ],
  "timestamp": 1234567890123
}
```

## Next Steps

1. ✅ Test the integration
2. ✅ Integrate with device scanning (auto-predict after scan)
3. ✅ Add prediction history to database
4. ✅ Display predictions on dashboard
5. ✅ Add alerts for high-risk predictions

---

**All systems ready!** 🎉

