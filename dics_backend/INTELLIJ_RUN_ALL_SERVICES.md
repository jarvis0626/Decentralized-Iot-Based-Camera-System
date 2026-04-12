# IntelliJ IDEA - Run All Services Configuration

This guide shows you how to set up IntelliJ IDEA to run all DICS services without opening multiple terminal tabs.

## Services to Run

1. **ML Engine (FastAPI)** - Port 8000
2. **AI Agent (FastAPI)** - Port 8002 (optional)
3. **Java Backend (Spring Boot)** - Port 9090
4. **Frontend (Vite)** - Port 3000
5. **Edge Agent (Python)** - Optional

## Setup Instructions

### Step 1: Create Run Configurations

#### 1.1 ML Engine (FastAPI)

1. Go to **Run** → **Edit Configurations...**
2. Click **+** → **Python**
3. Configure:
   - **Name**: `ML Engine (FastAPI)`
   - **Script path**: `D:\SIH_Hackathon_Model\CCTV\dics_backend\ml-engine\api.py`
   - **Python interpreter**: 
     - Click the dropdown → **Show All...**
     - Click **+** → **Add Local...**
     - Select: `D:\SIH_Hackathon_Model\CCTV\dics_backend\ml-engine\venv\Scripts\python.exe`
     - Click **OK**
   - **Working directory**: `D:\SIH_Hackathon_Model\CCTV\dics_backend\ml-engine`
   - **Environment variables**: (leave empty, or add if needed)
   - **Python options**: (leave empty)
   - **Add content roots to PYTHONPATH**: ✓ (checked)
   - **Add source roots to PYTHONPATH**: ✓ (checked)

#### 1.2 AI Agent (FastAPI) - Optional

1. Go to **Run** → **Edit Configurations...**
2. Click **+** → **Python**
3. Configure:
   - **Name**: `AI Agent (FastAPI)`
   - **Script path**: `D:\SIH_Hackathon_Model\CCTV\cctv-orchestrator\ai_agent\main.py`
   - **Python interpreter**: 
     - Select or add: `D:\SIH_Hackathon_Model\CCTV\cctv-orchestrator\.venv\Scripts\python.exe`
   - **Working directory**: `D:\SIH_Hackathon_Model\CCTV\cctv-orchestrator`
   - **Add content roots to PYTHONPATH**: ✓
   - **Add source roots to PYTHONPATH**: ✓

#### 1.3 Java Backend (Spring Boot)

1. Go to **Run** → **Edit Configurations...**
2. Click **+** → **Spring Boot**
3. Configure:
   - **Name**: `Java Backend (Spring Boot)`
   - **Main class**: `com.dics.dics_backend.DicsBackendApplication`
   - **Working directory**: `D:\SIH_Hackathon_Model\CCTV\dics_backend`
   - **Use classpath of module**: `dics_backend.main`
   - **JRE**: Java 17 or higher
   - **VM options**: (leave empty, or add if needed)
   - **Environment variables**: (leave empty, or add if needed)

**Alternative (Maven):**
1. Click **+** → **Maven**
2. Configure:
   - **Name**: `Java Backend (Maven)`
   - **Working directory**: `D:\SIH_Hackathon_Model\CCTV\dics_backend`
   - **Command line**: `spring-boot:run`
   - **JRE**: Java 17 or higher

#### 1.4 Frontend (Vite)

1. Go to **Run** → **Edit Configurations...**
2. Click **+** → **npm**
3. Configure:
   - **Name**: `Frontend (Vite)`
   - **Package.json**: `D:\SIH_Hackathon_Model\CCTV\dics_frontend\package.json`
   - **Command**: `run`
   - **Scripts**: `dev`
   - **Working directory**: `D:\SIH_Hackathon_Model\CCTV\dics_frontend`
   - **Node interpreter**: (auto-detected, or select Node.js installation)

#### 1.5 Edge Agent (Python) - Optional

1. Go to **Run** → **Edit Configurations...**
2. Click **+** → **Python**
3. Configure:
   - **Name**: `Edge Agent`
   - **Script path**: `D:\SIH_Hackathon_Model\CCTV\dics_backend\edge\edge_agent.py`
   - **Python interpreter**: 
     - Use ML Engine venv: `D:\SIH_Hackathon_Model\CCTV\dics_backend\ml-engine\venv\Scripts\python.exe`
   - **Working directory**: `D:\SIH_Hackathon_Model\CCTV\dics_backend\edge`
   - **Add content roots to PYTHONPATH**: ✓
   - **Add source roots to PYTHONPATH**: ✓

### Step 2: Create Compound Run Configuration

1. Go to **Run** → **Edit Configurations...**
2. Click **+** → **Compound**
3. Configure:
   - **Name**: `Run All Services`
   - **Add configurations**:
     - ✓ ML Engine (FastAPI)
     - ✓ Java Backend (Spring Boot)
     - ✓ Frontend (Vite)
     - ✓ AI Agent (FastAPI) - if you created it
     - ✓ Edge Agent - if you created it

### Step 3: Run All Services

1. Select **Run All Services** from the run configuration dropdown (top right)
2. Click the **Run** button (green play icon) or press `Shift+F10`
3. All services will start in IntelliJ's Run tool window

