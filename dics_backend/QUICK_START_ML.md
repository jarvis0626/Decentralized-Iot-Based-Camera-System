# ⚡ Quick Start - ML Integration

## 🎯 3-Step Setup

### 1️⃣ Setup Model Files

```powershell
# Windows
cd ml-engine
.\setup_model_files.ps1

# Linux/Mac
cd ml-engine
chmod +x setup_model_files.sh && ./setup_model_files.sh
```

### 2️⃣ Start Services

**Terminal 1:**
```bash
cd ml-engine
python tf_serving_wrapper.py
```

**Terminal 2:**
```bash
mvn spring-boot:run
```

**Terminal 3:**
```bash
cd dics_frontend
npm run dev
```

### 3️⃣ Use It!

1. Open: `http://localhost:3000`
2. Click: **ML Predictions** (sidebar)
3. Select device or fill form
4. Click: **Predict Threat**
5. View results! 🎉

## ✅ Verify It Works

```bash
# Check TF Serving
curl http://localhost:8501/health

# Check Backend
curl http://localhost:8080/api/ml/health

# Test Prediction
curl -X POST http://localhost:8080/api/ml/predict \
  -H "Content-Type: application/json" \
  -d '{"device_id":"test","open_ports":5,"cve_count":3,"max_cvss_score":7.5}'
```

## 🐛 Quick Fixes

- **Model not found?** Run `setup_model_files.ps1` again
- **Port in use?** Change port in `tf_serving_wrapper.py` to 8502
- **Can't connect?** Check both services are running

See `COMPLETE_RUN_GUIDE.md` for detailed instructions.

