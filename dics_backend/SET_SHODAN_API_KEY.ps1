# Set Shodan API Key for current PowerShell session
$env:SHODAN_API_KEY = "432KxkoZqzR65notPU0s5mZe8dorJBPT"
Write-Host "✅ Shodan API Key set for current PowerShell session" -ForegroundColor Green
Write-Host ""
Write-Host "To make it permanent, run this command in PowerShell as Administrator:" -ForegroundColor Yellow
Write-Host '[System.Environment]::SetEnvironmentVariable("SHODAN_API_KEY", "432KxkoZqzR65notPU0s5mZe8dorJBPT", "User")' -ForegroundColor Cyan
Write-Host ""
Write-Host "Or set it manually:" -ForegroundColor Yellow
Write-Host "1. Right-click 'This PC' -> Properties" -ForegroundColor White
Write-Host "2. Click 'Advanced system settings'" -ForegroundColor White
Write-Host "3. Click 'Environment Variables'" -ForegroundColor White
Write-Host "4. Under 'User variables', click 'New'" -ForegroundColor White
Write-Host "5. Variable name: SHODAN_API_KEY" -ForegroundColor White
Write-Host "6. Variable value: 432KxkoZqzR65notPU0s5mZe8dorJBPT" -ForegroundColor White
Write-Host "7. Click OK" -ForegroundColor White
