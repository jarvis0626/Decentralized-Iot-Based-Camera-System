# Start All Services Script
# This script starts the ML Engine, Java Backend, and Frontend in separate windows

# Check and fix execution policy if needed
$executionPolicy = Get-ExecutionPolicy -Scope CurrentUser
if ($executionPolicy -eq "Restricted" -or $executionPolicy -eq "AllSigned") {
    Write-Host "PowerShell execution policy is restrictive. Attempting to fix..." -ForegroundColor Yellow
    try {
        Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser -Force -ErrorAction Stop
        Write-Host "  ✓ Execution policy updated" -ForegroundColor Green
    } catch {
        Write-Host "  ✗ Could not update execution policy automatically" -ForegroundColor Red
        Write-Host "  Please run: Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser" -ForegroundColor Yellow
        Write-Host "  Or run: .\fix_powershell_policy.bat" -ForegroundColor Yellow
        exit 1
    }
}

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Starting All DICS Services" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

$scriptPath = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootPath = Split-Path -Parent $scriptPath
$backendPath = $scriptPath
$mlEnginePath = Join-Path $backendPath "ml-engine"
$frontendPath = Join-Path $rootPath "dics_frontend"
$aiAgentPath = Join-Path $rootPath "cctv-orchestrator"
$edgeAgentPath = Join-Path $backendPath "edge"

# Check if directories exist
if (-not (Test-Path $mlEnginePath)) {
    Write-Host "ERROR: ML Engine directory not found: $mlEnginePath" -ForegroundColor Red
    exit 1
}

if (-not (Test-Path $frontendPath)) {
    Write-Host "ERROR: Frontend directory not found: $frontendPath" -ForegroundColor Red
    exit 1
}

if (-not (Test-Path $aiAgentPath)) {
    Write-Host "WARNING: AI Agent directory not found: $aiAgentPath" -ForegroundColor Yellow
    Write-Host "  AI Agent will not be started." -ForegroundColor Yellow
}

# Function to start a service in a new window
function Start-ServiceWindow {
    param(
        [string]$Title,
        [string]$Path,
        [string]$Command,
        [string]$Color = "Green"
    )
    
    Write-Host "Starting $Title..." -ForegroundColor $Color
    
    # Build the PowerShell command
    # Use -File approach or properly escape the command
    $psCommand = "cd '$Path'; $Command; Write-Host ''; Write-Host 'Service window - Close this window to stop the service' -ForegroundColor Yellow"
    
    try {
        Write-Host "  Executing: cd '$Path' then running command..." -ForegroundColor Gray
        Start-Process powershell -ArgumentList "-NoExit", "-Command", $psCommand -ErrorAction Stop
        Start-Sleep -Seconds 2
        Write-Host "  ✓ $Title window opened" -ForegroundColor Green
    } catch {
        Write-Host "  ✗ Failed to start $Title window: $_" -ForegroundColor Red
        Write-Host "  Command was: $psCommand" -ForegroundColor Gray
        throw
    }
}

# Check Python
Write-Host "Checking Python..." -ForegroundColor Yellow
try {
    $pythonVersion = python --version 2>&1
    Write-Host "  ✓ Python found: $pythonVersion" -ForegroundColor Green
} catch {
    Write-Host "  ✗ Python not found! Please install Python 3.10+" -ForegroundColor Red
    exit 1
}

# Check if venv exists, create if not
$venvPath = Join-Path $mlEnginePath "venv"
$requirementsPath = Join-Path $mlEnginePath "requirements.txt"

if (-not (Test-Path $venvPath)) {
    Write-Host "`nCreating Python virtual environment..." -ForegroundColor Yellow
    Set-Location $mlEnginePath
    python -m venv venv
    Write-Host "  ✓ Virtual environment created" -ForegroundColor Green
}

# Always check and install/upgrade dependencies
if (Test-Path $requirementsPath) {
    Write-Host "`nInstalling/Updating Python dependencies..." -ForegroundColor Yellow
    Set-Location $mlEnginePath
    & "$venvPath\Scripts\python.exe" -m pip install --upgrade pip --quiet
    & "$venvPath\Scripts\pip.exe" install -r requirements.txt --quiet
    Write-Host "  ✓ Dependencies installed/updated" -ForegroundColor Green
} else {
    Write-Host "  ⚠ Warning: requirements.txt not found at $requirementsPath" -ForegroundColor Yellow
}

