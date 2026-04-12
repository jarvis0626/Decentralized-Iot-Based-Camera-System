@echo off
REM Fix PowerShell execution policy to allow running scripts
echo Fixing PowerShell execution policy...
echo.
powershell -Command "Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser -Force"
echo.
if %ERRORLEVEL% EQU 0 (
    echo SUCCESS: PowerShell execution policy updated!
    echo You can now run start_all_services.ps1
) else (
    echo ERROR: Could not update execution policy.
    echo Try running this as Administrator.
)
echo.
pause

