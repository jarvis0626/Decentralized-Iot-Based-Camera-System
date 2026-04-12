# Check Java version and provide installation instructions
Write-Host "Checking Java installation..." -ForegroundColor Cyan
Write-Host ""

try {
    $javaVersion = java -version 2>&1 | Select-Object -First 1
    Write-Host "Java found: $javaVersion" -ForegroundColor Green
    
    # Extract version number
    if ($javaVersion -match 'version "(\d+)') {
        $version = [int]$matches[1]
        Write-Host "Java version: $version" -ForegroundColor Green
        
        if ($version -ge 17) {
            Write-Host "✓ Java version is compatible (17+)" -ForegroundColor Green
        } else {
            Write-Host "✗ Java version is too old. Need Java 17 or higher." -ForegroundColor Red
            Write-Host "  Current version: $version" -ForegroundColor Yellow
            Write-Host ""
            Write-Host "Please install Java 17 or higher:" -ForegroundColor Yellow
            Write-Host "  Download: https://adoptium.net/" -ForegroundColor Cyan
            Write-Host "  Or: choco install temurin17" -ForegroundColor Cyan
        }
    }
} catch {
    Write-Host "✗ Java not found!" -ForegroundColor Red
    Write-Host ""
    Write-Host "Please install Java 17 or higher:" -ForegroundColor Yellow
    Write-Host "  Download: https://adoptium.net/" -ForegroundColor Cyan
    Write-Host "  Or: choco install temurin17" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "After installation, restart your terminal and try again." -ForegroundColor Yellow
}

Write-Host ""

