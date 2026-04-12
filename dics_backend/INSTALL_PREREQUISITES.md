# 📦 Prerequisites Installation Guide

This guide will help you install all required software to run the DICS system.

---

## ✅ Required Software

### 1. Python 3.10+ (Required for ML Engine)

**Download:** https://www.python.org/downloads/

**Installation:**
1. Download Python 3.10 or newer
2. Run installer
3. ✅ **IMPORTANT:** Check "Add Python to PATH" during installation
4. Click "Install Now"

**Verify:**
```powershell
python --version
# Should show: Python 3.10.x or higher
```

---

### 2. Maven (Required for Java Backend)

**You DON'T need to install Spring Boot separately!** Maven will download it automatically.

**Option A: Using Chocolatey (Recommended)**
```powershell
# Install Chocolatey first: https://chocolatey.org/install
choco install maven
```

**Option B: Manual Installation**
1. Download: https://maven.apache.org/download.cgi
2. Download the `apache-maven-X.X.X-bin.zip` file
3. Extract to `C:\Program Files\Apache\maven`
4. Add to PATH:
   - Open System Properties → Environment Variables
   - Add `C:\Program Files\Apache\maven\bin` to PATH

**Verify:**
```powershell
mvn --version
# Should show: Apache Maven X.X.X
```

**Note:** Maven will automatically download Spring Boot and all dependencies when you run `mvn spring-boot:run` for the first time.

---

### 3. Node.js 18+ (Required for Frontend)

**Download:** https://nodejs.org/

**Installation:**
1. Download LTS version (18.x or higher)
2. Run installer
3. Use default settings
4. ✅ Check "Add to PATH" if option appears

**Verify:**
```powershell
node --version
# Should show: v18.x.x or higher

npm --version
# Should show: 9.x.x or higher
```

---

### 4. PostgreSQL (Required for Backend Database)

**Download:** https://www.postgresql.org/download/windows/

**Installation:**
1. Download PostgreSQL installer
2. Run installer
3. Set password (remember it!)
4. Use default port 5432
5. Complete installation

**Create Database:**
1. Open pgAdmin or psql
2. Create database:
   ```sql
   CREATE DATABASE postgres;
   ```

**Update `application.yml`** if needed:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/postgres
    username: postgres
    password: YOUR_PASSWORD  # Change this
```

---

### 5. WSL (Optional - For Zeek and Suricata)

**Only needed if you want full PCAP analysis with Zeek/Suricata**

**Installation:**
```powershell
# Run as Administrator
wsl --install
```

After installation, restart your computer, then:
```bash
# In WSL terminal
sudo apt-get update
sudo apt-get install zeek suricata
```

**Note:** The system will work without WSL, but will use ML-only mode (no Zeek/Suricata).

---

### 6. Npcap (Optional - For RTSP Capture on Windows)

**Only needed for continuous RTSP stream monitoring**

**Download:** https://npcap.com/

**Installation:**
1. Download Npcap installer
2. Run as Administrator
3. Use default settings
4. Restart computer after installation

**Verify:**
```powershell
# Check if Npcap is installed
Get-NetAdapter | Where-Object {$_.InterfaceDescription -like "*Npcap*"}
```

---

## 🚀 Quick Install Script (Using Chocolatey)

If you have Chocolatey installed, you can install everything at once:

```powershell
# Run PowerShell as Administrator
choco install python maven nodejs postgresql -y
```

---

## ✅ Verification Checklist

Run these commands to verify everything is installed:

```powershell
# Check Python
python --version
# Expected: Python 3.10.x or higher

# Check Maven
mvn --version
# Expected: Apache Maven X.X.X

# Check Node.js
node --version
# Expected: v18.x.x or higher

npm --version
# Expected: 9.x.x or higher

# Check PostgreSQL (if installed)
psql --version
# Expected: psql (PostgreSQL) X.X
```

---

## 🎯 After Installation

Once all prerequisites are installed:

1. **Run the startup script:**
   ```powershell
   cd D:\SIH_Hackathon_Model\CCTV\dics_backend
   .\start_all_services.ps1
   ```

2. **Or start manually:**
   - See `FIRST_TIME_SETUP.md` for step-by-step instructions

---

## ❓ Troubleshooting

### "Maven not found"
- Make sure Maven is added to PATH
- Restart terminal after installation
- Try: `refreshenv` (if using Chocolatey)

### "Python not found"
- Reinstall Python and check "Add to PATH"
- Or manually add Python to PATH:
  - `C:\Python3XX` and `C:\Python3XX\Scripts`

### "Node not found"
- Reinstall Node.js
- Restart terminal
- Check PATH includes Node.js installation directory

### "Port already in use"
- Stop other services using ports 8000, 9090, or 5173
- Or change ports in configuration files

---

## 📝 Notes

- **Spring Boot is included** - No need to install separately! Maven downloads it automatically.
- **First Maven run is slow** - Maven downloads all dependencies on first run (can take 5-10 minutes)
- **Python virtual environment** - The startup script creates this automatically
- **Frontend dependencies** - The startup script installs these automatically

---

**Ready to go?** Run `start_all_services.ps1`! 🚀


