# rtsp_capture.py
"""
RTSP Stream Traffic Capture Module
Captures network traffic from RTSP streams using tcpdump (WSL) or Npcap (Windows)

This module tries Windows/Npcap first (better for Windows app traffic),
then falls back to WSL tcpdump if Npcap is not available.
"""

import subprocess
import shlex
import re
import time
from pathlib import Path
from typing import Optional, Tuple
from urllib.parse import urlparse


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


def _run_wsl_cmd(cmd: str, timeout: Optional[int] = None):
    """Execute a command in WSL bash shell."""
    return subprocess.run(
        ["wsl", "bash", "-c", cmd],
        capture_output=True,
        text=True,
        timeout=timeout
    )


def _run_wsl_root(cmd: str, timeout: Optional[int] = None):
    """Execute a command in WSL as root."""
    return subprocess.run(
        ["wsl", "-u", "root", "bash", "-c", cmd],
        capture_output=True,
        text=True,
        timeout=timeout
    )


def parse_rtsp_url(rtsp_url: str) -> Tuple[str, int]:
    """
    Parse RTSP URL to extract IP and port.
    
    Args:
        rtsp_url: RTSP URL (e.g., rtsp://user:pass@192.168.0.7:554/stream1)
    
    Returns:
        Tuple of (ip_address, port)
    """
    parsed = urlparse(rtsp_url)
    host = parsed.hostname
    port = parsed.port or 554  # Default RTSP port
    
    if not host:
        raise ValueError(f"Could not parse host from RTSP URL: {rtsp_url}")
    
    return host, port


def capture_rtsp_traffic(
    rtsp_url: str,
    output_dir: Path,
    duration: int = 30,
    interface: Optional[str] = None,
    prefer_windows: bool = True
) -> str:
    """
    Capture network traffic from an RTSP stream.
    
    Tries Windows/Npcap first (can see Windows app traffic), 
    then falls back to WSL tcpdump if Npcap is not available.
    
    Args:
        rtsp_url: RTSP stream URL
        output_dir: Directory to save the PCAP file
        duration: Capture duration in seconds (default: 30)
        interface: Network interface to capture on (None = auto-detect)
        prefer_windows: Try Windows/Npcap first (default: True)
    
    Returns:
        Path to the captured PCAP file (Windows path)
    """
    # ONLY USE NPCAP - NO WSL FALLBACK!
    print("[RTSP Capture] NPCAP ONLY - NO WSL TCPDUMP!")
    
    try:
        print("[RTSP Capture] Importing Npcap module...")
        from rtsp_capture_windows import capture_rtsp_traffic_windows, check_npcap_installed
        print("[RTSP Capture] Import successful")
        
        print("[RTSP Capture] Checking Npcap...")
        npcap_available = check_npcap_installed()
        print(f"[RTSP Capture] Npcap available: {npcap_available}")
        
        if not npcap_available:
            raise RuntimeError(
                "ERROR: NPCAP NOT AVAILABLE!\n\n"
                "Install Npcap from: https://npcap.com/\n"
                "Enable 'WinPcap API-compatible Mode' during installation.\n"
                "Then restart this application."
            )
        
        print("[RTSP Capture] USING NPCAP ONLY")
        print(f"[RTSP Capture] Make sure VLC is PLAYING: {rtsp_url}")
        
        # Use Npcap - NO FALLBACK!
        result = capture_rtsp_traffic_windows(rtsp_url, output_dir, duration, interface)
        print("[RTSP Capture] SUCCESS!")
        return result
        
    except ImportError as e:
        raise RuntimeError(
            f"ERROR: CANNOT IMPORT NPCAP!\n\n"
            f"Install: pip install scapy\n"
            f"Then install Npcap from: https://npcap.com/"
        )
    except Exception as e:
        error_msg = str(e)
        if "No packets" in error_msg or "no packets" in error_msg.lower():
            raise RuntimeError(
                f"ERROR: NO PACKETS CAPTURED!\n\n"
                f"SOLUTION:\n"
                f"1. Open VLC\n"
                f"2. Play: {rtsp_url}\n"
                f"3. Make sure it's PLAYING (video showing)\n"
                f"4. Then capture again\n\n"
                f"The stream must be actively playing!"
            )
        raise


