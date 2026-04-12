# 🚀 IntelliJ IDE - ML Integration Setup Guide

## Overview

When using IntelliJ IDE, here's what you need to run and what IntelliJ handles automatically:

### ✅ What IntelliJ Can Run
- **Backend (Spring Boot)** - Can run directly from IntelliJ
- **Maven builds** - Handled by IntelliJ
- **Code compilation** - Automatic

### ⚠️ What Still Needs to Run Separately
- **ML Service (TensorFlow Serving)** - Must run separately (Python background service)
- **Frontend (React/Vite)** - Must run separately (npm dev server)
- **PostgreSQL Database** - Must run separately (unless using Docker)

---

## Quick Start for IntelliJ Users

### Step 1: Start ML Service (Required - Separate Terminal)

The ML service is a **Python background process** that must run independently:

**Option A: PowerShell Script (Recommended)**
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\start_ml_service.ps1
```

**Option B: Manual Python Command**
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
python tf_serving_wrapper.py
```

**Keep this terminal open!** The ML service must stay running.

**Verify it's running:**
```powershell
curl http://localhost:8501/health
```

Should return: `{"status":"healthy","model_loaded":true,"features_count":18}`

---

### Step 2: Run Backend from IntelliJ

1. **Open Project in IntelliJ**
   - File → Open → Select `dics_backend` folder
   - Wait for IntelliJ to index and sync Maven

2. **Run Spring Boot Application**
   - Find `DicsBackendApplication.java` in `src/main/java/com/dics/dics_backend/`
   - Right-click → **Run 'DicsBackendApplication'**
   - Or click the green play button ▶️ next to the main method

3. **Verify Backend Started**
   - Check IntelliJ console for: `Started DicsBackendApplication`
   - Backend runs on: `http://localhost:8080` (or port 9090 if configured)

---

### Step 3: Start Frontend (Required - Separate Terminal)

The frontend is a **Node.js application** that must run separately:

```powershell
cd D:\Downloads\CCTV\dics_frontend
npm run dev
```

**Keep this terminal open!** Frontend runs on: `http://localhost:3000`

---

## IntelliJ Configuration Tips

### 1. Maven Auto-Import
- IntelliJ should auto-detect `pom.xml`
- If not: Right-click `pom.xml` → Maven → Reload Project

### 2. Run Configuration
- IntelliJ creates a run configuration automatically
- You can edit it: Run → Edit Configurations
- Ensure "Working directory" points to project root

### 3. Auto-Compile
- IntelliJ compiles automatically on save
- Check: File → Settings → Build → Compiler → Build project automatically

### 4. Application Properties
- IntelliJ reads `application.yml` automatically
- No special configuration needed

---

## Running Everything Together

### Terminal 1: ML Service (Background)
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
.\start_ml_service.ps1
```

### IntelliJ: Backend (Spring Boot)
- Run `DicsBackendApplication` from IntelliJ
- Or use: Run → Run 'DicsBackendApplication'

### Terminal 2: Frontend (Dev Server)
```powershell
cd D:\Downloads\CCTV\dics_frontend
npm run dev
```

---

## IntelliJ Run Configurations

### Create Custom Run Configuration

1. **Run → Edit Configurations**
2. **Click + → Application**
3. **Configure:**
   - Name: `DICS Backend`
   - Main class: `com.dics.dics_backend.DicsBackendApplication`
   - Working directory: `$PROJECT_DIR$`
   - Use classpath of module: `dics_backend`

4. **VM Options (Optional):**
   ```
   -Dspring.profiles.active=dev
   -Ddics.ml.tf-serving-url=http://localhost:8501
   ```

5. **Environment Variables (Optional):**
   ```
   TF_SERVING_URL=http://localhost:8501
   ML_WARMUP_ENABLED=true
   ```

---

## Debugging in IntelliJ

### Debug Backend
1. Set breakpoints in Java code
2. Right-click `DicsBackendApplication` → **Debug 'DicsBackendApplication'**
3. IntelliJ will pause at breakpoints

### Debug ML Integration
- Set breakpoints in:
  - `MLHealthMonitor.java`
  - `MLInferenceServiceImpl.java`
  - `MLPredictionController.java`

### View Logs
- IntelliJ console shows Spring Boot logs
- Check for: `ML Health Monitor initialized`
- Check for: `ML model health check passed`

---

## Common IntelliJ Issues

### Issue: "Cannot resolve symbol"
**Solution:**
1. File → Invalidate Caches → Invalidate and Restart
2. Maven → Reload Project
3. File → Sync Project with Gradle Files (if applicable)

### Issue: "Port already in use"
**Solution:**
- Change port in `application.yml`:
  ```yaml
  server:
    port: 9091  # Change from 9090
  ```

### Issue: "ML model unavailable"
**Solution:**
1. Verify ML service is running: `curl http://localhost:8501/health`
2. Check backend logs in IntelliJ console
3. Verify `application.yml` has correct ML config

