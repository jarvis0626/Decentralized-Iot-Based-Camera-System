# Test AI Agent Integration Script
# This script sends test ML alerts to the AI Agent via the ML Engine API
# No camera or PCAP file needed!

$ML_ENGINE_URL = "http://localhost:8000"
$AI_AGENT_URL = "http://localhost:8002"

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "AI Agent Integration Test" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Test 1: Check if ML Engine is running
Write-Host "1. Checking ML Engine status..." -ForegroundColor Yellow
try {
    $status = Invoke-RestMethod -Uri "$ML_ENGINE_URL/status" -Method GET -ErrorAction Stop
    Write-Host "   ✓ ML Engine is running" -ForegroundColor Green
} catch {
    Write-Host "   ✗ ML Engine is not running at $ML_ENGINE_URL" -ForegroundColor Red
    Write-Host "   Please start the ML Engine first!" -ForegroundColor Yellow
    exit 1
}

# Test 2: Check if AI Agent is running
Write-Host "2. Checking AI Agent status..." -ForegroundColor Yellow
try {
    $agentStatus = Invoke-RestMethod -Uri "$AI_AGENT_URL/health" -Method GET -ErrorAction Stop
    Write-Host "   ✓ AI Agent is running" -ForegroundColor Green
} catch {
    Write-Host "   ✗ AI Agent is not running at $AI_AGENT_URL" -ForegroundColor Red
    Write-Host "   Please start the AI Agent first!" -ForegroundColor Yellow
    exit 1
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Sending Test Alerts" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Test 3: Send Botnet alert (Critical - highest risk)
Write-Host "3. Sending Botnet alert (Critical threat)..." -ForegroundColor Yellow
try {
    $botnetAlert = Invoke-RestMethod -Uri "$ML_ENGINE_URL/test/ai-agent-alert?threat_type=Botnet&device_id=1&device_ip=192.168.1.100&count=5&ml_confidence=0.90" -Method POST
    if ($botnetAlert.success) {
        Write-Host "   ✓ Botnet alert sent successfully!" -ForegroundColor Green
        Write-Host "   Event ID: $($botnetAlert.alert_sent.event_id)" -ForegroundColor Gray
        Write-Host "   Risk Score: $($botnetAlert.alert_sent.risk_score)" -ForegroundColor Gray
        Write-Host "   AI Action: $($botnetAlert.ai_agent_response.triage_action)" -ForegroundColor Gray
        Write-Host "   Severity: $($botnetAlert.ai_agent_response.severity)" -ForegroundColor Gray
    }
} catch {
    Write-Host "   ✗ Failed to send Botnet alert: $($_.Exception.Message)" -ForegroundColor Red
}

Start-Sleep -Seconds 2

# Test 4: Send C&C alert (Critical)
Write-Host ""
Write-Host "4. Sending C&C Communication alert..." -ForegroundColor Yellow
try {
    $ccAlert = Invoke-RestMethod -Uri "$ML_ENGINE_URL/test/ai-agent-alert?threat_type=C&C&device_id=2&device_ip=192.168.1.101&count=3&ml_confidence=0.85" -Method POST
    if ($ccAlert.success) {
        Write-Host "   ✓ C&C alert sent successfully!" -ForegroundColor Green
        Write-Host "   Event ID: $($ccAlert.alert_sent.event_id)" -ForegroundColor Gray
        Write-Host "   Risk Score: $($ccAlert.alert_sent.risk_score)" -ForegroundColor Gray
        Write-Host "   AI Action: $($ccAlert.ai_agent_response.triage_action)" -ForegroundColor Gray
    }
} catch {
    Write-Host "   ✗ Failed to send C&C alert: $($_.Exception.Message)" -ForegroundColor Red
}

Start-Sleep -Seconds 2

# Test 5: Send DDoS alert (High risk)
Write-Host ""
Write-Host "5. Sending DDoS alert..." -ForegroundColor Yellow
try {
    $ddosAlert = Invoke-RestMethod -Uri "$ML_ENGINE_URL/test/ai-agent-alert?threat_type=DDoS&device_id=3&device_ip=192.168.1.102&count=10&ml_confidence=0.80" -Method POST
    if ($ddosAlert.success) {
        Write-Host "   ✓ DDoS alert sent successfully!" -ForegroundColor Green
        Write-Host "   Event ID: $($ddosAlert.alert_sent.event_id)" -ForegroundColor Gray
        Write-Host "   Risk Score: $($ddosAlert.alert_sent.risk_score)" -ForegroundColor Gray
        Write-Host "   AI Action: $($ddosAlert.ai_agent_response.triage_action)" -ForegroundColor Gray
    }
} catch {
    Write-Host "   ✗ Failed to send DDoS alert: $($_.Exception.Message)" -ForegroundColor Red
}

Start-Sleep -Seconds 2

# Test 6: Send Port Scan alert (Medium risk)
Write-Host ""
Write-Host "6. Sending Port Scan alert..." -ForegroundColor Yellow
try {
    $scanAlert = Invoke-RestMethod -Uri "$ML_ENGINE_URL/test/ai-agent-alert?threat_type=PortScan&device_id=4&device_ip=192.168.1.103&count=20&ml_confidence=0.75" -Method POST
    if ($scanAlert.success) {
        Write-Host "   ✓ Port Scan alert sent successfully!" -ForegroundColor Green
        Write-Host "   Event ID: $($scanAlert.alert_sent.event_id)" -ForegroundColor Gray
        Write-Host "   Risk Score: $($scanAlert.alert_sent.risk_score)" -ForegroundColor Gray
        Write-Host "   AI Action: $($scanAlert.ai_agent_response.triage_action)" -ForegroundColor Gray
    }
} catch {
    Write-Host "   ✗ Failed to send Port Scan alert: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Test Complete!" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Next Steps:" -ForegroundColor Yellow
Write-Host "1. Open your browser to: http://localhost:3000/ai-agent" -ForegroundColor White
Write-Host "2. You should see the threat reports generated from these test alerts" -ForegroundColor White
Write-Host "3. Check the AI Agent's decision and severity assessment" -ForegroundColor White
Write-Host ""
Write-Host "You can also send custom alerts using:" -ForegroundColor Yellow
Write-Host '  Invoke-RestMethod -Uri "http://localhost:8000/test/ai-agent-alert?threat_type=Malware&device_id=5&device_ip=192.168.1.104&count=3&ml_confidence=0.85" -Method POST' -ForegroundColor Gray
Write-Host ""




