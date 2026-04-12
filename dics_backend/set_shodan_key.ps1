# Set SHODAN_API_KEY for current session and future sessions
$env:SHODAN_API_KEY = "432KxkoZqzR65notPU0s5mZe8dorJBPT"
[System.Environment]::SetEnvironmentVariable("SHODAN_API_KEY", "432KxkoZqzR65notPU0s5mZe8dorJBPT", "User")

Write-Host "SHODAN_API_KEY has been set for this session and future sessions." -ForegroundColor Green
Write-Host ""
Write-Host "IMPORTANT: You need to restart your Spring Boot application for it to pick up the environment variable." -ForegroundColor Yellow
Write-Host ""
