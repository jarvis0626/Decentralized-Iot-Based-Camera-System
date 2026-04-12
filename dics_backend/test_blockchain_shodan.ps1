# Test script for Blockchain and Shodan integration
# This script tests the endpoints to verify everything is working

$baseUrl = "http://localhost:9090"
Write-Host "Testing Blockchain and Shodan Integration" -ForegroundColor Cyan
Write-Host "==========================================`n" -ForegroundColor Cyan

# Test 1: Blockchain Test Endpoint
Write-Host "1. Testing Blockchain Test Endpoint..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$baseUrl/api/blockchain/test" -Method GET
    Write-Host "   ✓ Success: $response" -ForegroundColor Green
} catch {
    Write-Host "   ✗ Failed: $_" -ForegroundColor Red
}

# Test 2: Blockchain Network Status
Write-Host "`n2. Testing Blockchain Network Status..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$baseUrl/api/blockchain/network" -Method GET
    Write-Host "   ✓ Success: Found $($response.peers.Count) peer(s)" -ForegroundColor Green
    foreach ($peer in $response.peers) {
        Write-Host "      - Peer $($peer.peer): $($peer.blockCount) blocks" -ForegroundColor Gray
    }
} catch {
    Write-Host "   ✗ Failed: $_" -ForegroundColor Red
}

# Test 3: Blockchain Chain
Write-Host "`n3. Testing Blockchain Chain..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$baseUrl/api/blockchain/chain?peer=A" -Method GET
    Write-Host "   ✓ Success: Found $($response.blocks.Count) block(s) for peer A" -ForegroundColor Green
} catch {
    Write-Host "   ✗ Failed: $_" -ForegroundColor Red
}

# Test 4: Shodan API Key Check
Write-Host "`n4. Checking Shodan API Key..." -ForegroundColor Yellow
if ($env:SHODAN_API_KEY) {
    Write-Host "   ✓ SHODAN_API_KEY is set (length: $($env:SHODAN_API_KEY.Length))" -ForegroundColor Green
} else {
    Write-Host "   ✗ SHODAN_API_KEY is NOT set" -ForegroundColor Red
    Write-Host "   Run: .\SET_SHODAN_API_KEY.ps1" -ForegroundColor Yellow
}

# Test 5: Shodan Scan Endpoint (will fail if API key not set, but tests endpoint exists)
Write-Host "`n5. Testing Shodan Scan Endpoint..." -ForegroundColor Yellow
try {
    $body = @{
        query = "port:554 product:camera"
        max_results = 5
    } | ConvertTo-Json
    
    $response = Invoke-RestMethod -Uri "$baseUrl/api/scan/shodan" -Method POST -Body $body -ContentType "application/json"
    Write-Host "   ✓ Success: Found $($response.Count) device(s)" -ForegroundColor Green
} catch {
    if ($_.Exception.Response.StatusCode -eq 503) {
        Write-Host "   ⚠ API Key not configured (expected if not set)" -ForegroundColor Yellow
    } else {
        Write-Host "   ✗ Failed: $_" -ForegroundColor Red
    }
}

Write-Host "`n==========================================" -ForegroundColor Cyan
Write-Host "Testing Complete!" -ForegroundColor Cyan


