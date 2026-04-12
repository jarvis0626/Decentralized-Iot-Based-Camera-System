# PowerShell test script for ML integration

param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$TfServingUrl = "http://localhost:8501"
)

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "DICS ML Integration Test Script" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "1. Testing TensorFlow Serving Health..." -ForegroundColor Yellow
Write-Host "----------------------------------------" -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$TfServingUrl/v1/models/vuln_predictor" -Method Get
    $response | ConvertTo-Json -Depth 10
} catch {
    Write-Host "ERROR: TF Serving not available - $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host ""
Write-Host "2. Testing Backend ML Health..." -ForegroundColor Yellow
Write-Host "----------------------------------------" -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$BaseUrl/api/ml/health" -Method Get
    $response | ConvertTo-Json -Depth 10
} catch {
    Write-Host "ERROR: Backend not available - $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host ""
Write-Host "3. Testing ML Prediction Endpoint..." -ForegroundColor Yellow
Write-Host "----------------------------------------" -ForegroundColor Yellow
$body = @{
    device_id = "test-device-001"
    ip_address = "192.168.1.100"
    vendor = "Hikvision"
    model = "DS-2CD2T47G1-L"
    firmware_version = "v5.6.0"
    firmware_age_days = 180
    open_ports = 5
    cve_count = 3
    max_cvss_score = 7.5
    port_list = @(80, 443, 554, 8000, 8080)
    network_flows = 1000
    bytes_sent = 1048576
    bytes_received = 2097152
    packets_sent = 5000
    packets_received = 10000
    duration_seconds = 3600.0
    protocol = "TCP"
    service = "HTTP"
} | ConvertTo-Json

try {
    $response = Invoke-RestMethod -Uri "$BaseUrl/api/ml/predict" -Method Post -Body $body -ContentType "application/json"
    $response | ConvertTo-Json -Depth 10
} catch {
    Write-Host "ERROR: Prediction failed - $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
        $responseBody = $reader.ReadToEnd()
        Write-Host "Response: $responseBody" -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "4. Testing Model Status..." -ForegroundColor Yellow
Write-Host "----------------------------------------" -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$BaseUrl/api/ml/status" -Method Get
    $response | ConvertTo-Json -Depth 10
} catch {
    Write-Host "ERROR: Status check failed - $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host ""
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Test completed!" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

