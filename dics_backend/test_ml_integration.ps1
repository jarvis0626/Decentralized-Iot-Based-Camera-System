# PowerShell script to test ML integration endpoints

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Testing ML Integration Endpoints" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

$baseUrl = "http://localhost:8080/api/ml"

# Test 1: Health Check
Write-Host "1. Testing /api/ml/health..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "$baseUrl/health" -UseBasicParsing
    $data = $response.Content | ConvertFrom-Json
    Write-Host "   Status: $($data.status)" -ForegroundColor $(if ($data.model_available) { "Green" } else { "Red" })
    Write-Host "   Model Available: $($data.model_available)" -ForegroundColor $(if ($data.model_available) { "Green" } else { "Red" })
    Write-Host "   Model Name: $($data.model_name)" -ForegroundColor Gray
    Write-Host "   ✓ Health check passed" -ForegroundColor Green
} catch {
    Write-Host "   ✗ Health check failed: $_" -ForegroundColor Red
}
Write-Host ""

# Test 2: Quick Status
Write-Host "2. Testing /api/ml/status..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "$baseUrl/status" -UseBasicParsing
    $data = $response.Content | ConvertFrom-Json
    Write-Host "   Model Available: $($data.model_available)" -ForegroundColor $(if ($data.model_available) { "Green" } else { "Red" })
    Write-Host "   ✓ Status check passed" -ForegroundColor Green
} catch {
    Write-Host "   ✗ Status check failed: $_" -ForegroundColor Red
}
Write-Host ""

# Test 3: Refresh Status
Write-Host "3. Testing /api/ml/refresh..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "$baseUrl/refresh" -Method POST -UseBasicParsing
    $data = $response.Content | ConvertFrom-Json
    Write-Host "   Success: $($data.success)" -ForegroundColor $(if ($data.success) { "Green" } else { "Red" })
    Write-Host "   Model Available: $($data.model_available)" -ForegroundColor $(if ($data.model_available) { "Green" } else { "Red" })
    Write-Host "   ✓ Refresh check passed" -ForegroundColor Green
} catch {
    Write-Host "   ✗ Refresh check failed: $_" -ForegroundColor Red
}
Write-Host ""

# Test 4: Metadata
Write-Host "4. Testing /api/ml/metadata..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "$baseUrl/metadata" -UseBasicParsing
    $data = $response.Content | ConvertFrom-Json
    Write-Host "   Model Name: $($data.model_name)" -ForegroundColor Gray
    Write-Host "   Service URL: $($data.service_url)" -ForegroundColor Gray
    Write-Host "   Available: $($data.available)" -ForegroundColor $(if ($data.available) { "Green" } else { "Red" })
    if ($data.model_metadata) {
        Write-Host "   Version: $($data.model_metadata.version)" -ForegroundColor Gray
        Write-Host "   State: $($data.model_metadata.state)" -ForegroundColor Gray
    }
    Write-Host "   ✓ Metadata check passed" -ForegroundColor Green
} catch {
    Write-Host "   ✗ Metadata check failed: $_" -ForegroundColor Red
}
Write-Host ""

# Test 5: Prediction (if model is available)
Write-Host "5. Testing /api/ml/predict..." -ForegroundColor Yellow
try {
    $testRequest = @{
        device_id = "test-device-001"
        open_ports = 5
        cve_count = 3
        max_cvss_score = 7.5
        firmware_age_days = 120
        vendor = "Cisco"
        model = "RV320"
    } | ConvertTo-Json

    $response = Invoke-WebRequest -Uri "$baseUrl/predict" -Method POST -Body $testRequest -ContentType "application/json" -UseBasicParsing
    $data = $response.Content | ConvertFrom-Json
    
    if ($data.success) {
        Write-Host "   ✓ Prediction successful" -ForegroundColor Green
        if ($data.predictions -and $data.predictions.Count -gt 0) {
            $pred = $data.predictions[0]
            Write-Host "   Predicted Label: $($pred.predictedLabel)" -ForegroundColor Cyan
            Write-Host "   Confidence: $([math]::Round($pred.confidence * 100, 2))%" -ForegroundColor Cyan
        }
    } else {
        Write-Host "   ✗ Prediction failed: $($data.message)" -ForegroundColor Red
    }
} catch {
    Write-Host "   ✗ Prediction test failed: $_" -ForegroundColor Red
    if ($_.Exception.Response) {
        $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
        $responseBody = $reader.ReadToEnd()
        Write-Host "   Response: $responseBody" -ForegroundColor Yellow
    }
}
Write-Host ""

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Testing Complete!" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "If all tests passed, your ML integration is working correctly!" -ForegroundColor Green
Write-Host "Frontend should now show 'ML Model Available' ✅" -ForegroundColor Green

