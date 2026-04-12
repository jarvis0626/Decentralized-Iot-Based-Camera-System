# tests/test_e2e.py
"""
End-to-End Test for DICS AI Agent + Orchestrator

=== HOW TO RUN ===

Terminal 1 - Start Orchestrator:
    cd D:\Projects\cctv-orchestrator
    .\.venv\Scripts\activate
    uvicorn app.main:app --port 8001

Terminal 2 - Start AI Agent:
    cd D:\Projects\cctv-orchestrator
    .\.venv\Scripts\activate
    uvicorn ai_agent.main:app --port 8002

Terminal 3 - Run Test:
    cd D:\Projects\cctv-orchestrator
    .\.venv\Scripts\activate
    python tests/test_e2e.py
"""
import os
import sys
import time
import uuid
import requests
from datetime import datetime

AI_AGENT_URL = os.environ.get("AI_AGENT_URL", "http://127.0.0.1:8002")
ORCHESTRATOR_URL = os.environ.get("ORCHESTRATOR_URL", "http://127.0.0.1:8001")


def print_header(text):
    print(f"\n{'='*60}")
    print(f" {text}")
    print('='*60)


def print_ok(text):
    print(f"[OK] {text}")


def print_fail(text):
    print(f"[FAIL] {text}")


def print_info(text):
    print(f"[INFO] {text}")


