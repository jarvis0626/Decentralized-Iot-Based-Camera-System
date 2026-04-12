# 🚀 Quick Start - ML Service (Background Mode)

## ✅ One-Command Start

Simply run:
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\start_ml_service.ps1
```

**Or double-click:** `start_ml_service.bat`

The service will:
- ✅ Start automatically in the background
- ✅ Run even after you close the terminal
- ✅ Be ready for your backend to connect

## 🛑 Stop the Service

```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\stop_ml_service.ps1
```

**Or double-click:** `stop_ml_service.bat`

## ✅ Verify It's Running

```powershell
curl http://localhost:8501/health
```

Should return: `{"status":"healthy","model_loaded":true,"features_count":18}`

## 📋 Complete Setup Steps

1. **Start ML Service** (background):
   ```powershell
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   .\start_ml_service.ps1
   ```

2. **Start Backend**:
   ```powershell
   cd D:\Downloads\CCTV\dics_backend
   mvn spring-boot:run
   ```

3. **Check Frontend**: Open `http://localhost:3000` - ML Threat Prediction should show "Available" ✅

That's it! The ML service runs in the background automatically.