# Check Java
Write-Host "`nChecking Java..." -ForegroundColor Yellow
try {
    $javaVersion = java -version 2>&1 | Select-Object -First 1
    Write-Host "  ✓ Java found: $javaVersion" -ForegroundColor Green
    if ($javaVersion -match 'version "(\d+)') {
        $version = [int]$matches[1]
        if ($version -lt 17) {
            Write-Host "  ✗ Java version is too old. Need Java 17 or higher for Spring Boot 3.x." -ForegroundColor Red
            Write-Host "  Current version: $version" -ForegroundColor Yellow
            Write-Host "  Please upgrade Java 17 from: https://adoptium.net/" -ForegroundColor Yellow
            Write-Host "  Or run: choco install temurin17" -ForegroundColor Yellow
            Write-Host "  See UPGRADE_JAVA.md for detailed instructions." -ForegroundColor Yellow
            exit 1
        } elseif ($version -ge 17) {
            Write-Host "  ✓ Java version is compatible (17+)" -ForegroundColor Green
        }
    }
} catch {
    Write-Host "  ✗ Java not found! Please install Java 17+" -ForegroundColor Red
    Write-Host "  Download from: https://adoptium.net/" -ForegroundColor Yellow
    Write-Host "  Or run: choco install temurin17" -ForegroundColor Yellow
    exit 1
}

# Check Maven
Write-Host "`nChecking Maven..." -ForegroundColor Yellow
try {
    $mavenVersion = mvn --version 2>&1 | Select-Object -First 1
    Write-Host "  ✓ Maven found: $mavenVersion" -ForegroundColor Green
} catch {
    Write-Host "  ✗ Maven not found!" -ForegroundColor Red
    Write-Host "  Please install Maven from: https://maven.apache.org/download.cgi" -ForegroundColor Yellow
    Write-Host "  Or use: choco install maven (if you have Chocolatey)" -ForegroundColor Yellow
    exit 1
}

# Check Node.js
Write-Host "`nChecking Node.js..." -ForegroundColor Yellow
try {
    $nodeVersion = node --version 2>&1
    Write-Host "  ✓ Node.js found: $nodeVersion" -ForegroundColor Green
} catch {
    Write-Host "  ✗ Node.js not found! Please install Node.js 18+" -ForegroundColor Red
    Write-Host "  Download from: https://nodejs.org/" -ForegroundColor Yellow
    exit 1
}

