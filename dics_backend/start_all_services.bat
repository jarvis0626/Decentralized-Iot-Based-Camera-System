@echo off
REM Batch wrapper to start all services
REM This bypasses PowerShell execution policy restrictions
cd /d "%~dp0"
echo Starting all services...
echo.
powershell -ExecutionPolicy Bypass -NoProfile -File "%~dp0start_all_services.ps1"
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Error occurred. Trying alternative method...
    powershell -Command "Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser -Force; & '%~dp0start_all_services.ps1'"
)
pause


