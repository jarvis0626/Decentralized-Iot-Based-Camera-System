#!/usr/bin/env python3
"""
Test script to debug RTSP capture issues.
Run this to test packet capture on the RTSP stream.
"""

import sys
from pathlib import Path

# Add parent directory to path
sys.path.insert(0, str(Path(__file__).parent))

from rtsp_capture_windows import (
    capture_rtsp_traffic_windows,
    check_npcap_installed,
    check_rtsp_stream_active,
    find_interface_for_target,
    is_admin,
    parse_rtsp_url,
    list_available_interfaces
)

def test_capture():
    """Test RTSP capture with detailed diagnostics."""
    rtsp_url = "rtsp://Garuda:12345678@10.92.247.53:554/stream1"
    output_dir = Path(__file__).parent / "uploads"
    output_dir.mkdir(exist_ok=True)
    
    print("=" * 60)
    print("RTSP CAPTURE DIAGNOSTIC TEST")
    print("=" * 60)
    print(f"RTSP URL: {rtsp_url}")
    print()
    
    # 1. Check admin privileges
    print("[1] Checking admin privileges...")
    admin = is_admin()
    print(f"    Admin: {admin}")
    if not admin:
        print("    WARNING: Not running as Administrator!")
        print("    Run this script as Administrator for best results")
    print()
    
    # 2. Check Npcap
    print("[2] Checking Npcap installation...")
    npcap_ok = check_npcap_installed()
    print(f"    Npcap available: {npcap_ok}")
    if not npcap_ok:
        print("    ERROR: Npcap not available! Install from https://npcap.com/")
        return
    print()
    
    # 3. Parse RTSP URL
    print("[3] Parsing RTSP URL...")
    try:
        ip, port = parse_rtsp_url(rtsp_url)
        print(f"    IP: {ip}")
        print(f"    Port: {port}")
    except Exception as e:
        print(f"    ERROR: {e}")
        return
    print()
    
    # 4. Check stream connectivity
    print("[4] Checking RTSP stream connectivity...")
    stream_ok = check_rtsp_stream_active(rtsp_url, timeout=5)
    print(f"    Stream reachable: {stream_ok}")
    if not stream_ok:
        print("    WARNING: Cannot connect to stream!")
        print("    Make sure:")
        print("       - The camera is online")
        print("       - VLC can play the stream")
        print("       - Firewall is not blocking")
    print()
    
    # 5. List available interfaces
    print("[5] Listing available interfaces...")
    interfaces = list_available_interfaces()
    print(f"    Found {len(interfaces)} interfaces:")
    for iface in interfaces[:10]:  # Show first 10
        print(f"      - {iface}")
    print()
    
    # 6. Find best interface
    print("[6] Finding best interface for target...")
    best_iface = find_interface_for_target(ip)
    print(f"    Best interface: {best_iface}")
    print()
    
    # 7. Test capture (short duration)
    print("[7] Testing capture (10 seconds)...")
    print("    IMPORTANT: Open VLC and play the stream NOW!")
    print("    The stream must be actively playing during capture!")
    print()
    
    try:
        pcap_path = capture_rtsp_traffic_windows(
            rtsp_url=rtsp_url,
            output_dir=output_dir,
            duration=10,  # Short test
            interface=best_iface
        )
        print()
        print("=" * 60)
        print("CAPTURE SUCCESSFUL!")
        print("=" * 60)
        print(f"PCAP file: {pcap_path}")
        
        # Check file size
        pcap_file = Path(pcap_path)
        if pcap_file.exists():
            size = pcap_file.stat().st_size
            print(f"File size: {size} bytes")
            if size > 24:
                print("File contains packets!")
            else:
                print("WARNING: File is empty (only header)")
    except Exception as e:
        print()
        print("=" * 60)
        print("CAPTURE FAILED!")
        print("=" * 60)
        print(f"Error: {e}")
        print()
        print("TROUBLESHOOTING:")
        print("1. Make sure VLC is playing the stream")
        print("2. Run as Administrator")
        print("3. Check Npcap installation")
        print("4. Try a different interface")
        return
    
    print()
    print("=" * 60)
    print("TEST COMPLETE")
    print("=" * 60)

if __name__ == "__main__":
    test_capture()

