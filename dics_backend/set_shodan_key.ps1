# Set SHODAN_API_KEY for the current session and future sessions.
# Usage: .\set_shodan_key.ps1 -Key <your-shodan-api-key>
param([Parameter(Mandatory = $true)][string]$Key)
$env:SHODAN_API_KEY = $Key
[System.Environment]::SetEnvironmentVariable("SHODAN_API_KEY", $Key, "User")
Write-Host "SHODAN_API_KEY has been set for this session and future sessions." -ForegroundColor Green
