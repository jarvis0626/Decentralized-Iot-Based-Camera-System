@echo off
REM Set SHODAN_API_KEY for the current session and future sessions.
REM Usage: set_shodan_key.bat <your-shodan-api-key>
if "%~1"=="" (
  echo Usage: set_shodan_key.bat ^<your-shodan-api-key^>
  exit /b 1
)
set SHODAN_API_KEY=%~1
setx SHODAN_API_KEY "%~1"
echo SHODAN_API_KEY has been set for this session and future sessions.
