# 🚨 URGENT: ML SERVICE MUST BE RESTARTED

## Current Status
The ML service is **STILL RUNNING OLD CODE**. 

**Proof:** The health check shows `{'features_count': 18, 'model_loaded': True, 'status': 'healthy'}` but it's missing the `code_version` and `predict_batch_line` fields that were added in version 2.0.

## Quick Fix (Easiest Method)

### Option 1: Use the Force Restart Script
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\FORCE_RESTART.bat
```

This script will:
1. Stop the service
2. Verify it's stopped
3. Start it again
4. Verify it's running the new code

### Option 2: Manual Restart

1. **Stop the service:**
   ```powershell
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   .\stop_ml_service.bat
   ```

2. **Wait 10 seconds** for it to fully stop.

3. **Verify it's stopped:**
   ```powershell
   netstat -ano | findstr :8501
   ```
   If you see output, kill the process:
   ```powershell
   taskkill /F /PID <PID_NUMBER>
   ```

4. **Start the service:**
   ```powershell
   .\start_ml_service.bat
   ```
   Or use:
   ```powershell
   .\start_ml_simple.bat
   ```

5. **Verify it's running NEW code:**
   ```powershell
   python -c "import requests; r = requests.get('http://localhost:8501/health'); print(r.json())"
   ```
   
   You should see:
   ```json
   {
     "status": "healthy",
     "model_loaded": true,
     "features_count": 18,
     "code_version": "2.0",
     "predict_batch_line": 287
   }
   ```
   
   If you DON'T see `"code_version": "2.0"`, the service is still running old code!

## Why This Matters

The old code has numpy array boolean ambiguity bugs that cause:
```
ValueError: The truth value of an array with more than one element is ambiguous. Use a.any() or a.all()
```

All these bugs have been fixed in version 2.0, but the service must be restarted to load the new code.

## After Restart

Once you see `"code_version": "2.0"` in the health check, test a prediction:
```powershell
python -c "import requests; import json; data = {'instances': [[0.0]*22]}; r = requests.post('http://localhost:8501/v1/models/vuln_predictor:predict', json=data); print('Status:', r.status_code); print('Success!' if r.status_code == 200 else r.text[:200])"
```

It should return `Status: 200` and `Success!`

