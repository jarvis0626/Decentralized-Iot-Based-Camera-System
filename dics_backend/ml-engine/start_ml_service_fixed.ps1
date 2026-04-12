# PowerShell script to start TensorFlow Serving wrapper as a background service
# This version bypasses execution policy issues

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$PidFile = Join-Path $ScriptDir "ml_service.pid"
$PythonScript = Join-Path $ScriptDir "tf_serving_wrapper.py"

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Starting ML TensorFlow Serving Wrapper" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

# Check if already running
if (Test-Path $PidFile) {
    $oldPid = Get-Content $PidFile
    $process = Get-Process -Id $oldPid -ErrorAction SilentlyContinue
    if ($process -and $process.ProcessName -eq "python") {
        Write-Host "ML Service is already running (PID: $oldPid)" -ForegroundColor Yellow
        Write-Host "To stop it, run: .\stop_ml_service.ps1" -ForegroundColor Yellow
        exit 0
    } else {
        Remove-Item $PidFile -Force
    }
}

# Change to script directory
Set-Location $ScriptDir

# Start the Python script as a background process
Write-Host "Starting TensorFlow Serving wrapper..." -ForegroundColor Yellow
Write-Host ""

$process = Start-Process -FilePath "python" -ArgumentList "`"$PythonScript`"" -WorkingDirectory $ScriptDir -WindowStyle Hidden -PassThru

# Save PID
$process.Id | Out-File $PidFile

Write-Host "ML Service started successfully!" -ForegroundColor Green
Write-Host "  PID: $($process.Id)" -ForegroundColor Gray
Write-Host "  Port: 8501" -ForegroundColor Gray
Write-Host ""
Write-Host "Waiting for service to initialize..." -ForegroundColor Yellow

# Wait a bit and check if it's running
Start-Sleep -Seconds 3

# Check if process is still running
$runningProcess = Get-Process -Id $process.Id -ErrorAction SilentlyContinue
if (-not $runningProcess) {
    Write-Host "Service failed to start. Process exited." -ForegroundColor Red
    Remove-Item $PidFile -ErrorAction SilentlyContinue
    exit 1
}

# Test health endpoint
Start-Sleep -Seconds 2
try {
    $response = Invoke-WebRequest -Uri "http://localhost:8501/health" -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop
    $health = $response.Content | ConvertFrom-Json
    if ($health.status -eq "healthy") {
        Write-Host "Service is healthy and ready!" -ForegroundColor Green
        Write-Host "  Model loaded: $($health.model_loaded)" -ForegroundColor Gray
        Write-Host "  Features: $($health.features_count)" -ForegroundColor Gray
    }
}
catch {
    Write-Host "Service started but health check failed. It may still be initializing..." -ForegroundColor Yellow
}

Write-Host ""
Write-Host "To stop the service, run: .\stop_ml_service.ps1" -ForegroundColor Cyan
Write-Host ""

