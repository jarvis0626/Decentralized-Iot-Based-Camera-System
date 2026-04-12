# test_agent.ps1
# PowerShell Test Script for DICS AI Agent
#
# =============================================================================
# HOW TO RUN
# =============================================================================
# Terminal 1: uvicorn app.main:app --port 8001
# Terminal 2: uvicorn ai_agent.main:app --port 8002
# Terminal 3: .\test_agent.ps1
# =============================================================================

$ErrorActionPreference = "Continue"

$AI_AGENT = "http://localhost:8002"
$ORCHESTRATOR = "http://localhost:8001"

function Write-Header($text) {
    Write-Host "`n$('='*60)" -ForegroundColor Cyan
    Write-Host " $text" -ForegroundColor Cyan
    Write-Host "$('='*60)" -ForegroundColor Cyan
}

function Write-OK($text) {
    Write-Host "[OK] $text" -ForegroundColor Green
}

function Write-Fail($text) {
    Write-Host "[FAIL] $text" -ForegroundColor Red
}

function Write-Info($text) {
    Write-Host "[INFO] $text" -ForegroundColor Yellow
}

# =============================================================================
Write-Header "DICS AI Agent - PowerShell Tests"

Write-Host "`nDecision Thresholds:" -ForegroundColor White
Write-Host "  ESCALATE:      risk >= 0.92" -ForegroundColor Gray
Write-Host "  AUTO_MITIGATE: risk >= 0.75 AND confidence >= 0.80" -ForegroundColor Gray
Write-Host "  MONITOR:       risk >= 0.35" -ForegroundColor Gray
Write-Host "  IGNORE:        risk < 0.35 OR whitelisted" -ForegroundColor Gray

# Check services
Write-Host "`nChecking services..."
try {
    $null = Invoke-RestMethod -Uri "$AI_AGENT/health" -Method Get -TimeoutSec 5
    Write-OK "AI Agent is running"
} catch {
    Write-Fail "AI Agent not running - start with: uvicorn ai_agent.main:app --port 8002"
    exit 1
}

try {
    $null = Invoke-RestMethod -Uri "$ORCHESTRATOR/health" -Method Get -TimeoutSec 5
    Write-OK "Orchestrator is running"
} catch {
    Write-Fail "Orchestrator not running - start with: uvicorn app.main:app --port 8001"
    exit 1
}

$testResults = @()

# =============================================================================
# Test 1: HIGH Risk -> AUTO_MITIGATE
# =============================================================================
Write-Header "Test 1: HIGH Risk Alert (AUTO_MITIGATE)"

$alert = @{
    event_id = "ps-high-$(Get-Random)"
    timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    attack_type = "brute_force"
    risk_score = 0.85    # Above 0.75
    confidence = 0.90    # Above 0.80
    src_ips = @("198.51.100.55")
    device = @{ id = 10001; ip = "10.0.0.1"; vendor = "Hikvision" }
} | ConvertTo-Json -Depth 5

Write-Info "Sending: risk=0.85 confidence=0.90"

try {
    $response = Invoke-RestMethod -Uri "$AI_AGENT/ml/alert" -Method Post -Body $alert -ContentType "application/json"
    Write-Info "  Result: triage_action=$($response.triage_action) severity=$($response.severity)"
    
    if ($response.triage_action -eq "auto_mitigate") {
        Write-OK "Test PASSED: HIGH risk triggered AUTO_MITIGATE"
        $testResults += @{Name="HIGH Risk"; Passed=$true}
        $reportId = $response.report_id
    } else {
        Write-Fail "Expected auto_mitigate, got $($response.triage_action)"
        $testResults += @{Name="HIGH Risk"; Passed=$false}
    }
} catch {
    Write-Fail "Error: $_"
    $testResults += @{Name="HIGH Risk"; Passed=$false}
}

# =============================================================================
# Test 2: MEDIUM Risk -> MONITOR
# =============================================================================
Write-Header "Test 2: MEDIUM Risk Alert (MONITOR)"

$alert = @{
    event_id = "ps-med-$(Get-Random)"
    timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    attack_type = "port_scan"
    risk_score = 0.50    # Above 0.35 (monitor threshold)
    confidence = 0.75
    src_ips = @("192.168.1.200")
    device = @{ id = 10002 }
} | ConvertTo-Json -Depth 5

Write-Info "Sending: risk=0.50"

try {
    $response = Invoke-RestMethod -Uri "$AI_AGENT/ml/alert" -Method Post -Body $alert -ContentType "application/json"
    Write-Info "  Result: triage_action=$($response.triage_action)"
    
    if ($response.triage_action -eq "monitor") {
        Write-OK "Test PASSED: MEDIUM risk triggered MONITOR"
        $testResults += @{Name="MEDIUM Risk"; Passed=$true}
    } else {
        Write-Fail "Expected monitor, got $($response.triage_action)"
        $testResults += @{Name="MEDIUM Risk"; Passed=$false}
    }
} catch {
    Write-Fail "Error: $_"
    $testResults += @{Name="MEDIUM Risk"; Passed=$false}
}

# =============================================================================
# Test 3: LOW Risk -> IGNORE
# =============================================================================
Write-Header "Test 3: LOW Risk Alert (IGNORE)"

$alert = @{
    event_id = "ps-low-$(Get-Random)"
    timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    attack_type = "reconnaissance"
    risk_score = 0.15    # Below 0.35
    confidence = 0.50
    src_ips = @("192.168.1.50")
    device = @{ id = 10003 }
} | ConvertTo-Json -Depth 5

Write-Info "Sending: risk=0.15"

