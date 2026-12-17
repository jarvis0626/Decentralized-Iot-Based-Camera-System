@echo off
REM Set the Shodan API key for the current session.
REM Usage: SET_SHODAN_API_KEY.bat <your-shodan-api-key>
if "%~1"=="" (
  echo Usage: SET_SHODAN_API_KEY.bat ^<your-shodan-api-key^>
  exit /b 1
)
set SHODAN_API_KEY=%~1
echo Shodan API key set for the current session.
echo To keep it for future sessions, run: set_shodan_key.bat ^<your-shodan-api-key^>
