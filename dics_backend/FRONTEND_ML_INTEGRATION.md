# 🎨 Frontend ML Integration - Complete Guide

## ✅ What Was Added

### 1. API Client
- **`src/api/ml.ts`** - Complete ML API client with TypeScript types
  - `mlApi.getHealth()` - Check ML service health
  - `mlApi.getStatus()` - Check model availability
  - `mlApi.predict()` - Get threat predictions

### 2. Page Component
- **`src/pages/MLPredictions.tsx`** - Complete ML prediction page
  - Device selector (auto-fills form from existing devices)
  - Prediction form with all required fields
  - Real-time results display
  - Threat type visualization
  - Confidence scores
  - Top predictions
  - Mitigation recommendations

### 3. Navigation
- Added "ML Predictions" to sidebar
- Added route `/ml-predictions` to App.tsx
- Icon: Brain (purple theme)

## 🚀 How to Use

### Step 1: Setup Model Files

**Windows PowerShell:**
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

### Step 2: Start TensorFlow Serving Wrapper

```bash
cd ml-engine
python tf_serving_wrapper.py
```

Wait for: `[INFO] Starting server on port 8501`

### Step 3: Start Backend

```bash
mvn spring-boot:run
```

### Step 4: Start Frontend

```bash
cd dics_frontend
npm run dev
```

### Step 5: Access ML Predictions

1. Open browser: `http://localhost:3000`
2. Click "ML Predictions" in sidebar
3. Either:
   - Select a device from dropdown (auto-fills form)
   - Or manually fill the form
4. Click "Predict Threat"
5. View results in the right panel

## 🎨 Features

### Device Selector
- Dropdown shows all discovered devices
- Selecting a device auto-fills:
  - Device ID (IP)
  - Vendor, Model
  - Firmware version
  - Open ports count
  - CVE count
  - Port list

### Prediction Form
- Required fields: Device ID, Open Ports, CVE Count
- Optional fields: All other metadata
- Real-time validation
- Loading states

### Results Display
- **Threat Type**: Color-coded (Green=Benign, Yellow=PortScan, Red=DDOS/C&C)
- **Confidence**: Percentage with color coding
- **Top Predictions**: Top 3 predictions with probabilities
- **Recommendations**: Actionable mitigation steps

## 📱 UI Components

### Status Indicator
- Green: Model available and ready
- Red: Model unavailable (shows message to start TF Serving)

### Results Panel
- Threat type badge (color-coded)
- Confidence meter
- Top predictions list
- Recommendations with icons

## 🔧 Integration Points

### With Device Scanning
The ML prediction can be triggered automatically after device discovery:
1. Device is scanned and discovered
2. Device metadata is collected
3. ML prediction is called automatically
4. Results are stored with device record

### With Dashboard
ML predictions can be displayed on dashboard:
- Show high-risk predictions
- Display confidence scores
- Link to full prediction details

## 🐛 Troubleshooting

### Issue: "ML Model Unavailable" shown

**Solution:**
1. Check TF Serving wrapper is running: `curl http://localhost:8501/health`
2. Check backend can connect: `curl http://localhost:8080/api/ml/health`
3. Verify model files exist in `ml-engine/models/vuln_predictor/1/artifacts/`

### Issue: Form doesn't auto-fill from device

**Solution:**
1. Make sure devices are loaded (check Devices page)
2. Verify device has required fields (IP, ports, CVEs)
3. Check browser console for errors

### Issue: Prediction fails

**Solution:**
1. Check backend logs for errors
2. Verify all required fields are filled
3. Check TF Serving is responding: `curl http://localhost:8501/v1/models/vuln_predictor`

## 📊 Example Usage

### Manual Prediction
1. Fill form:
   - Device ID: `CAM-001`
   - Open Ports: `5`
   - CVE Count: `3`
   - Max CVSS: `7.5`
2. Click "Predict Threat"
3. View results:
   - Threat: PortScan
   - Confidence: 85%
   - Recommendations: Block IP, review firewall, enable IDS

### Device-Based Prediction
1. Select device from dropdown
2. Form auto-fills with device data
3. Optionally modify fields
4. Click "Predict Threat"
5. View results

## 🎯 Next Steps

1. **Auto-prediction**: Trigger ML prediction automatically after device scan
2. **Batch prediction**: Predict multiple devices at once
3. **Prediction history**: Store and display prediction history
4. **Alerting**: Send alerts for high-confidence threats
5. **Dashboard integration**: Show ML predictions on dashboard

---

**Status:** ✅ Complete and Ready
**Last Updated:** 2025-01-XX