## Quick Setup Script

You can also use this PowerShell script to generate the run configurations automatically:

```powershell
# This script creates IntelliJ run configuration files
# Run this from the dics_backend directory

$ideaDir = ".idea"
$runConfigsDir = "$ideaDir\runConfigurations"

# Create directories
New-Item -ItemType Directory -Force -Path $runConfigsDir | Out-Null

# ML Engine Configuration
@"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="ML Engine (FastAPI)" type="PythonConfigurationType" factoryName="Python">
    <module name="dics_backend" />
    <option name="INTERPRETER_OPTIONS" value="" />
    <option name="PARENT_ENVS" value="true" />
    <envs>
      <env name="PYTHONUNBUFFERED" value="1" />
    </envs>
    <option name="SDK_HOME" value="\$PROJECT_DIR\$/ml-engine/venv/Scripts/python.exe" />
    <option name="WORKING_DIRECTORY" value="\$PROJECT_DIR\$/ml-engine" />
    <option name="IS_MODULE_SDK" value="false" />
    <option name="ADD_CONTENT_ROOTS" value="true" />
    <option name="ADD_SOURCE_ROOTS" value="true" />
    <EXTENSION ID="PythonCoverageRunConfigurationExtension" runner="coverage.py" />
    <option name="SCRIPT_NAME" value="\$PROJECT_DIR\$/ml-engine/api.py" />
    <option name="PARAMETERS" value="" />
    <option name="SHOW_COMMAND_LINE" value="false" />
    <option name="EMULATE_TERMINAL" value="false" />
    <option name="MODULE_MODE" value="false" />
    <option name="REDIRECT_INPUT" value="false" />
    <option name="INPUT_FILE" value="" />
    <method v="2" />
  </configuration>
</component>
"@ | Out-File -FilePath "$runConfigsDir\ML_Engine__FastAPI_.xml" -Encoding UTF8

# Java Backend Configuration (Spring Boot)
@"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Java Backend (Spring Boot)" type="SpringBootApplicationConfigurationType" factoryName="Spring Boot">
    <module name="dics_backend" />
    <option name="SPRING_BOOT_MAIN_CLASS" value="com.dics.dics_backend.DicsBackendApplication" />
    <option name="ALTERNATIVE_JRE_PATH" />
    <method v="2">
      <option name="Make" enabled="true" />
    </method>
  </configuration>
</component>
"@ | Out-File -FilePath "$runConfigsDir\Java_Backend__Spring_Boot_.xml" -Encoding UTF8

# Frontend Configuration
@"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Frontend (Vite)" type="js.build_tools.npm">
    <package-json value="\$PROJECT_DIR\$/../dics_frontend/package.json" />
    <command value="run" />
    <scripts>
      <script value="dev" />
    </scripts>
    <node-interpreter value="project" />
    <envs />
    <method v="2" />
  </configuration>
</component>
"@ | Out-File -FilePath "$runConfigsDir\Frontend__Vite_.xml" -Encoding UTF8

Write-Host "Run configurations created in $runConfigsDir" -ForegroundColor Green
Write-Host "Restart IntelliJ IDEA to see the new configurations" -ForegroundColor Yellow
"@
```

## Troubleshooting

### Python Interpreter Not Found

1. Go to **File** → **Settings** → **Project** → **Python Interpreter**
2. Click **+** → **Add...**
3. Select **Existing environment**
4. Browse to: `D:\SIH_Hackathon_Model\CCTV\dics_backend\ml-engine\venv\Scripts\python.exe`
5. Click **OK**

### Maven Not Found

1. Go to **File** → **Settings** → **Build, Execution, Deployment** → **Build Tools** → **Maven**
2. Set **Maven home path** to your Maven installation
3. Or use the bundled Maven: `Use plugin registry`

### Node.js Not Found

1. Go to **File** → **Settings** → **Languages & Frameworks** → **Node.js**
2. Set **Node interpreter** to your Node.js installation
3. Or let IntelliJ auto-detect it

### Port Already in Use

If a port is already in use:
1. Stop the service using that port
2. Or change the port in the service's configuration file
3. Or kill the process: `netstat -ano | findstr :8000` then `taskkill /PID <pid> /F`

### Services Not Starting in Order

IntelliJ will start all services simultaneously. If you need them to start in order:
1. Create separate compound configurations
2. Or use **Before launch** → **Run another configuration** in each service

## Recommended Setup

1. **First Time**: Set up all individual run configurations
2. **Daily Use**: Use the **Run All Services** compound configuration
3. **Debugging**: Use individual configurations to debug specific services

## Service URLs

Once all services are running:
- **ML Engine**: http://localhost:8000
- **AI Agent**: http://localhost:8002
- **Backend**: http://localhost:9090
- **Frontend**: http://localhost:3000

## Tips

- Use **Run** → **Stop** (red square) to stop all services at once
- Use **Run** → **Rerun** (circular arrow) to restart a service
- Check the **Run** tool window for logs from all services
- Use **Alt+4** to open the Run tool window
- Use **Alt+5** to open the Debug tool window

