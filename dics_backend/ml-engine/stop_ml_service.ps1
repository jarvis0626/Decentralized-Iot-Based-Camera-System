# PowerShell script to stop TensorFlow Serving wrapper

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$PidFile = Join-Path $ScriptDir "ml_service.pid"

Write-Host "Stopping ML TensorFlow Serving Wrapper..." -ForegroundColor Yellow

if (-not (Test-Path $PidFile)) {
    Write-Host "No PID file found. Service may not be running." -ForegroundColor Yellow
    
    # Try to find Python process by checking command line via WMI
    $processes = Get-WmiObject Win32_Process -Filter "name='python.exe'" -ErrorAction SilentlyContinue | Where-Object {
        $_.CommandLine -like "*tf_serving_wrapper*"
    }
    
    if ($processes) {
        Write-Host "Found running Python process. Stopping..." -ForegroundColor Yellow
        foreach ($proc in $processes) {
            Stop-Process -Id $proc.ProcessId -Force -ErrorAction SilentlyContinue
        }
        Write-Host "✓ Service stopped" -ForegroundColor Green
    } else {
        Write-Host "No running ML service found." -ForegroundColor Gray
    }
    exit 0
}

$pid = Get-Content $PidFile
$process = Get-Process -Id $pid -ErrorAction SilentlyContinue

if ($process) {
    Write-Host "Stopping process (PID: $pid)..." -ForegroundColor Yellow
    Stop-Process -Id $pid -Force
    Write-Host "✓ Service stopped successfully" -ForegroundColor Green
} else {
    Write-Host "Process not found (may have already stopped)" -ForegroundColor Yellow
}

Remove-Item $PidFile -ErrorAction SilentlyContinue
Write-Host ""

