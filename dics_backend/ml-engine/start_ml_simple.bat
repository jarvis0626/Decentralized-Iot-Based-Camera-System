@echo off
REM Simple batch file to start ML service - runs Python directly
cd /d "%~dp0"
echo ==========================================
echo Starting ML TensorFlow Serving Wrapper
echo ==========================================
echo.
echo Starting Python service...
echo Press CTRL+C to stop the service
echo.
python tf_serving_wrapper.py
pause

