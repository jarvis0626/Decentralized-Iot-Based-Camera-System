@echo off
REM Simple batch file to stop ML service by killing process on port 8501
cd /d "%~dp0"

echo Stopping ML TensorFlow Serving Wrapper...

REM Find process using port 8501
for /f "tokens=5" %%a in ('netstat -ano ^| findstr :8501 ^| findstr LISTENING') do (
    set PID=%%a
    goto :kill
)

:kill
if defined PID (
    echo Found process on port 8501 (PID: %PID%)
    echo Killing process...
    taskkill /F /PID %PID% >nul 2>&1
    if %errorlevel% == 0 (
        echo ✓ Service stopped successfully
    ) else (
        echo Process may have already stopped
    )
) else (
    echo No process found on port 8501
)

REM Also try to stop by PID file
if exist ml_service.pid (
    for /f %%a in (ml_service.pid) do (
        taskkill /F /PID %%a >nul 2>&1
    )
    del ml_service.pid >nul 2>&1
)

REM Also try to find Python processes with tf_serving_wrapper
for /f "tokens=2" %%a in ('tasklist /FI "IMAGENAME eq python.exe" /FO CSV ^| findstr /V "INFO:"') do (
    wmic process where "ProcessId=%%a" get CommandLine 2>nul | findstr tf_serving_wrapper >nul
    if !errorlevel! == 0 (
        taskkill /F /PID %%a >nul 2>&1
    )
)

echo.
pause

