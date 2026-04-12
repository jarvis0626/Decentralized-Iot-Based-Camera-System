@echo off
REM Quick fix script for Maven dependency download issues
REM This script forces Maven to update dependencies and bypasses SSL issues temporarily

echo ========================================
echo Maven Dependency Fix Script
echo ========================================
echo.
echo This script will:
echo 1. Clean Maven cache for fabric-gateway-java
echo 2. Force update dependencies with SSL bypass
echo.
echo Press any key to continue or Ctrl+C to cancel...
pause >nul

echo.
echo [1/3] Cleaning Maven cache...
if exist "%USERPROFILE%\.m2\repository\org\hyperledger\fabric\fabric-gateway-java" (
    rmdir /s /q "%USERPROFILE%\.m2\repository\org\hyperledger\fabric\fabric-gateway-java"
    echo Fabric Gateway Java cache cleared.
)
if exist "%USERPROFILE%\.m2\repository\org\hyperledger\fabric\fabric-gateway" (
    rmdir /s /q "%USERPROFILE%\.m2\repository\org\hyperledger\fabric\fabric-gateway"
    echo Fabric Gateway cache cleared.
)
if exist "%USERPROFILE%\.m2\repository\io\grpc" (
    rmdir /s /q "%USERPROFILE%\.m2\repository\io\grpc"
    echo gRPC cache cleared.
)
echo Cache cleanup complete.

echo.
echo [2/3] Forcing Maven to update dependencies...
call mvn clean install -U -Dmaven.wagon.http.ssl.insecure=true -Dmaven.wagon.http.ssl.allowall=true

if %ERRORLEVEL% EQU 0 (
    echo.
    echo [3/3] SUCCESS! Dependencies downloaded.
    echo.
    echo Next steps:
    echo 1. Refresh your IDE (IntelliJ: Right-click pom.xml -^> Maven -^> Reload Project)
    echo 2. Rebuild the project
    echo.
) else (
    echo.
    echo [3/3] ERROR: Maven command failed.
    echo.
    echo Troubleshooting:
    echo 1. Make sure Maven is installed and in PATH
    echo 2. Check your internet connection
    echo 3. Try running: mvn --version
    echo.
)

pause

