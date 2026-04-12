# 🚀 First Time Setup Guide

This guide will help you run the complete system for the first time, including the ML engine with PCAP analysis and continuous monitoring.

## Prerequisites

Before starting, make sure you have:
- ✅ Python 3.10+ installed
- ✅ Java 17+ and Maven installed
- ✅ Node.js 18+ and npm installed
- ✅ PostgreSQL database running (for backend)
- ✅ WSL installed (for Zeek and Suricata on Windows)

---

## Step 1: Setup Python Environment for ML Engine

Open a terminal and navigate to the ML engine directory:

```powershell
cd D:\SIH_Hackathon_Model\CCTV\dics_backend\ml-engine
```

### Install Python Dependencies

```powershell
# Create virtual environment (recommended)
python -m venv venv

# Activate virtual environment
.\venv\Scripts\Activate.ps1

# Install dependencies
pip install -r requirements.txt
```

**Note:** If you get an execution policy error, run:
```powershell
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser
```

---

## Step 2: Start the FastAPI ML Engine

Keep the terminal from Step 1 open and run:

```powershell
# Make sure you're in ml-engine directory and venv is activated
python api.py
```

You should see:
```
INFO:     Started server process
INFO:     Waiting for application startup.
INFO:     Application startup complete.
INFO:     Uvicorn running on http://0.0.0.0:8000
```

**✅ Keep this terminal open!** The ML engine must be running for PCAP analysis and monitoring to work.

---

## Step 3: Setup Database (PostgreSQL)

Make sure PostgreSQL is running and the database is set up:

1. Start PostgreSQL service
2. Create database (if not exists):
   ```sql
   CREATE DATABASE postgres;
   ```
3. Update `application.yml` if needed with your database credentials

---

## Step 4: Start the Java Backend

Open a **NEW terminal** window:

```powershell
cd D:\SIH_Hackathon_Model\CCTV\dics_backend
```

### Option A: Using Maven (Recommended)

```powershell
mvn spring-boot:run
```

### Option B: Using IntelliJ IDEA

1. Open IntelliJ IDEA
2. Open the `dics_backend` folder as a project
3. Wait for Maven to download dependencies
4. Run `DicsBackendApplication.java`

You should see:
```
Started DicsBackendApplication in X.XXX seconds
```

**✅ Keep this terminal open!** The backend should be running on `http://localhost:9090`

---

## Step 5: Start the Frontend

Open a **NEW terminal** window:

```powershell
cd D:\SIH_Hackathon_Model\CCTV\dics_frontend
```

### Install Dependencies (First Time Only)

```powershell
npm install
```

### Start Development Server

```powershell
npm run dev
```

You should see:
```
VITE vX.X.X  ready in XXX ms

➜  Local:   http://localhost:5173/
➜  Network: use --host to expose
```

**✅ Keep this terminal open!** The frontend should be running on `http://localhost:5173`

---

## Step 6: Verify Everything is Working

### 6.1 Check ML Engine Status

Open browser and go to:
- **ML Engine Status**: http://localhost:8000/status
- **ML Engine Health**: http://localhost:8000/ (should show the web UI)

### 6.2 Check Backend Status

- **Backend Health**: http://localhost:9090/api/ml/health
- **Pipeline Status**: http://localhost:9090/api/pcap/status

### 6.3 Check Frontend

- Open: http://localhost:5173
- Navigate to **ML Predictions** page
- You should see three tabs:
  1. **Device Analysis** - For device threat prediction
  2. **PCAP Analysis** - For PCAP file analysis
  3. **Continuous Monitoring** - For RTSP stream monitoring

---

## Step 7: Test PCAP Analysis

1. Go to the **PCAP Analysis** tab in the frontend
2. Check the **Pipeline Status** - it should show:
   - ✅ Zeek: Available (if WSL is set up)
   - ✅ ML Model: Available
   - ✅ Suricata: Available (if WSL is set up)
   - ✅ RTSP Capture: Available (if Npcap is installed)

3. Upload a PCAP file:
   - Click "Select PCAP File"
   - Choose a `.pcap` or `.pcapng` file
   - Click "Analyze PCAP"
   - Wait for results

**Note:** You can use test PCAP files from `dics_backend/ml-engine/uploads/` or `dics_backend/test_pcaps/`

---

## Step 8: Test Continuous Monitoring

1. Go to the **Continuous Monitoring** tab
2. Enter an RTSP stream URL:
   ```
   rtsp://username:password@192.168.1.100:554/stream
   ```
3. Click **Start Monitoring**
4. Watch the real-time threat counts update

**Note:** Make sure:
- The RTSP stream is actively playing (e.g., in VLC)
- Npcap is installed on Windows
- You have administrator privileges

---

## Troubleshooting

### ML Engine Not Starting

**Error: `ModuleNotFoundError`**
```powershell
# Make sure virtual environment is activated
.\venv\Scripts\Activate.ps1
pip install -r requirements.txt
```

**Error: `Port 8000 already in use`**
```powershell
# Find and kill the process
netstat -ano | findstr :8000
taskkill /PID <PID> /F
```

### Backend Can't Connect to ML Engine

**Error: `Connection refused`**
- Make sure ML engine is running on port 8000
- Check `application.yml` has correct `fastapi-url`:
  ```yaml
  dics:
    ml:
      fastapi-url: http://localhost:8000
  ```

### Pipeline Components Unavailable

**Zeek/Suricata: Unavailable**
- Install WSL if not installed: `wsl --install`
- Install Zeek in WSL: `sudo apt-get install zeek`
- Install Suricata in WSL: `sudo apt-get install suricata`

**RTSP Capture: Unavailable**
- Install Npcap: https://npcap.com/
- Make sure you're running as Administrator
- Restart after installation

### Frontend Can't Connect to Backend

**Error: `Network Error`**
- Check backend is running on port 9090
- Check `VITE_API_BASE_URL` in frontend `.env` file (if exists)
- Default should be: `http://localhost:9090`

---

## Quick Reference: All Services

| Service | Port | URL | Status Check |
|---------|------|-----|--------------|
| **ML Engine (FastAPI)** | 8000 | http://localhost:8000 | http://localhost:8000/status |
| **Java Backend** | 9090 | http://localhost:9090 | http://localhost:9090/api/ml/health |
| **Frontend** | 5173 | http://localhost:5173 | Open in browser |

---

## Next Steps

Once everything is running:

1. ✅ Test PCAP analysis with sample files
2. ✅ Test continuous monitoring with an RTSP stream
3. ✅ Explore the Device Analysis tab for threat predictions
4. ✅ Check the pipeline status to ensure all components are available

---

## Need Help?

- Check logs in each terminal window for errors
- Verify all prerequisites are installed
- Make sure all three services are running simultaneously
- Check firewall settings if connections fail

**Happy detecting! 🎯**