def check_services():
    """Check if services are running"""
    print_header("Checking Services")
    
    try:
        r = requests.get(f"{AI_AGENT_URL}/health", timeout=5)
        if r.status_code == 200:
            print_ok(f"AI Agent running at {AI_AGENT_URL}")
        else:
            print_fail(f"AI Agent returned {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"AI Agent not reachable: {e}")
        return False
    
    try:
        r = requests.get(f"{ORCHESTRATOR_URL}/health", timeout=5)
        if r.status_code == 200:
            print_ok(f"Orchestrator running at {ORCHESTRATOR_URL}")
        else:
            print_fail(f"Orchestrator returned {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Orchestrator not reachable: {e}")
        return False
    
    return True


def test_high_risk_alert():
    """
    Test HIGH risk alert - should AUTO_MITIGATE
    risk=0.85, confidence=0.90 -> AUTO_MITIGATE
    """
    print_header("Test 1: HIGH Risk Alert (AUTO_MITIGATE)")
    
    alert = {
        "event_id": f"e2e-high-{uuid.uuid4().hex[:8]}",
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": "brute_force",
        "risk_score": 0.85,  # Above 0.75 threshold
        "confidence": 0.90,  # Above 0.80 threshold
        "src_ips": ["198.51.100.55"],
        "device": {
            "id": 10001,
            "ip": "10.0.0.1",
            "vendor": "Hikvision"
        },
        "evidence": {"failed_attempts": 150}
    }
    
    print_info(f"Sending: risk={alert['risk_score']} confidence={alert['confidence']}")
    
    try:
        r = requests.post(f"{AI_AGENT_URL}/ml/alert", json=alert, timeout=30)
        if r.status_code == 200:
            data = r.json()
            action = data['triage_action']
            print_info(f"  Result: triage_action={action}, severity={data['severity']}")
            
            if action == 'auto_mitigate':
                print_ok("Test PASSED: HIGH risk triggered AUTO_MITIGATE")
                return data['report_id'], True
            else:
                print_fail(f"Expected auto_mitigate, got {action}")
                return data.get('report_id'), False
        else:
            print_fail(f"HTTP {r.status_code}")
            return None, False
    except Exception as e:
        print_fail(f"Error: {e}")
        return None, False


def test_medium_risk_alert():
    """
    Test MEDIUM risk alert - should MONITOR
    risk=0.50 -> MONITOR (above 0.35 threshold)
    """
    print_header("Test 2: MEDIUM Risk Alert (MONITOR)")
    
    alert = {
        "event_id": f"e2e-med-{uuid.uuid4().hex[:8]}",
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": "port_scan",
        "risk_score": 0.50,  # Above 0.35 monitor threshold
        "confidence": 0.75,
        "src_ips": ["192.168.1.200"],
        "device": {"id": 10002, "ip": "10.0.0.2"}
    }
    
    print_info(f"Sending: risk={alert['risk_score']}")
    
    try:
        r = requests.post(f"{AI_AGENT_URL}/ml/alert", json=alert, timeout=30)
        if r.status_code == 200:
            data = r.json()
            action = data['triage_action']
            print_info(f"  Result: triage_action={action}")
            
            if action == 'monitor':
                print_ok("Test PASSED: MEDIUM risk triggered MONITOR")
                return True
            else:
                print_fail(f"Expected monitor, got {action}")
                return False
        else:
            print_fail(f"HTTP {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Error: {e}")
        return False


def test_low_risk_alert():
    """
    Test LOW risk alert - should IGNORE
    risk=0.15 -> IGNORE (below 0.35 threshold)
    """
    print_header("Test 3: LOW Risk Alert (IGNORE)")
    
    alert = {
        "event_id": f"e2e-low-{uuid.uuid4().hex[:8]}",
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": "reconnaissance",
        "risk_score": 0.15,
        "confidence": 0.50,
        "src_ips": ["192.168.1.50"],
        "device": {"id": 10003, "ip": "10.0.0.3"}
    }
    
    print_info(f"Sending: risk={alert['risk_score']}")
    
    try:
        r = requests.post(f"{AI_AGENT_URL}/ml/alert", json=alert, timeout=30)
        if r.status_code == 200:
            data = r.json()
            action = data['triage_action']
            print_info(f"  Result: triage_action={action}")
            
            if action == 'ignore':
                print_ok("Test PASSED: LOW risk triggered IGNORE")
                return True
            else:
                print_fail(f"Expected ignore, got {action}")
                return False
        else:
            print_fail(f"HTTP {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Error: {e}")
        return False


def test_critical_alert():
    """
    Test CRITICAL risk alert - should ESCALATE
    risk=0.95 -> ESCALATE (above 0.92 threshold)
    """
    print_header("Test 4: CRITICAL Risk Alert (ESCALATE)")
    
    alert = {
        "event_id": f"e2e-crit-{uuid.uuid4().hex[:8]}",
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": "data_exfiltration",
        "risk_score": 0.95,  # Above 0.92 escalate threshold
        "confidence": 0.90,
        "src_ips": ["203.0.113.100"],
        "device": {"id": 10004, "ip": "10.0.0.4"}
    }
    
    print_info(f"Sending: risk={alert['risk_score']}")
    
    try:
        r = requests.post(f"{AI_AGENT_URL}/ml/alert", json=alert, timeout=30)
        if r.status_code == 200:
            data = r.json()
            action = data['triage_action']
            print_info(f"  Result: triage_action={action}, severity={data['severity']}")
            
            if action == 'escalate':
                print_ok("Test PASSED: CRITICAL risk triggered ESCALATE")
                return True
            else:
                print_fail(f"Expected escalate, got {action}")
                return False
        else:
            print_fail(f"HTTP {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Error: {e}")
        return False


def test_whitelist():
    """
    Test whitelisted IP - should IGNORE regardless of risk
    """
    print_header("Test 5: Whitelisted IP (IGNORE)")
    
    alert = {
        "event_id": f"e2e-white-{uuid.uuid4().hex[:8]}",
        "timestamp": datetime.utcnow().isoformat() + "Z",
        "attack_type": "brute_force",
        "risk_score": 0.99,
        "confidence": 0.99,
        "src_ips": ["127.0.0.1"],  # Whitelisted
        "device": {"id": 10005, "ip": "10.0.0.5"}
    }
    
    print_info(f"Sending: IP=127.0.0.1 (whitelisted) risk={alert['risk_score']}")
    
    try:
        r = requests.post(f"{AI_AGENT_URL}/ml/alert", json=alert, timeout=30)
        if r.status_code == 200:
            data = r.json()
            action = data['triage_action']
            print_info(f"  Result: triage_action={action}")
            
            if action == 'ignore':
                print_ok("Test PASSED: Whitelisted IP triggered IGNORE")
                return True
            else:
                print_fail(f"Expected ignore, got {action}")
                return False
        else:
            print_fail(f"HTTP {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Error: {e}")
        return False


def test_report_retrieval(report_id):
    """Test retrieving a report"""
    print_header("Test 6: Report Retrieval")
    
    if not report_id:
        print_info("Skipping - no report ID available")
        return False
    
    try:
        r = requests.get(f"{AI_AGENT_URL}/api/reports/{report_id}", timeout=10)
        if r.status_code == 200:
            report = r.json()
            print_ok(f"Retrieved report: {report_id[:16]}...")
            print_info(f"  Attack: {report['attack_type']}")
            print_info(f"  Severity: {report['severity']}")
            print_info(f"  Decision: {report['triage_action']}")
            print_info(f"  Recommendations: {len(report['recommended_actions'])} items")
            return True
        else:
            print_fail(f"HTTP {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Error: {e}")
        return False


def test_statistics():
    """Test statistics endpoint"""
    print_header("Test 7: Statistics")
    
    try:
        r = requests.get(f"{AI_AGENT_URL}/api/stats", timeout=10)
        if r.status_code == 200:
            stats = r.json()
            print_ok("Statistics retrieved")
            print_info(f"  Total Reports: {stats.get('total_reports', 0)}")
            print_info(f"  By Severity: {stats.get('by_severity', {})}")
            print_info(f"  By Action: {stats.get('by_triage_action', {})}")
            return True
        else:
            print_fail(f"HTTP {r.status_code}")
            return False
    except Exception as e:
        print_fail(f"Error: {e}")
        return False


def run_all_tests():
    """Run all E2E tests"""
    print_header("DICS AI Agent - End-to-End Tests")
    print(f"AI Agent: {AI_AGENT_URL}")
    print(f"Orchestrator: {ORCHESTRATOR_URL}")
    
    print("\nDecision Thresholds:")
    print("  ESCALATE:      risk >= 0.92")
    print("  AUTO_MITIGATE: risk >= 0.75 AND confidence >= 0.80")
    print("  MONITOR:       risk >= 0.35")
    print("  IGNORE:        risk < 0.35 OR whitelisted")
    
    if not check_services():
        print("\n[FAIL] Services not running!")
        return False
    
    results = []
    
    # Test 1: HIGH risk
    report_id, passed = test_high_risk_alert()
    results.append(("HIGH Risk -> AUTO_MITIGATE", passed))
    time.sleep(0.3)
    
    # Test 2: MEDIUM risk
    results.append(("MEDIUM Risk -> MONITOR", test_medium_risk_alert()))
    time.sleep(0.3)
    
    # Test 3: LOW risk
    results.append(("LOW Risk -> IGNORE", test_low_risk_alert()))
    time.sleep(0.3)
    
    # Test 4: CRITICAL risk
    results.append(("CRITICAL Risk -> ESCALATE", test_critical_alert()))
    time.sleep(0.3)
    
    # Test 5: Whitelist
    results.append(("Whitelisted IP -> IGNORE", test_whitelist()))
    time.sleep(0.3)
    
    # Test 6: Report retrieval
    results.append(("Report Retrieval", test_report_retrieval(report_id)))
    
    # Test 7: Statistics
    results.append(("Statistics", test_statistics()))
    
    # Summary
    print_header("TEST SUMMARY")
    passed = sum(1 for _, r in results if r)
    total = len(results)
    
    for name, result in results:
        status = "[PASS]" if result else "[FAIL]"
        print(f"  {status} {name}")
    
    print(f"\nTotal: {passed}/{total} tests passed")
    
    if passed == total:
        print("\n[SUCCESS] All tests passed!")
        return True
    else:
        print(f"\n[PARTIAL] {total - passed} test(s) failed")
        return False


if __name__ == "__main__":
    success = run_all_tests()
    sys.exit(0 if success else 1)