try {
    $response = Invoke-RestMethod -Uri "$AI_AGENT/ml/alert" -Method Post -Body $alert -ContentType "application/json"
    Write-Info "  Result: triage_action=$($response.triage_action)"
    
    if ($response.triage_action -eq "ignore") {
        Write-OK "Test PASSED: LOW risk triggered IGNORE"
        $testResults += @{Name="LOW Risk"; Passed=$true}
    } else {
        Write-Fail "Expected ignore, got $($response.triage_action)"
        $testResults += @{Name="LOW Risk"; Passed=$false}
    }
} catch {
    Write-Fail "Error: $_"
    $testResults += @{Name="LOW Risk"; Passed=$false}
}

# =============================================================================
# Test 4: CRITICAL Risk -> ESCALATE
# =============================================================================
Write-Header "Test 4: CRITICAL Risk Alert (ESCALATE)"

$alert = @{
    event_id = "ps-crit-$(Get-Random)"
    timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    attack_type = "data_exfiltration"
    risk_score = 0.95    # Above 0.92
    confidence = 0.90
    src_ips = @("203.0.113.100")
    device = @{ id = 10004 }
} | ConvertTo-Json -Depth 5

Write-Info "Sending: risk=0.95"

try {
    $response = Invoke-RestMethod -Uri "$AI_AGENT/ml/alert" -Method Post -Body $alert -ContentType "application/json"
    Write-Info "  Result: triage_action=$($response.triage_action) severity=$($response.severity)"
    
    if ($response.triage_action -eq "escalate") {
        Write-OK "Test PASSED: CRITICAL risk triggered ESCALATE"
        $testResults += @{Name="CRITICAL Risk"; Passed=$true}
    } else {
        Write-Fail "Expected escalate, got $($response.triage_action)"
        $testResults += @{Name="CRITICAL Risk"; Passed=$false}
    }
} catch {
    Write-Fail "Error: $_"
    $testResults += @{Name="CRITICAL Risk"; Passed=$false}
}

# =============================================================================
# Test 5: Whitelisted IP -> IGNORE
# =============================================================================
Write-Header "Test 5: Whitelisted IP (IGNORE)"

$alert = @{
    event_id = "ps-white-$(Get-Random)"
    timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    attack_type = "brute_force"
    risk_score = 0.99
    confidence = 0.99
    src_ips = @("127.0.0.1")  # Whitelisted
    device = @{ id = 10005 }
} | ConvertTo-Json -Depth 5

Write-Info "Sending: IP=127.0.0.1 (whitelisted) risk=0.99"

try {
    $response = Invoke-RestMethod -Uri "$AI_AGENT/ml/alert" -Method Post -Body $alert -ContentType "application/json"
    Write-Info "  Result: triage_action=$($response.triage_action)"
    
    if ($response.triage_action -eq "ignore") {
        Write-OK "Test PASSED: Whitelisted IP triggered IGNORE"
        $testResults += @{Name="Whitelisted IP"; Passed=$true}
    } else {
        Write-Fail "Expected ignore, got $($response.triage_action)"
        $testResults += @{Name="Whitelisted IP"; Passed=$false}
    }
} catch {
    Write-Fail "Error: $_"
    $testResults += @{Name="Whitelisted IP"; Passed=$false}
}

# =============================================================================
# Test 6: Report Retrieval
# =============================================================================
Write-Header "Test 6: Report Retrieval"

if ($reportId) {
    try {
        $report = Invoke-RestMethod -Uri "$AI_AGENT/api/reports/$reportId" -Method Get
        Write-OK "Report retrieved"
        Write-Host "  Attack: $($report.attack_type)" -ForegroundColor White
        Write-Host "  Severity: $($report.severity)" -ForegroundColor White
        Write-Host "  Decision: $($report.triage_action)" -ForegroundColor White
        Write-Host "  Recommendations: $($report.recommended_actions.Count) items" -ForegroundColor Gray
        $testResults += @{Name="Report Retrieval"; Passed=$true}
    } catch {
        Write-Fail "Error: $_"
        $testResults += @{Name="Report Retrieval"; Passed=$false}
    }
} else {
    Write-Info "Skipped - no report ID"
    $testResults += @{Name="Report Retrieval"; Passed=$false}
}

# =============================================================================
# Test 7: Statistics
# =============================================================================
Write-Header "Test 7: Statistics"

try {
    $stats = Invoke-RestMethod -Uri "$AI_AGENT/api/stats" -Method Get
    Write-OK "Statistics retrieved"
    Write-Host "  Total Reports: $($stats.total_reports)" -ForegroundColor White
    Write-Host "  By Action: $($stats.by_triage_action | ConvertTo-Json -Compress)" -ForegroundColor Gray
    $testResults += @{Name="Statistics"; Passed=$true}
} catch {
    Write-Fail "Error: $_"
    $testResults += @{Name="Statistics"; Passed=$false}
}

# =============================================================================
# Summary
# =============================================================================
Write-Header "TEST SUMMARY"

$passed = ($testResults | Where-Object { $_.Passed }).Count
$total = $testResults.Count

foreach ($test in $testResults) {
    if ($test.Passed) {
        Write-Host "  [PASS] $($test.Name)" -ForegroundColor Green
    } else {
        Write-Host "  [FAIL] $($test.Name)" -ForegroundColor Red
    }
}

Write-Host "`nTotal: $passed/$total tests passed" -ForegroundColor White

if ($passed -eq $total) {
    Write-Host "`n[SUCCESS] All tests passed!" -ForegroundColor Green
} else {
    Write-Host "`n[PARTIAL] $($total - $passed) test(s) failed" -ForegroundColor Yellow
}
