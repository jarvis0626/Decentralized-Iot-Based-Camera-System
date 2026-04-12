# 🧪 Testing ML Service Endpoints

## ✅ Correct URLs to Use

The ML service is running on port **8501**. Here are the correct endpoints:

### 1. Root Endpoint (Service Info)
```
http://localhost:8501/
```
or
```
http://192.168.0.101:8501/
```

**Response:**
```json
{
  "service": "TensorFlow Serving-compatible ML Wrapper",
  "model_name": "vuln_predictor",
  "status": "running",
  "model_loaded": true,
  "endpoints": {
    "health": "/health",
    "model_info": "/v1/models/vuln_predictor",
    "predict": "/v1/models/vuln_predictor:predict",
    "metadata": "/v1/models/vuln_predictor/metadata"
  }
}
```

### 2. Health Check
```
http://localhost:8501/health
```

**Response:**
```json
{
  "status": "healthy",
  "model_loaded": true,
  "features_count": 18
}
```

### 3. Model Information
```
http://localhost:8501/v1/models/vuln_predictor
```

### 4. Model Metadata
```
http://localhost:8501/v1/models/vuln_predictor/metadata
```

---

## 🧪 Quick Test Commands

### PowerShell/CMD:
```powershell
# Test root endpoint
curl http://localhost:8501/

# Test health endpoint
curl http://localhost:8501/health

# Test model info
curl http://localhost:8501/v1/models/vuln_predictor
```

### Browser:
- **Root**: `http://localhost:8501/`
- **Health**: `http://localhost:8501/health`
- **Model Info**: `http://localhost:8501/v1/models/vuln_predictor`

---

## ✅ Verification Checklist

- [ ] Service is running (check PowerShell window)
- [ ] Can access `http://localhost:8501/` (shows service info)
- [ ] Can access `http://localhost:8501/health` (shows "healthy")
- [ ] Backend can connect (check backend logs)

---

## 🔧 If You Still Get "Not Found"

1. **Check service is running:**
   - Look at PowerShell window - should show "Running on http://0.0.0.0:8501"

2. **Try localhost instead of IP:**
   - Use `http://localhost:8501/health` instead of `http://192.168.0.101:8501/health`

3. **Check firewall:**
   - Windows Firewall might be blocking port 8501
   - Allow Python through firewall if needed

4. **Restart the service:**
   - Stop: Press `CTRL+C` in PowerShell
   - Start: Run `.\start_ml_simple.bat` again

---

## 📝 Note

The root endpoint (`/`) now shows service information and available endpoints, so you won't get "Not Found" anymore!

