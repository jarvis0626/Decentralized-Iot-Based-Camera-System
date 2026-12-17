# 🔐 CCTV Integrity System - Complete Master Guide

**Version**: 2.0.0  
**Last Updated**: 2024  
**Status**: Production Ready

---

## 📋 Table of Contents

1. [Quick Start (5 Minutes)](#quick-start-5-minutes)
2. [Project Overview](#project-overview)
3. [System Architecture](#system-architecture)
4. [Prerequisites](#prerequisites)
5. [Installation & Setup](#installation--setup)
6. [Running the System](#running-the-system)
7. [Frontend UI](#frontend-ui)
8. [Backend APIs](#backend-apis)
9. [ML Model Integration](#ml-model-integration)
10. [Blockchain Integration](#blockchain-integration)
11. [Configuration](#configuration)
12. [Testing & Verification](#testing--verification)
13. [Troubleshooting](#troubleshooting)
14. [Security](#security)
15. [Development Guide](#development-guide)
16. [Demo & Presentation](#demo--presentation)

---

## ⚡ Quick Start (5 Minutes)

**For users who already have everything installed and just want to run the system:**

### Quick Start: Command Line

**Step 1: Start PostgreSQL**
```bash
# Windows: Services → Start PostgreSQL
# Linux: sudo systemctl start postgresql
# macOS: brew services start postgresql
```

**Step 2: Start ML Service**
```bash
cd D:\Downloads\CCTV\dics_backend\ml-engine
python tf_serving_wrapper.py
# Wait for: "Server is ready"
```

**Step 3: Start Backend**
```bash
cd D:\Downloads\CCTV\dics_backend
mvn spring-boot:run
# Wait for: "Started DicsBackendApplication"
```

**Step 4: Start Frontend**
```bash
cd D:\Downloads\CCTV\dics_backend
python -m http.server 8000
```

**Step 5: Open Browser**
```
http://localhost:8000/blockchain-ui.html
Login: admin / admin
```

### Quick Start: IntelliJ IDEA

**Step 1: Start PostgreSQL** (External - Services or command)

**Step 2: Start ML Service** (IntelliJ Terminal)
```bash
cd ml-engine
python tf_serving_wrapper.py
```

**Step 3: Run Backend** (IntelliJ)
- Open `DicsBackendApplication.java`
- Click Run ▶️ or `Shift+F10`

**Step 4: Start Frontend** (IntelliJ Terminal)
```bash
python -m http.server 8000
```

**Step 5: Open Browser**
```
http://localhost:8000/blockchain-ui.html
Login: admin / admin
```

**That's it!** 🎉

**For detailed IntelliJ instructions, see [Option B: IntelliJ IDEA](#option-b-intellij-idea-recommended-for-development) section below.**

---

## 🎯 Project Overview

The CCTV Integrity System is a comprehensive blockchain-backed video integrity verification platform with ML-powered vulnerability detection. It ensures tamper-proof storage of CCTV metadata and provides real-time integrity verification.

### Key Features

- ✅ **Blockchain-Backed Tamper Detection** - Immutable hash storage
- ✅ **Edge Agent Integration** - Signature-verified submissions
- ✅ **Canonical JSON Hashing** - Deterministic, recursive hashing
- ✅ **Automated Hashing** - Scheduled and manual triggers
- ✅ **Verification API** - Real-time integrity checks
- ✅ **Chain Visualization** - Multi-peer blockchain visualization
- ✅ **ML Model Integration** - 20GB vulnerability prediction model
- ✅ **Production-Ready Frontend** - Complete browser-based UI
- ✅ **100% Dynamic** - No demo data, fully operational

---

## 🏗️ System Architecture

```
┌─────────────────┐     ┌──────────────────┐     ┌─────────────────┐
│   Frontend UI   │────▶│  Spring Boot     │────▶│   PostgreSQL    │
│  (blockchain-ui │     │    Backend       │     │    Database     │
│     .html)      │     │   (Port 9090)    │     │   (Port 5432)   │
└─────────────────┘     └──────────────────┘     └─────────────────┘
                               │
                               │
                        ┌──────┴──────┐
                        │             │
                  ┌─────▼─────┐  ┌───▼──────────┐
                  │ TensorFlow │  │  Blockchain  │
                  │  Serving   │  │   (Simulated │
                  │ (Port 8501)│  │   or Fabric) │
                  └────────────┘  └──────────────┘
```

### Components

1. **Frontend UI** - Single-page HTML application
2. **Spring Boot Backend** - REST API server
3. **PostgreSQL Database** - Data persistence
4. **TensorFlow Serving** - ML model inference
5. **Blockchain** - Hash storage (simulated or Hyperledger Fabric)

---

## 📦 Prerequisites

### Required Software

1. **Java 21** - JDK 21 or higher
   ```bash
   java -version  # Should show 21.x.x
   ```

2. **Maven 3.8+** - Build tool
   ```bash
   mvn -version
   ```

3. **PostgreSQL 14+** - Database
   ```bash
   psql --version
   ```

4. **Python 3.9+** - For ML service
   ```bash
   python --version
   ```

5. **Node.js 18+** (Optional) - For frontend hosting
   ```bash
   node --version
   ```

### Required Services

- PostgreSQL running on `localhost:5432`
- Python environment with TensorFlow

### System Requirements

- **RAM**: Minimum 8GB (16GB recommended for ML model)
- **Disk**: 25GB+ free space (20GB for ML model)
- **OS**: Windows 10+, Linux, or macOS

---

## 🚀 Installation & Setup

### Step 1: Clone/Download Project

```bash
# Navigate to project directory
cd D:\Downloads\CCTV\dics_backend

# Verify project structure
ls  # or dir on Windows
# Should see: pom.xml, src/, ml-engine/, blockchain-ui.html
```

### Step 2: Database Setup (PostgreSQL)

#### 2.1 Install PostgreSQL

**Windows:**
1. Download from: https://www.postgresql.org/download/windows/
2. Run installer
3. Remember the password you set for `postgres` user
4. Default port: 5432

**Linux:**
```bash
sudo apt-get update
sudo apt-get install postgresql postgresql-contrib
sudo systemctl start postgresql
sudo systemctl enable postgresql
```

**macOS:**
```bash
brew install postgresql
brew services start postgresql
```

#### 2.2 Verify PostgreSQL is Running

**Windows:**
- Open Services (Win+R → services.msc)
- Find "postgresql-x64-XX" service
- Ensure it's "Running"

**Linux/macOS:**
```bash
sudo systemctl status postgresql  # Linux
brew services list | grep postgresql  # macOS
```

#### 2.3 Create Database and User

**Method 1: Using psql Command Line**
```bash
# Connect to PostgreSQL
psql -U postgres

# In psql prompt, run:
CREATE DATABASE postgres;
CREATE USER postgres WITH PASSWORD '2004';
GRANT ALL PRIVILEGES ON DATABASE postgres TO postgres;
\q  # Exit psql
```

**Method 2: Using pgAdmin (Windows)**
1. Open pgAdmin
2. Right-click "Databases" → Create → Database
3. Name: `postgres`
4. Right-click "Login/Group Roles" → Create → Login/Group Role
5. Name: `postgres`, Password: `2004`
6. Grant privileges

#### 2.4 Test Database Connection

```bash
psql -U postgres -d postgres -h localhost
# Enter your PostgreSQL password
# Should connect successfully
# Type \q to exit
```

#### 2.5 Update Configuration (if needed)

Edit `src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/postgres
    username: postgres
    password: ${SPRING_DATASOURCE_PASSWORD:}  # Set SPRING_DATASOURCE_PASSWORD
```

### Step 3: Backend Setup (Spring Boot)

#### 3.1 Verify Java Installation

```bash
java -version
# Should show: openjdk version "21.x.x" or higher

javac -version
# Should show: javac 21.x.x
```

**If Java not installed:**
- Download JDK 21 from: https://adoptium.net/
- Install and set JAVA_HOME environment variable

#### 3.2 Verify Maven Installation

```bash
mvn -version
# Should show: Apache Maven 3.8.x or higher
```

**If Maven not installed:**
- Download from: https://maven.apache.org/download.cgi
- Or use Maven Wrapper: `.\mvnw` (Windows) or `./mvnw` (Linux/macOS)

#### 3.3 Build Project

```bash
# Navigate to project root
cd D:\Downloads\CCTV\dics_backend

# Clean and build
mvn clean install

# Expected output:
# [INFO] BUILD SUCCESS
# [INFO] Total time: XX.XXX s
```

**If build fails:**
- Check Java version: `java -version` (must be 21+)
- Check Maven version: `mvn -version`
- Review error messages
- Try: `mvn clean install -U` (force update dependencies)

#### 3.4 Verify Dependencies

```bash
mvn dependency:tree
# Should list all dependencies without errors
```

#### 3.5 Check Configuration

Review `src/main/resources/application.yml`:
- Database connection settings
- Server port (default: 9090)
- Blockchain configuration
- ML service URL

### Step 4: ML Model Setup

#### 4.1 Navigate to ML Engine

```bash
cd D:\Downloads\CCTV\dics_backend\ml-engine
```

#### 4.2 Verify Python Installation

```bash
python --version
# Should show: Python 3.9.x or higher

# Or try:
python3 --version
```

**If Python not installed:**
- Download from: https://www.python.org/downloads/
- Ensure "Add Python to PATH" is checked during installation

#### 4.3 Install Python Dependencies

```bash
# Create virtual environment (recommended)
python -m venv venv

# Activate virtual environment
# Windows:
venv\Scripts\activate
# Linux/macOS:
source venv/bin/activate

# Install dependencies
pip install -r requirements.txt

# Expected packages:
# tensorflow, flask, numpy, pandas, etc.
```

**If pip install fails:**
- Upgrade pip: `python -m pip install --upgrade pip`
- Install specific version: `pip install tensorflow==2.x.x`
- Check Python version compatibility

#### 4.4 Verify Model Files

```bash
# Check model directory structure
ls models/  # or dir on Windows

# Should see model files:
# - .h5 (Keras format)
# - .pb (TensorFlow format)
# - SavedModel/ directory
```

**Model Location:**
- Expected: `D:\Downloads\CCTV\dics_backend\ml-engine\models\`
- Or: `D:\Downloads\CCTV\dics_backend\ml-engine\models\vuln_predictor\1\`

#### 4.5 Test ML Service (Optional)

```bash
# Start ML service
python tf_serving_wrapper.py

# Expected output:
# [INFO] Starting TensorFlow Serving wrapper...
# [INFO] Model loaded successfully
# [INFO] Server running on http://localhost:8501

# In another terminal, test:
curl http://localhost:8501/health
# Should return: {"status":"healthy","model_loaded":true}
```

**If ML service fails:**
- Check model files exist
- Verify TensorFlow installation: `python -c "import tensorflow; print(tensorflow.__version__)"`
- Check port 8501 is not in use
- Review error messages in console

### Step 5: Frontend Setup

#### 5.1 Locate Frontend File

```bash
# Verify file exists
ls blockchain-ui.html  # or dir blockchain-ui.html on Windows

# File location:
# D:\Downloads\CCTV\dics_backend\blockchain-ui.html
```

#### 5.2 Verify No Build Required

- Frontend is a single HTML file
- No npm install needed
- No build process required
- Ready to serve immediately

#### 5.3 Configure Backend URL (if needed)

**Default Configuration:**
- Backend URL: `http://localhost:9090`
- No changes needed if backend runs on default port

**To Change Backend URL:**
1. Open `blockchain-ui.html` in text editor
2. Find: `const CONFIG = { apiBase: 'http://localhost:9090', ... }`
3. Change to your backend URL
4. Save file

**Or set via browser console:**
```javascript
window.__API_BASE__ = 'http://your-backend-url:9090';
```

#### 5.4 Test Frontend (Optional)

You can open the HTML file directly in browser:
- Double-click `blockchain-ui.html`
- Or: `file:///D:/Downloads/CCTV/dics_backend/blockchain-ui.html`

**Note:** Some features may not work without HTTP server due to CORS

---

## 🏃 Running the System

### Prerequisites Check

Before starting, verify all services are ready:

```bash
# 1. Check PostgreSQL
psql -U postgres -d postgres -c "SELECT version();"
# Should return PostgreSQL version

# 2. Check Java
java -version
# Should show Java 21+

# 3. Check Maven
mvn -version
# Should show Maven 3.8+

# 4. Check Python
python --version
# Should show Python 3.9+
```

### Option A: Complete System (Recommended)

**You need 4 terminals/command prompts open simultaneously.**

#### Terminal 1: PostgreSQL Service

**Windows:**
1. Press `Win + R`
2. Type: `services.msc`
3. Find "postgresql-x64-XX" service
4. Right-click → Start (if not running)
5. Verify status is "Running"

**Or via Command Prompt (as Administrator):**
```cmd
net start postgresql-x64-XX
```

**Linux:**
```bash
sudo systemctl start postgresql
sudo systemctl status postgresql
# Should show: active (running)
```

**macOS:**
```bash
brew services start postgresql
brew services list | grep postgresql
# Should show: started
```

**Verify PostgreSQL:**
```bash
psql -U postgres -d postgres -c "SELECT 1;"
# Should return: 1
```

#### Terminal 2: ML Service (TensorFlow Serving)

**Step-by-Step:**

1. **Open new terminal/command prompt**

2. **Navigate to ML engine directory:**
   ```bash
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   ```

3. **Activate virtual environment (if created):**
   ```bash
   # Windows:
   venv\Scripts\activate
   # Linux/macOS:
   source venv/bin/activate
   ```

4. **Start ML Service:**

   **Option A: Using PowerShell Script (Windows)**
   ```powershell
   .\start_ml_service.ps1
   ```

   **Option B: Manual Start**
   ```bash
   python tf_serving_wrapper.py
   ```

5. **Wait for startup messages:**
   ```
   [INFO] Starting TensorFlow Serving wrapper...
   [INFO] Loading model from: D:\Downloads\CCTV\dics_backend\ml-engine\models\...
   [INFO] Model loaded successfully
   [INFO] Starting server on port 8501
   [INFO] Server is ready
   ```

6. **Keep this terminal open!** ML service must stay running.

7. **Verify ML Service (in new terminal):**
   ```bash
   curl http://localhost:8501/health
   ```
   
   **Expected Response:**
   ```json
   {
     "status": "healthy",
     "model_loaded": true,
     "features_count": 18
   }
   ```

   **If curl not available (Windows):**
   ```powershell
   # Use PowerShell
   Invoke-WebRequest -Uri http://localhost:8501/health
   # Or open in browser: http://localhost:8501/health
   ```

**Troubleshooting ML Service:**
- Port 8501 in use: Change port or stop conflicting service
- Model not found: Verify model files exist in `ml-engine/models/`
- Python errors: Check dependencies: `pip list`
- Memory errors: Ensure 16GB+ RAM available

#### Terminal 3: Spring Boot Backend

**Step-by-Step:**

1. **Open new terminal/command prompt**

2. **Navigate to project root:**
   ```bash
   cd D:\Downloads\CCTV\dics_backend
   ```

3. **Verify database connection:**
   - Ensure PostgreSQL is running (Terminal 1)
   - Check `application.yml` has correct database settings

4. **Start Backend:**

   **Option A: Using Maven (Recommended)**
   ```bash
   mvn spring-boot:run
   ```

   **Option B: Using Maven Wrapper**
   ```bash
   # Windows:
   .\mvnw spring-boot:run
   # Linux/macOS:
   ./mvnw spring-boot:run
   ```

   **Option C: Build JAR and Run**
   ```bash
   # Build
   mvn clean package
   
   # Run
   java -jar target/dics_backend-0.0.1-SNAPSHOT.jar
   ```

5. **Wait for startup:**
   ```
   [INFO] Starting DicsBackendApplication
   [INFO] Started DicsBackendApplication in X.XXX seconds
   [INFO] Tomcat started on port(s): 9090 (http)
   ```

6. **Keep this terminal open!** Backend must stay running.

7. **Verify Backend:**
   ```bash
   curl http://localhost:9090/api/blockchain/test
   ```
   
   **Expected Response:**
   ```
   SHA256 of DICS = <hash>
   ```

   **Or test in browser:**
   ```
   http://localhost:9090/api/blockchain/test
   ```

   **Check Swagger UI:**
   ```
   http://localhost:9090/swagger-ui.html
   ```

**Troubleshooting Backend:**
- Port 9090 in use: Change port in `application.yml`
- Database connection failed: Check PostgreSQL is running
- Build errors: Run `mvn clean install` first
- JVM errors: Check Java version (must be 21+)

#### Terminal 4: Frontend UI (HTTP Server)

**Step-by-Step:**

1. **Open new terminal/command prompt**

2. **Navigate to project root:**
   ```bash
   cd D:\Downloads\CCTV\dics_backend
   ```

3. **Start HTTP Server:**

   **Option A: Python HTTP Server (Recommended)**
   ```bash
   python -m http.server 8000
   ```
   
   **If Python 3:**
   ```bash
   python3 -m http.server 8000
   ```

   **Option B: Node.js HTTP Server**
   ```bash
   npx http-server -p 8000
   ```
   
   **If npx not available, install:**
   ```bash
   npm install -g http-server
   http-server -p 8000
   ```

   **Option C: VS Code Live Server**
   1. Install "Live Server" extension in VS Code
   2. Right-click `blockchain-ui.html`
   3. Select "Open with Live Server"

4. **Server should start:**
   ```
   Serving HTTP on 0.0.0.0 port 8000
   ```

5. **Keep this terminal open!** HTTP server must stay running.

6. **Access Frontend UI:**
   - Open browser
   - Navigate to: `http://localhost:8000/blockchain-ui.html`
   - Or: `http://127.0.0.1:8000/blockchain-ui.html`

7. **Login:**
   - Username: `admin`
   - Password: `admin`
   - Click "Login"

8. **Verify Connection:**
   - After login, you should see dashboard
   - Network status should load
   - Blockchain chains should appear

**Troubleshooting Frontend:**
- Port 8000 in use: Use different port: `python -m http.server 8001`
- Can't connect to backend: Check backend is running on port 9090
- CORS errors: Verify CORS config in backend `SecurityConfig.java`
- Blank page: Check browser console (F12) for errors

### Complete Startup Sequence

**Order of Operations:**
1. ✅ Start PostgreSQL (Terminal 1)
2. ✅ Start ML Service (Terminal 2) - Wait for "Server is ready"
3. ✅ Start Backend (Terminal 3) - Wait for "Started DicsBackendApplication"
4. ✅ Start Frontend Server (Terminal 4)
5. ✅ Open browser and login

**Verification Checklist:**
- [ ] PostgreSQL running: `psql -U postgres -d postgres -c "SELECT 1;"`
- [ ] ML Service healthy: `curl http://localhost:8501/health`
- [ ] Backend responding: `curl http://localhost:9090/api/blockchain/test`
- [ ] Frontend accessible: `http://localhost:8000/blockchain-ui.html`
- [ ] Can login to UI: `admin` / `admin`

### Option B: IntelliJ IDEA (Recommended for Development)

**IntelliJ can run the backend directly, but ML Service and Frontend still need separate terminals.**

#### Step 1: Open Project in IntelliJ

1. **Launch IntelliJ IDEA**

2. **Open Project:**
   - File → Open (or `Ctrl+O` / `Cmd+O`)
   - Navigate to: `D:\Downloads\CCTV\dics_backend`
   - Select the `dics_backend` folder (not parent directory)
   - Click "OK"

3. **Wait for IntelliJ to:**
   - Index files (progress bar at bottom)
   - Sync Maven project (notification will appear)
   - Download dependencies (first time only)

4. **Verify Project Structure:**
   - Check Project view (left sidebar)
   - Should see: `src/`, `pom.xml`, `ml-engine/`, `blockchain-ui.html`
   - Maven tool window should show project

#### Step 2: Configure IntelliJ Settings

1. **Set Java SDK:**
   - File → Project Structure (`Ctrl+Alt+Shift+S` / `Cmd+;`)
   - Project → SDK: Select Java 21
   - If not available: Download JDK 21 from Adoptium

2. **Maven Settings:**
   - File → Settings → Build, Execution, Deployment → Build Tools → Maven
   - Ensure "Use Maven wrapper" is checked
   - Maven home: Use bundled or system Maven

3. **Enable Annotation Processing:**
   - File → Settings → Build, Execution, Deployment → Compiler → Annotation Processors
   - Check "Enable annotation processing"

#### Step 3: Start PostgreSQL (External)

**IntelliJ cannot run PostgreSQL - use external method:**

**Windows:**
- Services → Start PostgreSQL
- Or Command Prompt (as Admin): `net start postgresql-x64-XX`

**Linux:**
```bash
sudo systemctl start postgresql
```

**macOS:**
```bash
brew services start postgresql
```

**Verify:**
```bash
psql -U postgres -d postgres -c "SELECT 1;"
```

#### Step 4: Start ML Service (External Terminal)

**IntelliJ cannot run Python services - use external terminal:**

1. **Open External Terminal:**
   - IntelliJ: View → Tool Windows → Terminal
   - Or use system terminal/command prompt

2. **Navigate and Start:**
   ```bash
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   
   # Activate virtual environment (if created)
   venv\Scripts\activate  # Windows
   # or
   source venv/bin/activate  # Linux/macOS
   
   # Start ML Service
   python tf_serving_wrapper.py
   ```

3. **Wait for:**
   ```
   [INFO] Server is ready
   ```

4. **Keep this terminal open!**

5. **Verify (in new terminal or IntelliJ terminal):**
   ```bash
   curl http://localhost:8501/health
   ```

#### Step 5: Run Backend from IntelliJ

**Method 1: Run Main Class (Recommended)**

1. **Locate Main Class:**
   - In Project view: `src/main/java/com/dics/dics_backend/DicsBackendApplication.java`
   - Or use Search: `Ctrl+Shift+N` → type "DicsBackendApplication"

2. **Run Application:**
   - Right-click `DicsBackendApplication.java`
   - Select: **Run 'DicsBackendApplication'**
   - Or click green play button ▶️ next to `main()` method
   - Or press `Shift+F10` (Windows/Linux) / `Ctrl+R` (macOS)

3. **Watch Console:**
   - Bottom panel → "Run" tab
   - Should see:
     ```
     [INFO] Starting DicsBackendApplication
     [INFO] Started DicsBackendApplication in X.XXX seconds
     ```

4. **Verify Backend:**
   - Console should show: "Tomcat started on port(s): 9090"
   - Or test: `curl http://localhost:9090/api/blockchain/test`

**Method 2: Run Configuration**

1. **Create Run Configuration:**
   - Run → Edit Configurations (`Alt+Shift+F10` → `E`)
   - Click `+` → Application
   - Configure:
     - **Name**: `DICS Backend`
     - **Main class**: `com.dics.dics_backend.DicsBackendApplication`
     - **Working directory**: `$PROJECT_DIR$`
     - **Use classpath of module**: `dics_backend`
     - **JRE**: 21

2. **Optional: VM Options:**
   ```
   -Dspring.profiles.active=dev
   -Ddics.ml.tf-serving-url=http://localhost:8501
   ```

3. **Optional: Environment Variables:**
   ```
   TF_SERVING_URL=http://localhost:8501
   ML_WARMUP_ENABLED=true
   ```

4. **Save and Run:**
   - Click "OK"
   - Select configuration from dropdown
   - Click Run ▶️ or press `Shift+F10`

**Method 3: Maven Run**

1. **Open Maven Tool Window:**
   - View → Tool Windows → Maven
   - Or: Right sidebar → Maven tab

2. **Run Spring Boot:**
   - Expand: `dics_backend` → `Plugins` → `spring-boot`
   - Double-click: `spring-boot:run`
   - Or right-click → Run

3. **Watch Output:**
   - Maven tool window → "Run" tab
   - Should see build and startup logs

#### Step 6: Start Frontend (External Terminal)

**IntelliJ cannot run HTTP server - use external terminal:**

1. **Open External Terminal:**
   - IntelliJ: View → Tool Windows → Terminal
   - Or use system terminal

2. **Navigate and Start:**
   ```bash
   cd D:\Downloads\CCTV\dics_backend
   python -m http.server 8000
   ```

3. **Keep terminal open!**

4. **Access UI:**
   - Browser: `http://localhost:8000/blockchain-ui.html`
   - Login: `admin` / `admin`

#### Step 7: Debug Backend (Optional)

**IntelliJ Debugging:**

1. **Set Breakpoints:**
   - Click left margin in code editor (red dot appears)
   - Or press `Ctrl+F8` on line

2. **Debug Application:**
   - Right-click `DicsBackendApplication.java`
   - Select: **Debug 'DelliBackendApplication'**
   - Or press `Shift+F9`

3. **Debug Controls:**
   - `F8`: Step Over
   - `F7`: Step Into
   - `F9`: Resume
   - `Shift+F8`: Step Out

4. **View Variables:**
   - Debug tool window → Variables tab
   - Hover over variables in code

#### IntelliJ Tips & Tricks

**1. Auto-Import:**
- IntelliJ auto-imports dependencies
- If missing: `Alt+Enter` on red code

**2. Maven Reload:**
- Right-click `pom.xml` → Maven → Reload Project
- Or: Maven tool window → Reload All Maven Projects

**3. Code Completion:**
- `Ctrl+Space`: Code completion
- `Ctrl+Shift+Space`: Smart completion

**4. Quick Navigation:**
- `Ctrl+N`: Go to Class
- `Ctrl+Shift+N`: Go to File
- `Ctrl+B`: Go to Declaration
- `Alt+F7`: Find Usages

**5. Run/Debug Shortcuts:**
- `Shift+F10`: Run
- `Shift+F9`: Debug
- `Ctrl+F2`: Stop
- `Ctrl+F5`: Rerun

**6. View Logs:**
- Run tool window → Console tab
- Filter logs: Type in search box
- Scroll to bottom: `Ctrl+End`

**7. Database Connection (Optional):**
- View → Tool Windows → Database
- Add PostgreSQL connection:
  - Host: `localhost`
  - Port: `5432`
  - Database: `postgres`
  - User: `postgres`
  - Password: `2004`

**8. Terminal in IntelliJ:**
- View → Tool Windows → Terminal
- Multiple terminals: Click `+` in terminal tab
- Split terminal: Right-click tab → Split

#### IntelliJ Troubleshooting

**Issue: "Cannot resolve symbol"**
- Solution:
  1. File → Invalidate Caches → Invalidate and Restart
  2. Maven → Reload Project
  3. File → Sync Project with Gradle Files (if applicable)

**Issue: "Port already in use"**
- Solution:
  1. Change port in `application.yml`: `server.port: 9091`
  2. Or stop process using port:
     ```bash
     # Windows:
     netstat -ano | findstr :9090
     taskkill /PID <pid> /F
     ```

**Issue: "Maven dependencies not found"**
- Solution:
  1. Right-click `pom.xml` → Maven → Reload Project
  2. View → Tool Windows → Maven → Reload All
  3. File → Settings → Maven → Check "Use Maven wrapper"

**Issue: "ML model unavailable"**
- Solution:
  1. Verify ML service running: `curl http://localhost:8501/health`
  2. Check backend logs in IntelliJ console
  3. Verify `application.yml` has correct ML config

**Issue: "Database connection failed"**
- Solution:
  1. Verify PostgreSQL running
  2. Check connection string in `application.yml`
  3. Test connection: `psql -U postgres -d postgres`

#### IntelliJ Workflow Summary

**Daily Development:**
1. ✅ Open IntelliJ → Project loads automatically
2. ✅ Start PostgreSQL (external)
3. ✅ Start ML Service (IntelliJ Terminal or external)
4. ✅ Run Backend (IntelliJ Run button ▶️)
5. ✅ Start Frontend (IntelliJ Terminal or external)
6. ✅ Develop & Test
7. ✅ Debug with breakpoints (if needed)

**Why Some Services Run Externally:**
- **PostgreSQL**: Database service, not a Java application
- **ML Service**: Python application, not Java
- **Frontend Server**: HTTP server, can run in IntelliJ terminal but simpler externally

**What IntelliJ Handles:**
- ✅ Backend compilation
- ✅ Maven dependency management
- ✅ Code completion and navigation
- ✅ Debugging and breakpoints
- ✅ Auto-reload (with Spring DevTools)
- ✅ Git integration
- ✅ Code formatting and inspection

### Option C: Docker (If Available)

```bash
# Start all services
docker-compose -f docker-compose.ml.yml up -d

# Check logs
docker-compose -f docker-compose.ml.yml logs -f
```

---

## 🖥️ Frontend UI

### Access

1. **Start HTTP Server**
   ```bash
   python -m http.server 8000
   ```

2. **Open Browser**
   ```
   http://localhost:8000/blockchain-ui.html
   ```

3. **Login**
   - Username: `admin`
   - Password: `admin`

### Features

#### 1. Network Status
- View all blockchain peers
- See block counts and head hashes
- Auto-refresh every 30 seconds

#### 2. Blockchain Chains
- Visual block cards (360px width)
- Tamper detection highlighting
- Block editing and recomputation
- Peer synchronization
- Export chain as JSON

#### 3. Hash Processing
- Manual trigger: "Run Now"
- Schedule configuration
- Progress tracking

#### 4. Submit & Verify
- **Submit**: Upload metadata, preview canonical JSON, compute hash, submit
- **Verify**: Compare hashes, show tamper evidence

#### 5. ML Prediction
- Input device features
- Get vulnerability predictions
- View recommendations
- Model status monitoring

#### 6. Live Logs
- Server-Sent Events streaming
- Filter by level (INFO/WARN/ERROR)
- Download logs

#### 7. Admin Controls
- Start/Stop TF-Serving
- Warmup model
- Restart backend

### Mock Mode

Run UI without backend:
```javascript
// In browser console or add to HTML
window.__MOCK__ = true;
```

### Presentation Mode

Click "Presentation Mode" button for:
- Larger fonts and buttons
- Simplified controls
- Better visibility for demos

**Keyboard Shortcuts:**
- `P` - Toggle presentation mode
- `T` - Toggle tech mode
- `R` - Refresh network
- `S` - Sync peers

---

## 🔌 Backend APIs

### Base URL
```
http://localhost:9090
```

### Authentication

#### POST /api/auth/login
```bash
curl -X POST http://localhost:9090/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin"}'
```

**Response:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "expires": "2024-01-16T10:30:00Z",
  "username": "admin",
  "role": "admin"
}
```

### Blockchain Endpoints

#### POST /api/blockchain/submit
```bash
curl -X POST http://localhost:9090/api/blockchain/submit \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{
    "cameraId": "CAM-001",
    "segmentStart": "2024-01-15T00:00:00",
    "segmentEnd": "2024-01-15T12:00:00",
    "dvrId": "DVR-001",
    "firmwareVersion": "v2.1.0"
  }'
```

#### POST /api/blockchain/verify
```bash
curl -X POST http://localhost:9090/api/blockchain/verify \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{
    "cameraId": "CAM-001",
    "segmentStart": "2024-01-15T00:00:00",
    "segmentEnd": "2024-01-15T12:00:00"
  }'
```

#### GET /api/blockchain/chain?peer=A
```bash
curl http://localhost:9090/api/blockchain/chain?peer=A \
  -H "Authorization: Bearer <token>"
```

#### GET /api/blockchain/network
```bash
curl http://localhost:9090/api/blockchain/network \
  -H "Authorization: Bearer <token>"
```

#### POST /api/blockchain/recompute
```bash
curl -X POST http://localhost:9090/api/blockchain/recompute \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"peer":"A"}'
```

#### POST /api/blockchain/sync
```bash
curl -X POST http://localhost:9090/api/blockchain/sync \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"from":"A","to":["B","C"]}'
```

### Hash Processing

#### POST /api/hash/run
```bash
curl -X POST http://localhost:9090/api/hash/run \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"segmentType":"morning"}'
```

### ML Prediction

#### POST /api/predict
```bash
curl -X POST http://localhost:9090/api/predict \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{
    "deviceId": "DEV-001",
    "openPorts": 5,
    "cveCount": 3,
    "maxCvssScore": 8.5,
    "firmwareAgeDays": 400
  }'
```

#### GET /api/ml/status
```bash
curl http://localhost:9090/api/ml/status \
  -H "Authorization: Bearer <token>"
```

### Logs

#### GET /api/logs?tail=200
```bash
curl http://localhost:9090/api/logs?tail=200 \
  -H "Authorization: Bearer <token>"
```

#### GET /api/logs/stream (SSE)
```bash
curl http://localhost:9090/api/logs/stream \
  -H "Authorization: Bearer <token>"
```

### Admin Endpoints

#### POST /api/admin/service/start
```bash
curl -X POST http://localhost:9090/api/admin/service/start \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"service":"tf-serving"}'
```

#### POST /api/admin/model/warmup
```bash
curl -X POST http://localhost:9090/api/admin/model/warmup \
  -H "Authorization: Bearer <token>"
```

---

## 🤖 ML Model Integration

### Model Location
```
D:\Downloads\CCTV\dics_backend\ml-engine
```

### Starting ML Service

#### Method 1: PowerShell Script (Windows - Recommended)

**Step-by-Step:**
1. Open PowerShell
2. Navigate to ML engine:
   ```powershell
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   ```
3. Run startup script:
   ```powershell
   .\start_ml_service.ps1
   ```
4. Wait for startup messages:
   ```
   [INFO] Starting TensorFlow Serving wrapper...
   [INFO] Model loaded successfully
   [INFO] Server running on http://localhost:8501
   ```
5. Keep PowerShell window open

#### Method 2: Manual Start (All Platforms)

**Step-by-Step:**
1. Open terminal/command prompt
2. Navigate to ML engine:
   ```bash
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   ```
3. Activate virtual environment (if created):
   ```bash
   # Windows:
   venv\Scripts\activate
   # Linux/macOS:
   source venv/bin/activate
   ```
4. Start service:
   ```bash
   python tf_serving_wrapper.py
   ```
5. Wait for: `[INFO] Server is ready`
6. Keep terminal open

#### Method 3: Background Service (Windows)

**Using start_ml_service.ps1:**
- Script runs service in background
- Check `ml_service.pid` file for process ID
- Stop with: `.\stop_ml_service.ps1`

### Verify ML Service is Running

**Method 1: Health Check Endpoint**
```bash
curl http://localhost:8501/health
```

**Expected Response:**
```json
{
  "status": "healthy",
  "model_loaded": true,
  "features_count": 18
}
```

**Method 2: Browser**
- Open: `http://localhost:8501/health`
- Should see JSON response

**Method 3: Backend Health Check**
```bash
curl http://localhost:9090/api/ml/health
```

**Method 4: Check Process (Windows)**
```powershell
Get-Process | Where-Object {$_.ProcessName -like "*python*"}
# Should see Python process running
```

**Method 5: Check Port (Windows)**
```powershell
netstat -ano | findstr :8501
# Should show LISTENING on port 8501
```

### Model Formats Supported

- **SavedModel** (TensorFlow) - Preferred format
  - Location: `models/vuln_predictor/1/`
  - Structure: `saved_model.pb` + `variables/` directory

- **.h5** (Keras) - Auto-converted to SavedModel
  - Location: `models/*.h5`
  - Conversion: Automatic via `convert_to_tf_serving.py`

- **.pb** (Protocol Buffer) - Direct loading
  - Location: `models/*.pb`
  - Direct TensorFlow format

### Model File Structure

```
ml-engine/
├── models/
│   ├── vuln_predictor/
│   │   └── 1/
│   │       ├── saved_model.pb
│   │       └── variables/
│   │           ├── variables.data-00000-of-00001
│   │           └── variables.index
│   └── *.h5 (Keras models)
├── tf_serving_wrapper.py
├── requirements.txt
└── start_ml_service.ps1
```

### Configuration

**Backend Configuration** (`src/main/resources/application.yml`):
```yaml
dics:
  ml:
    tf-serving-url: http://localhost:8501
    model-name: vuln_predictor
    timeout-seconds: 30
    warmup-enabled: true
    health-check-interval-seconds: 30
    health-check-timeout-seconds: 5
```

**ML Service Configuration:**
- Port: 8501 (default, can be changed in `tf_serving_wrapper.py`)
- Model path: Auto-detected from `ml-engine/models/`
- Logs: Console output

### Testing ML Service

**Test 1: Health Check**
```bash
curl http://localhost:8501/health
```

**Test 2: Model Prediction (via Backend)**
```bash
curl -X POST http://localhost:9090/api/predict \
  -H "Content-Type: application/json" \
  -d '{
    "deviceId": "TEST-001",
    "openPorts": 5,
    "cveCount": 3,
    "maxCvssScore": 8.5
  }'
```

**Test 3: Direct TensorFlow Serving**
```bash
curl -X POST http://localhost:8501/v1/models/vuln_predictor:predict \
  -H "Content-Type: application/json" \
  -d '{"instances": [[0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0]]}'
```

### Troubleshooting ML Service

#### Issue 1: Model Not Loading

**Symptoms:**
- Error: "Model not found"
- Error: "Failed to load model"

**Solutions:**
1. Check model path exists:
   ```bash
   ls ml-engine/models/  # or dir on Windows
   ```
2. Verify model format:
   - SavedModel: Check for `saved_model.pb`
   - .h5: Check file exists
3. Check Python dependencies:
   ```bash
   pip list | grep tensorflow
   # Should show: tensorflow 2.x.x
   ```
4. Review error logs in console

#### Issue 2: Port 8501 Already in Use

**Symptoms:**
- Error: "Address already in use"
- Port conflict

**Solutions:**
1. Find process using port:
   ```bash
   # Windows:
   netstat -ano | findstr :8501
   # Linux/macOS:
   lsof -i :8501
   ```
2. Stop conflicting service:
   ```bash
   # Windows:
   taskkill /PID <pid> /F
   # Linux/macOS:
   kill <pid>
   ```
3. Or change port in `tf_serving_wrapper.py`

#### Issue 3: Memory Issues

**Symptoms:**
- Out of memory errors
- Service crashes
- Slow performance

**Solutions:**
1. Ensure 16GB+ RAM available
2. Close other applications
3. Reduce model batch size
4. Use smaller model if available

#### Issue 4: Python Dependencies Missing

**Symptoms:**
- Import errors
- Module not found

**Solutions:**
1. Install requirements:
   ```bash
   pip install -r ml-engine/requirements.txt
   ```
2. Verify installation:
   ```bash
   python -c "import tensorflow; print(tensorflow.__version__)"
   ```
3. Check Python version: Must be 3.9+

#### Issue 5: Service Won't Start

**Symptoms:**
- Script exits immediately
- No error messages

**Solutions:**
1. Run manually to see errors:
   ```bash
   python tf_serving_wrapper.py
   ```
2. Check Python path:
   ```bash
   which python  # or where python on Windows
   ```
3. Verify file permissions
4. Check disk space (model needs 20GB+)

### Stopping ML Service

**Method 1: Keyboard Interrupt**
- Press `Ctrl + C` in terminal running service

**Method 2: Stop Script (Windows)**
```powershell
cd ml-engine
.\stop_ml_service.ps1
```

**Method 3: Kill Process**
```bash
# Windows:
taskkill /F /IM python.exe
# Linux/macOS:
pkill -f tf_serving_wrapper
```

### ML Service Logs

**View Logs:**
- Console output (if running manually)
- Log file (if configured)
- Backend logs (via `/api/logs` endpoint)

**Log Levels:**
- INFO: Normal operations
- WARN: Warnings (non-critical)
- ERROR: Errors (service may fail)

---

## ⛓️ Blockchain Integration

### Modes

1. **Simulated** (Default)
   - Stores blocks in PostgreSQL
   - No external blockchain required
   - Full functionality for demos

2. **Hyperledger Fabric** (Production)
   - Requires Fabric network setup
   - Real blockchain integration
   - Configure in `application.yml`

### Configuration

```yaml
dics:
  blockchain:
    enabled: true
    mode: simulated  # or "fabric"
    peer-id: A
    producer-id: DICS_Backend
```

### Block Structure

Each block contains:
- **Index**: Sequential block number
- **Hash**: SHA-256 of block header
- **Previous Hash**: Link to previous block
- **Data Hash**: Hash of canonical metadata
- **Transaction ID**: Unique TX identifier
- **Peer ID**: Blockchain peer identifier
- **Tampered Flag**: Integrity status

### Database Tables

- `blockchain_block` - Stores blockchain blocks
- `video_hash_log` - Stores video segment hashes

---

## ⚙️ Configuration

### Application Configuration

File: `src/main/resources/application.yml`

#### Database
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/postgres
    username: postgres
    password: ${SPRING_DATASOURCE_PASSWORD:}
```

#### Video Integrity
```yaml
dics:
  video-integrity:
    enabled: true
    simulate-video-checksum: true
    morning-cron: "0 5 0 * * ?"
    evening-cron: "0 5 0 * * ?"
```

#### Blockchain
```yaml
dics:
  blockchain:
    enabled: true
    mode: simulated
    peer-id: A
    producer-id: DICS_Backend
```

#### ML
```yaml
dics:
  ml:
    tf-serving-url: http://localhost:8501
    model-name: vuln_predictor
    timeout-seconds: 30
```

### Environment Variables

```bash
# Windows PowerShell
$env:DICS_VIDEO_INTEGRITY_ENABLED="true"
$env:DICS_BLOCKCHAIN_ENABLED="true"
$env:TF_SERVING_URL="http://localhost:8501"

# Linux/macOS
export DICS_VIDEO_INTEGRITY_ENABLED=true
export DICS_BLOCKCHAIN_ENABLED=true
export TF_SERVING_URL=http://localhost:8501
```

---

## 🧪 Testing & Verification

### 1. Test Backend

```bash
# Test hash endpoint
curl http://localhost:9090/api/blockchain/test

# Test network
curl http://localhost:9090/api/blockchain/network
```

### 2. Test ML Service

```bash
# Health check
curl http://localhost:8501/health

# Test prediction
curl -X POST http://localhost:9090/api/predict \
  -H "Content-Type: application/json" \
  -d '{
    "deviceId": "TEST-001",
    "openPorts": 5,
    "cveCount": 3
  }'
```

### 3. Test Frontend

1. Open `http://localhost:8000/blockchain-ui.html`
2. Login with `admin` / `admin`
3. Test each feature:
   - Submit hash
   - Verify integrity
   - View chains
   - Run ML prediction

### 4. Test Canonical Hash Parity

**Frontend:**
```javascript
// In browser console
const test = {a: 1, b: 2, c: {d: 3, e: 4}};
computeCanonicalHash(test).then(hash => console.log(hash));
```

**Backend:**
```bash
curl -X POST http://localhost:9090/api/blockchain/submit \
  -H "Content-Type: application/json" \
  -d '{
    "cameraId": "TEST",
    "segmentStart": "2024-01-15T00:00:00",
    "segmentEnd": "2024-01-15T12:00:00"
  }'
```

Compare hashes - they should match!

---

## 🔧 Troubleshooting

### Backend Won't Start

1. **Port Already in Use**
   ```yaml
   # Change port in application.yml
   server:
     port: 9091
   ```

2. **Database Connection Failed**
   - Verify PostgreSQL is running
   - Check connection string
   - Verify credentials

3. **Maven Build Fails**
   ```bash
   mvn clean install -U
   ```

### ML Service Issues

1. **Service Not Starting**
   ```bash
   # Check Python version
   python --version  # Should be 3.9+
   
   # Install dependencies
   pip install -r ml-engine/requirements.txt
   ```

2. **Model Not Found**
   - Verify model path: `D:\Downloads\CCTV\dics_backend\ml-engine`
   - Check model files exist
   - Verify file permissions

3. **Port 8501 in Use**
   ```bash
   # Windows: Find process
   netstat -ano | findstr :8501
   
   # Kill process
   taskkill /PID <pid> /F
   ```

### Frontend Issues

1. **Can't Connect to Backend**
   - Check backend is running on port 9090
   - Verify CORS configuration
   - Check browser console for errors

2. **Authentication Fails**
   - Verify `/api/auth/login` endpoint exists
   - Check JWT secret in backend
   - Try mock mode: `window.__MOCK__ = true`

3. **Logs Not Streaming**
   - Check `/api/logs/stream` endpoint
   - Verify SSE support in browser
   - Check network tab

### Database Issues

1. **Tables Not Created**
   ```yaml
   # Ensure in application.yml
   spring:
     jpa:
       hibernate:
         ddl-auto: update
   ```

2. **Connection Timeout**
   - Verify PostgreSQL is running
   - Check firewall settings
   - Verify connection string

---

## 🔒 Security

### Production Checklist

1. **Change JWT Secret**
   ```yaml
   jwt:
     secret: your-strong-random-key-minimum-32-characters
   ```

2. **Enable HTTPS**
   - Configure SSL/TLS certificates
   - Update CORS to HTTPS only

3. **Restrict CORS**
   ```yaml
   cors:
     allowed-origins: https://yourdomain.com
   ```

4. **Add Rate Limiting**
   - Implement Spring Security rate limiting
   - 5 requests/minute for auth
   - 100 requests/minute for APIs

5. **Enable CSRF**
   - Add CSRF protection
   - Validate tokens

6. **Input Validation**
   - Validate all JSON inputs
   - Sanitize user inputs
   - Prevent injection attacks

7. **Audit Logging**
   - Log all admin actions
   - Track authentication attempts
   - Monitor suspicious activity

### Security Best Practices

- Use strong passwords
- Rotate JWT secrets regularly
- Keep dependencies updated
- Regular security audits
- Monitor logs for anomalies

---

## 💻 Development Guide

### Project Structure

```
dics_backend/
├── src/
│   ├── main/
│   │   ├── java/com/dics/dics_backend/
│   │   │   ├── Controller/      # REST endpoints
│   │   │   ├── Service/          # Business logic
│   │   │   ├── Model/            # Entity models
│   │   │   ├── Repo/             # Data repositories
│   │   │   ├── Dto/              # Data transfer objects
│   │   │   ├── Config/           # Configuration
│   │   │   └── Util/             # Utilities
│   │   └── resources/
│   │       └── application.yml   # Configuration
│   └── test/                     # Unit tests
├── ml-engine/                    # ML service
├── blockchain-ui.html           # Frontend UI
├── pom.xml                      # Maven config
└── README.md                    # This file
```

### Adding New Features

1. **New API Endpoint**
   - Create controller method
   - Add service layer
   - Update frontend UI
   - Add to API documentation

2. **New Database Table**
   - Create entity model
   - Create repository
   - Update schema (Flyway or JPA)

3. **New Frontend Feature**
   - Add UI elements
   - Add JavaScript functions
   - Add API calls
   - Test in mock mode

### Code Style

- Follow Java naming conventions
- Use Lombok for boilerplate
- Add Javadoc comments
- Write unit tests
- Follow REST API best practices

---

## 🎬 Demo & Presentation

### Quick Demo (5 minutes)

1. **Login** (30s)
   - Open UI, login as admin

2. **View Network** (45s)
   - Show blockchain peers
   - Explain block structure

3. **Submit Hash** (60s)
   - Submit video metadata
   - Show canonical hash
   - Display TX ID

4. **Verify Integrity** (45s)
   - Verify same metadata
   - Show "MATCH" result

5. **Detect Tampering** (60s)
   - Edit block data
   - Recompute chain
   - Show tamper flag

6. **ML Prediction** (45s)
   - Enter device features
   - Show vulnerability assessment
   - Display recommendations

### Presentation Mode

1. Click "Presentation Mode" button
2. Larger fonts and buttons
3. Simplified controls
4. Better visibility

### Keyboard Shortcuts

- `P` - Toggle presentation mode
- `T` - Toggle tech mode
- `R` - Refresh network
- `S` - Sync peers
- `N` - Next step (in demo)

---

## 📚 Additional Resources

### API Documentation

- Swagger UI: `http://localhost:9090/swagger-ui.html`
- API Docs: `http://localhost:9090/v3/api-docs`

### Useful Commands

```bash
# Build project
mvn clean package

# Run tests
mvn test

# Check dependencies
mvn dependency:tree

# Start with profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Logs Location

- Backend: Console output or `logs/` directory
- ML Service: Console output
- Frontend: Browser console (F12)

---

## 🆘 Support

### Common Issues

1. **Backend won't start** → Check port, database, logs
2. **ML service fails** → Check Python, model path, dependencies
3. **Frontend can't connect** → Check backend URL, CORS, network
4. **Authentication fails** → Check JWT secret, endpoint

### Getting Help

1. Check browser console (F12)
2. Check backend logs
3. Verify all services running
4. Test in mock mode first
5. Review configuration files

---

## 📝 Changelog

### Version 2.0.0 (Current)
- ✅ Complete frontend UI
- ✅ All backend APIs implemented
- ✅ ML model integration
- ✅ Blockchain visualization
- ✅ Comprehensive documentation

### Version 1.0.0
- Initial release
- Basic blockchain integration
- ML model support

---

## 📄 License

[Your License Here]

---

## 👥 Contributors

[Your Team/Contributors]

---

**Last Updated**: 2024  
**Maintained By**: DICS Team  
**Status**: ✅ Production Ready

---

## 🚀 Quick Start Summary

```bash
# 1. Start PostgreSQL
# 2. Start ML Service
cd ml-engine && python tf_serving_wrapper.py

# 3. Start Backend
mvn spring-boot:run

# 4. Start Frontend
python -m http.server 8000

# 5. Open Browser
http://localhost:8000/blockchain-ui.html
# Login: admin / admin
```

**That's it! You're ready to go! 🎉**

