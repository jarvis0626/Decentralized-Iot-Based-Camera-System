@echo off
setlocal enabledelayedexpansion
echo ========================================
echo FORCE RESTART ML SERVICE
echo ========================================
echo.

echo Step 1: Stopping ML service...
cd /d "%~dp0"

REM Try simple stop method first
call stop_ml_service_simple.bat

echo.
echo Waiting 5 seconds for process to terminate...
timeout /t 5 /nobreak >nul

echo.
echo Step 2: Checking if port 8501 is free...
netstat -ano | findstr :8501 | findstr LISTENING >nul
if %errorlevel% == 0 (
    echo WARNING: Port 8501 is still in use!
    echo Attempting to kill the process...
    
    REM Extract PID from netstat output
    for /f "tokens=5" %%a in ('netstat -ano ^| findstr :8501 ^| findstr LISTENING') do (
        set PID=%%a
        echo Killing process PID: !PID!
        taskkill /F /PID !PID! >nul 2>&1
        if !errorlevel! == 0 (
            echo ✓ Process killed successfully
        ) else (
            echo ✗ Failed to kill process. You may need to kill it manually.
            echo   Run: taskkill /F /PID !PID!
        )
    )
    
    echo.
    echo Waiting 3 more seconds...
    timeout /t 3 /nobreak >nul
    
    REM Check again
    netstat -ano | findstr :8501 | findstr LISTENING >nul
    if %errorlevel% == 0 (
        echo ERROR: Port 8501 is still in use after kill attempt!
        echo Please manually kill the process and try again.
        pause
        exit /b 1
    ) else (
        echo ✓ Port 8501 is now free
    )
) else (
    echo ✓ Port 8501 is free
)

echo.
echo Step 3: Starting ML service...
start "" "%~dp0start_ml_service.bat"

echo.
echo Step 4: Waiting 8 seconds for service to start...
timeout /t 8 /nobreak >nul

echo.
echo Step 5: Verifying service is running...
python -c "import requests; import sys; r = requests.get('http://localhost:8501/health', timeout=3); data = r.json(); print('Status:', data.get('status')); print('Code Version:', data.get('code_version', 'OLD CODE - NOT RESTARTED!')); sys.exit(0 if data.get('code_version') == '2.0' else 1)" 2>nul
if %errorlevel% == 0 (
    echo.
    echo ========================================
    echo SUCCESS! ML Service is running NEW code (v2.0)
    echo ========================================
    echo.
    echo You can now test predictions - they should work!
) else (
    echo.
    echo ========================================
    echo WARNING: Service may still be running OLD code!
    echo.
    echo Check the service console window for errors.
    echo The health endpoint should show: "code_version": "2.0"
    echo ========================================
)

echo.
pause
