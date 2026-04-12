@echo off
REM Batch file to start ML service - bypasses PowerShell execution policy
cd /d "%~dp0"
echo Starting ML TensorFlow Serving Wrapper...
echo.
powershell -ExecutionPolicy Bypass -NoExit -File "%~dp0start_ml_service.ps1"
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Error occurred. If you still get errors, try running this command directly:
    echo python tf_serving_wrapper.py
    echo.
    pause
)