# Check if frontend dependencies are installed
$nodeModulesPath = Join-Path $frontendPath "node_modules"
if (-not (Test-Path $nodeModulesPath)) {
    Write-Host "`nInstalling frontend dependencies..." -ForegroundColor Yellow
    Set-Location $frontendPath
    npm install
    Write-Host "  ✓ Frontend dependencies installed" -ForegroundColor Green
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Starting Services..." -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Start ML Engine (FastAPI)
Write-Host "1. Starting ML Engine (FastAPI) on port 8000..." -ForegroundColor Cyan
$pythonExe = Join-Path $venvPath "Scripts\python.exe"
if (-not (Test-Path $pythonExe)) {
    Write-Host "  ✗ Python virtual environment not found! Creating..." -ForegroundColor Red
    Set-Location $mlEnginePath
    python -m venv venv
    & "$venvPath\Scripts\python.exe" -m pip install --upgrade pip --quiet
    & "$venvPath\Scripts\pip.exe" install -r requirements.txt --quiet
}

$mlCommand = @"
& '$pythonExe' api.py
"@
Start-ServiceWindow -Title "ML Engine (FastAPI)" -Path $mlEnginePath -Command $mlCommand -Color "Green"

# Wait a bit for ML engine to start
Start-Sleep -Seconds 3

# Initialize service number
$serviceNumber = 2

# Start AI Agent (if available)
$aiAgentStarted = $false
if (Test-Path $aiAgentPath) {
    Write-Host "2. Starting AI Agent (FastAPI) on port 8002..." -ForegroundColor Cyan
    
    # Find Python executable (use same method as ML Engine)
    $pythonCmd = "python"
    try {
        $null = Get-Command python -ErrorAction Stop
    } catch {
        Write-Host "  ✗ Python not found in PATH! Trying 'py' command..." -ForegroundColor Yellow
        try {
            $null = Get-Command py -ErrorAction Stop
            $pythonCmd = "py"
        } catch {
            Write-Host "  ✗ Python not found! AI Agent will not start." -ForegroundColor Red
        }
    }
    
    if ($pythonCmd) {
        # Check if AI agent has venv
        $aiAgentVenvPath = Join-Path $aiAgentPath ".venv"
        $aiAgentRequirementsPath = Join-Path $aiAgentPath "requirements.txt"
        $aiAgentPythonExe = Join-Path $aiAgentVenvPath "Scripts\python.exe"
        $pythonWorks = $false  # Initialize flag
        
        $originalLocation = Get-Location
        if (-not (Test-Path $aiAgentVenvPath)) {
            Write-Host "  Creating AI Agent virtual environment..." -ForegroundColor Yellow
            try {
                Set-Location $aiAgentPath
                & $pythonCmd -m venv .venv
                if (-not (Test-Path $aiAgentPythonExe)) {
                    Write-Host "  ✗ Failed to create virtual environment" -ForegroundColor Red
                } else {
                    Write-Host "  ✓ Virtual environment created" -ForegroundColor Green
                }
            } catch {
                Write-Host "  ✗ Error creating virtual environment: $_" -ForegroundColor Red
            } finally {
                Set-Location $originalLocation
            }
        } elseif (-not (Test-Path $aiAgentPythonExe)) {
            # Venv exists but Python exe is missing - recreate it
            Write-Host "  Virtual environment exists but Python exe is missing. Recreating..." -ForegroundColor Yellow
            try {
                Set-Location $aiAgentPath
                Remove-Item $aiAgentVenvPath -Recurse -Force -ErrorAction SilentlyContinue
                & $pythonCmd -m venv .venv
                if (-not (Test-Path $aiAgentPythonExe)) {
                    Write-Host "  ✗ Failed to recreate virtual environment" -ForegroundColor Red
                } else {
                    Write-Host "  ✓ Virtual environment recreated" -ForegroundColor Green
                }
            } catch {
                Write-Host "  ✗ Error recreating virtual environment: $_" -ForegroundColor Red
            } finally {
                Set-Location $originalLocation
            }
        }
        
        # Verify Python executable works BEFORE installing dependencies
        if (Test-Path $aiAgentPythonExe) {
            Write-Host "  Verifying Python executable..." -ForegroundColor Gray
            $pythonWorks = $false
            try {
                $testResult = & $aiAgentPythonExe --version 2>&1
                if ($LASTEXITCODE -eq 0 -and $testResult -notmatch "error|cannot|not found|did not find executable") {
                    $pythonWorks = $true
                    Write-Host "  ✓ Python executable verified" -ForegroundColor Green
                } else {
                    Write-Host "  ✗ Python executable test failed: $testResult" -ForegroundColor Red
                }
            } catch {
                Write-Host "  ✗ Python executable error: $_" -ForegroundColor Red
            }
            
            # If Python doesn't work, recreate venv
            if (-not $pythonWorks) {
                Write-Host "  Python executable is broken (wrong path). Recreating venv..." -ForegroundColor Yellow
                $originalLocation = Get-Location
                try {
                    Set-Location $aiAgentPath
                    if (Test-Path $aiAgentVenvPath) {
                        Write-Host "  Removing broken virtual environment..." -ForegroundColor Gray
                        Remove-Item $aiAgentVenvPath -Recurse -Force -ErrorAction SilentlyContinue
                    }
                    Write-Host "  Creating new virtual environment..." -ForegroundColor Gray
                    & $pythonCmd -m venv .venv
                    if (Test-Path $aiAgentPythonExe) {
                        # Verify the new one works
                        $newTest = & $aiAgentPythonExe --version 2>&1
                        if ($LASTEXITCODE -eq 0) {
                            Write-Host "  ✓ Virtual environment recreated and verified" -ForegroundColor Green
                            $pythonWorks = $true
                        } else {
                            Write-Host "  ✗ Recreated venv still broken" -ForegroundColor Red
                        }
                    } else {
                        Write-Host "  ✗ Failed to recreate virtual environment" -ForegroundColor Red
                    }
                } catch {
                    Write-Host "  ✗ Error recreating virtual environment: $_" -ForegroundColor Red
                } finally {
                    Set-Location $originalLocation
                }
            }
        }
        
        # Install dependencies if venv exists and Python works
        if ($pythonWorks -and (Test-Path $aiAgentPythonExe) -and (Test-Path $aiAgentRequirementsPath)) {
            Write-Host "  Installing AI Agent dependencies..." -ForegroundColor Yellow
            $originalLocation = Get-Location
            try {
                Set-Location $aiAgentPath
                & $aiAgentPythonExe -m pip install --upgrade pip --quiet 2>&1 | Out-Null
                & "$aiAgentVenvPath\Scripts\pip.exe" install -r requirements.txt --quiet 2>&1 | Out-Null
                Write-Host "  ✓ Dependencies installed" -ForegroundColor Green
            } catch {
                Write-Host "  ⚠ Warning: Some dependencies may not have installed correctly" -ForegroundColor Yellow
            } finally {
                Set-Location $originalLocation
            }
        }
        
        # Now try to start if Python exe exists and works
        if ($pythonWorks -and (Test-Path $aiAgentPythonExe)) {
            Write-Host "  Starting AI Agent service..." -ForegroundColor Green
            # Run as module (like uvicorn does) since main.py uses relative imports
            $aiAgentCommand = @"
& '$aiAgentPythonExe' -m ai_agent.main
"@
            Start-ServiceWindow -Title "AI Agent (FastAPI)" -Path $aiAgentPath -Command $aiAgentCommand -Color "Cyan"
            $aiAgentStarted = $true
            $serviceNumber = 3
            Write-Host "  ✓ AI Agent started" -ForegroundColor Green
        } else {
            Write-Host "  ✗ Cannot start AI Agent - Python executable is not working." -ForegroundColor Red
            Write-Host "    Manual fix: Delete $aiAgentVenvPath and run this script again." -ForegroundColor Yellow
        }
    } else {
        Write-Host "  ✗ Python command not available. Skipping AI Agent startup." -ForegroundColor Red
    }
} else {
    Write-Host "2. AI Agent directory not found at: $aiAgentPath" -ForegroundColor Yellow
    Write-Host "   Skipping AI Agent startup." -ForegroundColor Yellow
}

# Start Java Backend
Write-Host "$serviceNumber. Starting Java Backend (Spring Boot) on port 9090..." -ForegroundColor Cyan
Write-Host "   Make sure PostgreSQL is running!" -ForegroundColor Yellow
Start-ServiceWindow -Title "Java Backend" -Path $backendPath -Command "mvn spring-boot:run" -Color "Blue"

# Wait a bit for backend to start
Start-Sleep -Seconds 3

# Start Frontend
$frontendNumber = $serviceNumber + 1
Write-Host "$frontendNumber. Starting Frontend (Vite) on port 3000..." -ForegroundColor Cyan
Start-ServiceWindow -Title "Frontend" -Path $frontendPath -Command "npm run dev" -Color "Magenta"

# Start Edge Agent (if available)
$edgeAgentNumber = $frontendNumber + 1
if (Test-Path $edgeAgentPath) {
    $edgeAgentFile = Join-Path $edgeAgentPath "edge_agent.py"
    if (Test-Path $edgeAgentFile) {
        Write-Host "$edgeAgentNumber. Starting Edge Agent..." -ForegroundColor Cyan
        Write-Host "   Watching for CCTV metadata files..." -ForegroundColor Yellow
        
        # Check if Python is available
        $pythonCmd = "python"
        try {
            $null = Get-Command python -ErrorAction Stop
        } catch {
            try {
                $null = Get-Command py -ErrorAction Stop
                $pythonCmd = "py"
            } catch {
                Write-Host "  ✗ Python not found! Edge Agent will not start." -ForegroundColor Red
                $pythonCmd = $null
            }
        }
        
        if ($pythonCmd) {
            # Check if required dependencies are installed
            Write-Host "  Checking Edge Agent dependencies..." -ForegroundColor Gray
            $depsCheck = & $pythonCmd -c "import cryptography; import requests; print('OK')" 2>&1
            if ($LASTEXITCODE -ne 0 -or $depsCheck -notmatch "OK") {
                Write-Host "  ⚠ Warning: Edge Agent dependencies may be missing" -ForegroundColor Yellow
                Write-Host "    Install with: pip install cryptography requests" -ForegroundColor Yellow
                Write-Host "    Or use ML Engine venv: $venvPath\Scripts\pip.exe install cryptography requests" -ForegroundColor Yellow
            } else {
                Write-Host "  ✓ Dependencies found" -ForegroundColor Green
            }
            
            # Create a default watch directory on Windows if it doesn't exist
            $watchDir = Join-Path $env:USERPROFILE "Documents\CCTV\recorded_videos"
            if (-not (Test-Path $watchDir)) {
                try {
                    New-Item -ItemType Directory -Path $watchDir -Force | Out-Null
                    Write-Host "  ✓ Created watch directory: $watchDir" -ForegroundColor Green
                } catch {
                    Write-Host "  ⚠ Warning: Could not create watch directory: $_" -ForegroundColor Yellow
                }
            }
            
            # RTSP URL for CCTV camera
            $rtspUrl = "rtsp://Garuda:12345678@10.92.247.53:554/stream1"
            $cameraId = "CAM-001"
            
            # Use RTSP recording mode - records from RTSP stream and processes segments
            $edgeAgentCommand = @"
& $pythonCmd '$edgeAgentFile' --rtsp-url '$rtspUrl' --camera-id '$cameraId' --watch-dir '$watchDir' --backend-url http://localhost:9090 --edge-id EDGE-001 --segment-duration 3600
"@
            Start-ServiceWindow -Title "Edge Agent" -Path $edgeAgentPath -Command $edgeAgentCommand -Color "Yellow"
            Write-Host "  ✓ Edge Agent started" -ForegroundColor Green
        } else {
            Write-Host "  ✗ Cannot start Edge Agent - Python not found." -ForegroundColor Red
        }
    } else {
        Write-Host "$edgeAgentNumber. Edge Agent file not found at: $edgeAgentFile" -ForegroundColor Yellow
    }
} else {
    Write-Host "$edgeAgentNumber. Edge Agent directory not found at: $edgeAgentPath" -ForegroundColor Yellow
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Green
Write-Host "  All Services Started!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
Write-Host ""
Write-Host "Services are running in separate windows:" -ForegroundColor Yellow
Write-Host "  • ML Engine:    http://localhost:8000" -ForegroundColor White
if (Test-Path $aiAgentPath) {
    Write-Host "  • AI Agent:     http://localhost:8002" -ForegroundColor White
}
Write-Host "  • Backend:      http://localhost:9090" -ForegroundColor White
Write-Host "  • Frontend:     http://localhost:3000" -ForegroundColor White
if (Test-Path $edgeAgentPath) {
    Write-Host "  • Edge Agent:   Running (watching for CCTV files)" -ForegroundColor White
}
Write-Host ""
Write-Host "Press Ctrl+C in any service window to stop that service." -ForegroundColor Yellow
Write-Host "Close all windows to stop all services." -ForegroundColor Yellow
Write-Host ""
Write-Host "Waiting for services to initialize..." -ForegroundColor Cyan
Start-Sleep -Seconds 5

# Open browser to dashboard
Write-Host "Opening browser to dashboard..." -ForegroundColor Cyan
Start-Process "http://localhost:3000/"

Write-Host ""
Write-Host "Done! Check the service windows for any errors." -ForegroundColor Green
Write-Host ""


