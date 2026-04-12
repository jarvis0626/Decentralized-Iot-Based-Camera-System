@echo off
REM Batch file to stop ML service (calls PowerShell script)
cd /d "%~dp0"
echo Stopping ML TensorFlow Serving Wrapper...
echo.
powershell -ExecutionPolicy Bypass -File "%~dp0stop_ml_service.ps1"
echo.
pause