def _capture_rtsp_traffic_wsl(
    rtsp_url: str,
    output_dir: Path,
    duration: int = 30,
    interface: Optional[str] = None
) -> str:
    """
    Capture network traffic from an RTSP stream using tcpdump (WSL).
    
    Note: WSL's tcpdump cannot see Windows application traffic.
    Use Windows/Npcap capture for better results with Windows apps.
    
    Args:
        rtsp_url: RTSP stream URL
        output_dir: Directory to save the PCAP file
        duration: Capture duration in seconds (default: 30)
        interface: Network interface to capture on (None = auto-detect)
    
    Returns:
        Path to the captured PCAP file (Windows path)
    """
    # Parse RTSP URL
    ip, port = parse_rtsp_url(rtsp_url)
    
    # Create output filename
    timestamp = int(time.time())
    pcap_name = f"rtsp_capture_{ip}_{port}_{timestamp}.pcap"
    win_pcap_path = output_dir / pcap_name
    wsl_pcap_path = _win_to_wsl_path(str(win_pcap_path))
    
    # Auto-detect interface if not provided
    if interface is None:
        # Method 1: Extract interface from default route using sed (more reliable)
        iface_cmd1 = "ip route | grep '^default' | sed -n 's/.*dev \\([^ ]*\\).*/\\1/p' | head -1"
        iface_proc1 = _run_wsl_cmd(iface_cmd1)
        interface = iface_proc1.stdout.strip()
        
        # Method 2: Get first non-loopback interface from ip link
        if not interface:
            iface_cmd2 = "ip -o link show | grep -v 'lo:' | head -1 | awk -F': ' '{print $2}' | awk '{print $1}'"
            iface_proc2 = _run_wsl_cmd(iface_cmd2)
            interface = iface_proc2.stdout.strip()
        
        # Method 3: List all interfaces and pick first non-loopback
        if not interface:
            iface_cmd3 = "ls /sys/class/net/ | grep -v lo | head -1"
            iface_proc3 = _run_wsl_cmd(iface_cmd3)
            interface = iface_proc3.stdout.strip()
        
        # Method 4: Try common interface names
        if not interface:
            for candidate in ["eth0", "eth1", "ens33", "wlan0", "enp0s3", "ens160"]:
                check_cmd = f"ip link show {candidate} >/dev/null 2>&1 && echo {candidate}"
                check_proc = _run_wsl_cmd(check_cmd)
                if check_proc.returncode == 0 and candidate in check_proc.stdout:
                    interface = candidate
                    break
        
        # Final fallback - use eth0 (WSL's virtual interface)
        # Note: "any" in WSL doesn't capture Windows network traffic
        if not interface:
            print("[RTSP Capture] Warning: Could not auto-detect interface, using 'eth0'")
            interface = "eth0"
    
    # Build tcpdump command
    # Capture traffic to/from the RTSP server IP and port
    # Note: In WSL, we need to use eth0 to capture traffic, but this may not capture
    # Windows application traffic. For Windows apps, consider using Windows tools.
    filter_expr = f"host {ip} and port {port}"
    
    # Use -n to not resolve hostnames (faster) and -s 0 to capture full packets
    tcpdump_cmd = (
        f"timeout {duration} tcpdump -i {shlex.quote(interface)} "
        f"-n -s 0 "
        f"-w {shlex.quote(wsl_pcap_path)} "
        f"{shlex.quote(filter_expr)} 2>&1 || true"
    )
    
    print(f"[RTSP Capture] Starting capture for {duration}s...")
    print(f"  URL: {rtsp_url}")
    print(f"  Target: {ip}:{port}")
    print(f"  Interface: {interface}")
    print(f"  Output: {win_pcap_path}")
    
    # Run tcpdump as root (needs permissions for packet capture)
    # Add extra buffer for timeout (at least 120 seconds more than duration to avoid timeouts)
    timeout_buffer = max(120, duration + 120)
    print(f"[RTSP Capture] Starting WSL tcpdump with {duration}s capture, {timeout_buffer}s timeout")
    proc = _run_wsl_root(tcpdump_cmd, timeout=timeout_buffer)
    
    # Make sure the file is readable (root might have created it with restricted permissions)
    if win_pcap_path.exists():
        # Change ownership/permissions so it's accessible
        chmod_cmd = f"chmod 644 {shlex.quote(wsl_pcap_path)}"
        _run_wsl_root(chmod_cmd)
    
    # Check if PCAP was created
    if not win_pcap_path.exists():
        # Check if tcpdump is installed
        check_tcpdump = _run_wsl_cmd("which tcpdump")
        if check_tcpdump.returncode != 0:
            raise RuntimeError(
                "tcpdump not found in WSL. Install with: sudo apt install tcpdump"
            )
        
        # Check if interface exists
        if interface != "any":
            check_iface = _run_wsl_cmd(f"ip link show {interface} >/dev/null 2>&1; echo $?")
            if check_iface.stdout.strip() != "0":
                # List available interfaces for debugging
                available = list_available_interfaces()
                
                raise RuntimeError(
                    f"Interface '{interface}' not found.\n"
                    f"Available interfaces: {', '.join(available) if available else 'none found'}\n"
                    f"tcpdump command: {tcpdump_cmd}\n"
                    f"STDOUT: {proc.stdout}\n"
                    f"STDERR: {proc.stderr}\n"
                    f"Try specifying an interface manually (e.g., '{available[0] if available else 'eth0'}') or use 'any' to capture on all interfaces."
                )
        
        raise RuntimeError(
            f"tcpdump did not create PCAP file.\n"
            f"Command: {tcpdump_cmd}\n"
            f"STDOUT: {proc.stdout}\n"
            f"STDERR: {proc.stderr}\n"
            f"Interface used: {interface}\n"
            f"Tip: Try using interface 'any' to capture on all interfaces."
        )
    
    # Check PCAP file size - 24 bytes is just the PCAP header, need actual packets
    file_size = win_pcap_path.stat().st_size
    if file_size <= 24:
        # Verify with tcpdump that there are no packets
        check_cmd = f"tcpdump -r {shlex.quote(wsl_pcap_path)} -c 1 2>&1 | head -5"
        check_proc = _run_wsl_cmd(check_cmd)
        
        # WSL-specific issue: tcpdump in WSL cannot see Windows application traffic
        wsl_note = (
            f"\n\n⚠️  WSL NETWORKING LIMITATION DETECTED:\n"
            f"WSL's tcpdump cannot capture traffic from Windows applications (like VLC).\n"
            f"Even though VLC can access the stream, WSL's virtual network interface\n"
            f"doesn't see that traffic.\n\n"
            f"SOLUTIONS:\n"
            f"1. Run RTSP client INSIDE WSL (not Windows):\n"
            f"   wsl bash -c 'ffmpeg -rtsp_transport tcp -i \"{rtsp_url}\" -t 30 -f null -'\n"
            f"   (This will generate traffic WSL can capture)\n\n"
            f"2. Use Windows packet capture tools (Npcap + Python scapy)\n\n"
            f"3. Capture with Wireshark on Windows, then upload the PCAP file\n\n"
            f"4. Use a network tap/port mirroring setup\n"
        )
        
        raise RuntimeError(
            f"Captured PCAP file has no packets (size: {file_size} bytes).\n"
            f"Possible issues:\n"
            f"  1. RTSP stream is not active or accessible\n"
            f"  2. Network interface '{interface}' is not capturing traffic\n"
            f"  3. No traffic to/from {ip}:{port} during capture\n"
            f"  4. Firewall blocking traffic\n"
            f"{wsl_note}"
            f"Tip: If VLC works, the stream is fine - but WSL can't see Windows app traffic.\n"
            f"tcpdump output: {check_proc.stdout[:200]}"
        )
    
    # Verify packet count
    count_cmd = f"tcpdump -r {shlex.quote(wsl_pcap_path)} -c 1000 2>&1 | wc -l"
    count_proc = _run_wsl_cmd(count_cmd)
    packet_count = 0
    try:
        packet_count = int(count_proc.stdout.strip().split()[0]) if count_proc.stdout.strip() else 0
    except:
        pass
    
    if packet_count == 0:
        raise RuntimeError(
            f"PCAP file exists but contains no packets.\n"
            f"File size: {file_size} bytes\n"
            f"Make sure the RTSP stream is active and the network interface is correct."
        )
    
    print(f"[RTSP Capture] Captured {file_size} bytes ({packet_count} packets) to {win_pcap_path}")
    
    return str(win_pcap_path)


def check_tcpdump_installed() -> bool:
    """Check if tcpdump is installed in WSL."""
    proc = _run_wsl_cmd("which tcpdump")
    return proc.returncode == 0


def list_available_interfaces() -> list:
    """List all available network interfaces in WSL."""
    # Get all interfaces
    proc = _run_wsl_cmd("ip -o link show | awk -F': ' '{print $2}' | awk '{print $1}'")
    if proc.returncode == 0:
        interfaces = [iface.strip() for iface in proc.stdout.strip().split('\n') if iface.strip()]
        return interfaces
    return []

