# 🚀 Quick Start Guide

## Option 1: Easy Way (Recommended)

**Just double-click:** `start_all_services.bat`

This will automatically:
- Fix PowerShell execution policy if needed
- Check all prerequisites
- Start all services

---

## Option 2: If You Get PowerShell Error

If you see "running scripts is disabled", run this first:

**Double-click:** `fix_powershell_policy.bat`

Then run: `start_all_services.bat`

---

## Option 3: Manual Fix

Open PowerShell and run:
```powershell
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser
```

Then run:
```powershell
.\start_all_services.ps1
```

---

## What Gets Started

1. **ML Engine (FastAPI)** - Port 8000
2. **Java Backend (Spring Boot)** - Port 9090  
3. **Frontend (Vite)** - Port 5173

All services open in separate windows. The browser will open automatically.

---

## First Time Setup

The script will automatically:
- ✅ Create Python virtual environment
- ✅ Install Python dependencies
- ✅ Install frontend dependencies (npm)
- ✅ Check all prerequisites

**You only need to install:**
- Python 3.10+
- Maven
- Node.js 18+
- PostgreSQL

See `INSTALL_PREREQUISITES.md` for installation instructions.

---

## Troubleshooting

### "Maven not found"
Install Maven: https://maven.apache.org/download.cgi

### "Python not found"  
Install Python: https://www.python.org/downloads/
Make sure to check "Add Python to PATH"

### "Node not found"
Install Node.js: https://nodejs.org/

### Port already in use
Stop other services using ports 8000, 9090, or 5173

---

## Manual Start (If Script Doesn't Work)

### Terminal 1: ML Engine
```powershell
cd ml-engine
python -m venv venv
.\venv\Scripts\Activate.ps1
pip install -r requirements.txt
python api.py
```

### Terminal 2: Backend
```powershell
mvn spring-boot:run
```

### Terminal 3: Frontend
```powershell
cd ..\dics_frontend
npm install
npm run dev
```

---

**That's it!** 🎉

