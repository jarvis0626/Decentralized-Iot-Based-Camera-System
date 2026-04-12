# suricata_runner.py
"""
Suricata Runner Module for WSL - FIXED VERSION
"""

import subprocess
import shlex
import json
import hashlib
from pathlib import Path
from typing import Optional, Dict, Any

DEFAULT_SURICATA_BIN = "/usr/bin/suricata"
DEFAULT_SURICATA_CONFIG = "/etc/suricata/suricata.yaml"


def _win_to_wsl_path(win_path: str) -> str:
    """Convert Windows path to WSL path."""
    proc = subprocess.run(
        ["wsl", "wslpath", "-a", "-u", win_path],
        capture_output=True, text=True
    )
    out = proc.stdout.strip()
    if out:
        return out
    p = Path(win_path)
    drive = p.drive.rstrip(":").lower()
    tail = p.as_posix().lstrip("/").split(":", 1)[-1]
    return f"/mnt/{drive}{tail}"


def _run_wsl_cmd(cmd: str, timeout: Optional[int] = 300):
    """Execute a command in WSL bash shell."""
    return subprocess.run(
        ["wsl", "bash", "-c", cmd],
        capture_output=True,
        text=True,
        timeout=timeout
    )


def _run_wsl_root(cmd: str, timeout: Optional[int] = 300):
    """Execute a command in WSL as root."""
    return subprocess.run(
        ["wsl", "-u", "root", "bash", "-c", cmd],
        capture_output=True,
        text=True,
        timeout=timeout
    )


def check_suricata_installed(suricata_bin: str = DEFAULT_SURICATA_BIN) -> Dict[str, Any]:
    """Check if Suricata is installed."""
    check_cmd = f"{suricata_bin} -V 2>/dev/null || echo 'NOT_FOUND'"
    proc = _run_wsl_cmd(check_cmd, timeout=30)
    
    if "NOT_FOUND" in proc.stdout or proc.returncode != 0:
        return {"installed": False, "error": "Suricata not found"}
    
    return {"installed": True, "version_info": proc.stdout.strip()}


def run_suricata(
    win_pcap_path: str,
    suricata_bin: str = DEFAULT_SURICATA_BIN,
    suricata_config: str = DEFAULT_SURICATA_CONFIG,
    timeout: int = 600
) -> str:
    """
    Run Suricata on a PCAP file and return path to eve.json.
    
    Returns:
        Windows path to generated eve.json file
    """
    win_pcap = Path(win_pcap_path).resolve()
    if not win_pcap.exists():
        raise FileNotFoundError(f"PCAP not found: {win_pcap}")
    
    win_dir = win_pcap.parent
    pcap_name = win_pcap.name
    wsl_pcap = _win_to_wsl_path(str(win_pcap))
    
    # Create unique log directory in /tmp
    pcap_hash = hashlib.md5(pcap_name.encode()).hexdigest()[:8]
    log_dir = f"/tmp/suricata_{pcap_hash}"
    
    # Setup: create dir, clean old files (as root for permissions)
    setup_cmd = f"rm -rf {log_dir} && mkdir -p {log_dir} && chmod 777 {log_dir}"
    _run_wsl_root(setup_cmd)
    
    # Run Suricata as root (needs permissions for rules)
    suricata_cmd = (
        f"{suricata_bin} "
        f"-c {suricata_config} "
        f"-r {shlex.quote(wsl_pcap)} "
        f"-l {log_dir} "
        f"-k none 2>&1"
    )
    
    try:
        proc = _run_wsl_root(suricata_cmd, timeout=timeout)
    except subprocess.TimeoutExpired:
        raise RuntimeError(f"Suricata timed out after {timeout}s")
    
    # Check for eve.json
    eve_wsl_path = f"{log_dir}/eve.json"
    check_eve = _run_wsl_cmd(f"test -f {eve_wsl_path} && wc -l {eve_wsl_path}")
    
    if check_eve.returncode != 0:
        raise RuntimeError(
            f"Suricata did not create eve.json\n"
            f"Command output: {proc.stdout[:500]}"
        )
    
    # Copy eve.json to Windows-accessible location
    win_log_dir = win_dir / "suricata_logs"
    win_log_dir.mkdir(exist_ok=True)
    
    wsl_win_dir = _win_to_wsl_path(str(win_log_dir))
    copy_cmd = f"cp {eve_wsl_path} {wsl_win_dir}/eve.json"
    _run_wsl_root(copy_cmd)
    
    win_eve_path = win_log_dir / "eve.json"
    
    if not win_eve_path.exists():
        # Fallback: read content and write directly
        read_cmd = f"cat {eve_wsl_path}"
        result = _run_wsl_cmd(read_cmd)
        if result.stdout:
            win_eve_path.write_text(result.stdout)
    
    if not win_eve_path.exists() or win_eve_path.stat().st_size == 0:
        raise RuntimeError(f"Failed to copy eve.json to {win_eve_path}")
    
    return str(win_eve_path)


def run_suricata_simple(
    win_pcap_path: str,
    suricata_bin: str = DEFAULT_SURICATA_BIN,
    timeout: int = 600
) -> str:
    """Simplified Suricata runner."""
    return run_suricata(win_pcap_path, suricata_bin, DEFAULT_SURICATA_CONFIG, timeout)


def cleanup_suricata_logs(win_dir: str):
    """Clean up Suricata log directory."""
    log_dir = Path(win_dir) / "suricata_logs"
    if log_dir.exists():
        import shutil
        try:
            shutil.rmtree(log_dir)
        except:
            pass


if __name__ == "__main__":
    print("Checking Suricata...")
    status = check_suricata_installed()
    print(json.dumps(status, indent=2))
    
    if status.get("installed"):
        print("\nSuricata is ready!")
        print("EVE JSON logging: ENABLED")

