# Set the Shodan API key for the current PowerShell session.
# Usage: .\SET_SHODAN_API_KEY.ps1 -Key <your-shodan-api-key>
param([Parameter(Mandatory = $true)][string]$Key)
$env:SHODAN_API_KEY = $Key
Write-Host "Shodan API key set for the current PowerShell session" -ForegroundColor Green
Write-Host "To keep it for future sessions, run: .\set_shodan_key.ps1 -Key <your-shodan-api-key>" -ForegroundColor Yellow