### Issue: "Maven dependencies not found"
**Solution:**
1. Right-click `pom.xml` → Maven → Reload Project
2. View → Tool Windows → Maven → Reload All Maven Projects
3. File → Settings → Build → Build Tools → Maven → Check "Use Maven wrapper"

---

## IntelliJ Shortcuts

- **Run**: `Shift + F10`
- **Debug**: `Shift + F9`
- **Stop**: `Ctrl + F2`
- **Build Project**: `Ctrl + F9`
- **Maven Reload**: `Ctrl + Shift + O` (in Maven tool window)

---

## Recommended IntelliJ Plugins

- **Lombok Plugin** - Required for Lombok annotations
- **Spring Boot Assistant** - Enhanced Spring Boot support
- **Database Navigator** - For PostgreSQL connection

---

## Workflow Summary

### Daily Development Workflow

1. **Start ML Service** (Terminal 1)
   ```powershell
   cd ml-engine
   .\start_ml_service.ps1
   ```

2. **Open IntelliJ** → Run Backend
   - Click Run button ▶️ or `Shift + F10`

3. **Start Frontend** (Terminal 2)
   ```powershell
   cd dics_frontend
   npm run dev
   ```

4. **Develop & Test**
   - IntelliJ auto-compiles on save
   - Backend auto-restarts (if DevTools enabled)
   - Frontend hot-reloads automatically

5. **Stop Everything**
   - IntelliJ: Stop button or `Ctrl + F2`
   - ML Service: `.\stop_ml_service.ps1` or close terminal
   - Frontend: `Ctrl + C` in terminal

---

## Why ML Service Runs Separately

The ML service (TensorFlow Serving wrapper) is a **Python process** that:
- Runs independently of the Java backend
- Needs to stay running in the background
- Provides REST API on port 8501
- Cannot be run from IntelliJ (it's not a Java application)

**Think of it like:**
- Backend = Your Java application (runs in IntelliJ)
- ML Service = External service (like a database, runs separately)
- Frontend = Your React app (runs separately)

---

## Quick Verification

After starting everything, verify:

1. **ML Service:**
   ```powershell
   curl http://localhost:8501/health
   ```

2. **Backend (from IntelliJ console):**
   - Look for: `Started DicsBackendApplication`
   - Test: `curl http://localhost:8080/api/ml/health`

3. **Frontend:**
   - Open: `http://localhost:3000`
   - Check ML Model Status shows "Available"

---

## Summary

✅ **IntelliJ handles:** Backend (Spring Boot)  
⚠️ **Still need to run separately:**
- ML Service (Python background process)
- Frontend (npm dev server)
- Database (PostgreSQL)

The ML service **must** run separately because it's a Python application, not a Java application that IntelliJ can run directly.

---

## Need Help?

- Check IntelliJ console for errors
- Verify ML service is running: `curl http://localhost:8501/health`
- Check backend logs in IntelliJ
- Verify all services are on correct ports

