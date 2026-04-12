@echo off
REM Set SHODAN_API_KEY for current session and future sessions
set SHODAN_API_KEY=432KxkoZqzR65notPU0s5mZe8dorJBPT
setx SHODAN_API_KEY "432KxkoZqzR65notPU0s5mZe8dorJBPT"
echo SHODAN_API_KEY has been set for this session and future sessions.
echo.
echo IMPORTANT: You need to restart your Spring Boot application for it to pick up the environment variable.
echo.
pause
