# 🚀 How to Activate ML Threat Prediction - Step by Step

## Prerequisites Check
- ✅ Python 3.x installed
- ✅ Model files set up (already done)
- ✅ Backend application (Spring Boot)

---

## Step 1: Install Python Dependencies

Open a terminal in the `ml-engine` directory and install required packages:

```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
pip install -r requirements.txt
```

**Or if you prefer using pip3:**
```powershell
pip3 install -r requirements.txt
```

---

## Step 2: Start TensorFlow Serving Wrapper (Background Service)

**Easy Method - Use the startup script:**

```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\start_ml_service.ps1
```

**Or double-click:** `start_ml_service.bat`

**You should see:**
```
==========================================
Starting ML TensorFlow Serving Wrapper
==========================================

Starting TensorFlow Serving wrapper...

ML Service started successfully!
  PID: XXXXX
  Port: 8501

Waiting for service to initialize...
Service is healthy and ready!
  Model loaded: True
  Features: 18
```

**✅ The service runs in the background automatically!** No need to keep terminal open.

**To stop the service later:**
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\stop_ml_service.ps1
```

**Or double-click:** `stop_ml_service.bat`

---

## Step 3: Start the Backend Application

Open **another terminal window** and start the Spring Boot backend:

```powershell
cd D:\Downloads\CCTV\dics_backend
mvn spring-boot:run
```

**Or if using an IDE:**
- Run the main Spring Boot application class

Wait for the backend to fully start (you'll see "Started DicsBackendApplication").

---

## Step 4: Verify ML Service is Active

### Option A: Check Health Endpoint

Open a **new terminal** and test:

```powershell
# Check TensorFlow Serving wrapper
curl http://localhost:8501/health

# Check backend ML health
curl http://localhost:8080/api/ml/health
```

**Expected responses:**
- TF Serving: `{"status":"healthy","model_loaded":true,"features_count":XX}`
- Backend: `{"status":"available","modelName":"vuln_predictor"}`

### Option B: Test a Prediction

```powershell
curl -X POST http://localhost:8080/api/ml/predict `
  -H "Content-Type: application/json" `
  -d '{\"device_id\":\"test-001\",\"open_ports\":5,\"cve_count\":3,\"max_cvss_score\":7.5}'
```

---

## Step 5: Check Frontend

1. Open your frontend application (usually `http://localhost:3000`)
2. Navigate to the **ML Threat Prediction** section
3. The status should now show: **"ML Model Available"** ✅ (instead of "ML Model Unavailable")

---

## 🐛 Troubleshooting

### Issue: "Model not found" error

**Solution:** Run the setup script again:
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\setup_model_files.ps1
```

### Issue: Port 8501 already in use

**Solution:** 
1. Find what's using the port: `netstat -ano | findstr :8501`
2. Kill the process or change the port in `tf_serving_wrapper.py` (line 289):
   ```python
   port = int(os.environ.get("PORT", 8502))  # Change to 8502
   ```
3. Update `application.yml` to match:
   ```yaml
   dics:
     ml:
       tf-serving-url: http://localhost:8502
   ```

### Issue: Python dependencies missing

**Solution:** Install missing packages:
```powershell
pip install flask joblib numpy pandas scikit-learn lightgbm
```

### Issue: Backend can't connect to TF Serving

**Check:**
1. Is the wrapper running? (Check terminal from Step 2)
2. Is the URL correct in `application.yml`? (should be `http://localhost:8501`)
3. Check backend logs for connection errors

### Issue: "Module not found" errors

**Solution:** Make sure you're in the `ml-engine` directory when running the wrapper:
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
python tf_serving_wrapper.py
```

---

## ✅ Quick Verification Checklist

- [ ] Python dependencies installed
- [ ] TensorFlow Serving wrapper running on port 8501
- [ ] Backend application running on port 8080
- [ ] Health check returns "healthy"
- [ ] Frontend shows "ML Model Available"

---

## 📝 Summary

**To activate ML Threat Prediction, you need 2 services running:**

1. **TensorFlow Serving Wrapper** (port 8501)
   ```powershell
   cd ml-engine
   python tf_serving_wrapper.py
   ```

2. **Backend Application** (port 8080)
   ```powershell
   mvn spring-boot:run
   ```

Once both are running, the ML Threat Prediction feature will be active! 🎉


