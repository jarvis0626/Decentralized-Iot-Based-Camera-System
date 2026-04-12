# rtsp_capture_windows.py
"""
Windows-based RTSP Stream Traffic Capture Module using Npcap
This module uses Python's scapy library with Npcap to capture Windows application traffic.
Much better than WSL's tcpdump which can't see Windows app traffic!
"""

import time
import sys
import socket
import subprocess
from pathlib import Path
from typing import Optional, Tuple, List
from urllib.parse import urlparse

try:
    from scapy.all import sniff, wrpcap, get_if_list, get_if_addr, IP
    SCAPY_AVAILABLE = True
except ImportError:
    SCAPY_AVAILABLE = False

try:
    import ctypes
    IS_WINDOWS = sys.platform == 'win32'
except:
    IS_WINDOWS = False


def is_admin() -> bool:
    """Check if running as administrator on Windows."""
    if not IS_WINDOWS:
        return False
    try:
        return ctypes.windll.shell32.IsUserAnAdmin() != 0
    except:
        return False


def check_rtsp_stream_active(rtsp_url: str, timeout: int = 5) -> bool:
    """
    Check if RTSP stream is active by attempting to connect to it.
    
    Args:
        rtsp_url: RTSP stream URL
        timeout: Connection timeout in seconds
    
    Returns:
        True if stream is reachable, False otherwise
    """
    try:
        ip, port = parse_rtsp_url(rtsp_url)
        
        # Try to connect to the RTSP port
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.settimeout(timeout)
        result = sock.connect_ex((ip, port))
        sock.close()
        
        return result == 0
    except Exception as e:
        print(f"[Stream Check] Error checking stream: {e}")
        return False


def find_interface_for_target(target_ip: str) -> Optional[str]:
    """
    Find the best network interface to reach the target IP.
    Prioritizes interfaces in the same subnet.
    
    Args:
        target_ip: Target IP address
    
    Returns:
        Interface name or None if not found
    """
    if not SCAPY_AVAILABLE:
        return None
    
    try:
        interfaces = get_if_list()
        print(f"[Interface Detection] Checking {len(interfaces)} interfaces for target {target_ip}...")
        
        # Parse target IP to get subnet
        target_parts = target_ip.split('.')
        if len(target_parts) == 4:
            target_subnet = '.'.join(target_parts[:3])  # First 3 octets
        else:
            target_subnet = None
        
        same_subnet_interfaces = []
        other_interfaces = []
        
        # Try to find interface that can reach the target
        for iface in interfaces:
            if iface.lower() in ['lo', 'loopback', 'nul', 'any']:
                continue
            
            try:
                addr = get_if_addr(iface)
                if addr and addr != '0.0.0.0':
                    print(f"[Interface Detection] Found interface: {iface} (IP: {addr})")
                    
                    # Check if in same subnet
                    if target_subnet and addr.startswith(target_subnet):
                        same_subnet_interfaces.append((iface, addr))
                        print(f"[Interface Detection] Interface {iface} is in same subnet as target!")
                    else:
                        other_interfaces.append((iface, addr))
                    
                    # Try to ping or check route to target
                    try:
                        # Use Windows route command to check if target is reachable
                        result = subprocess.run(
                            ["route", "print", target_ip],
                            capture_output=True,
                            text=True,
                            timeout=2
                        )
                        if result.returncode == 0 and iface in result.stdout:
                            print(f"[Interface Detection] Interface {iface} can reach {target_ip}")
                            return iface
                    except:
                        pass
            except:
                continue
        
        # Prioritize same-subnet interfaces
        if same_subnet_interfaces:
            iface, addr = same_subnet_interfaces[0]
            print(f"[Interface Detection] Using same-subnet interface: {iface} (IP: {addr})")
            return iface
        
        # Fallback to first valid interface
        if other_interfaces:
            iface, addr = other_interfaces[0]
            print(f"[Interface Detection] Using fallback interface: {iface} (IP: {addr})")
            return iface
        
        return None
    except Exception as e:
        print(f"[Interface Detection] Error: {e}")
        return None


def check_npcap_installed() -> bool:
    """Check if Npcap is installed and available."""
    if not SCAPY_AVAILABLE:
        return False
    
    try:
        # Try to get network interfaces - if this works, Npcap is likely installed
        interfaces = get_if_list()
        # Filter out loopback and invalid interfaces
        valid_interfaces = [iface for iface in interfaces if iface and iface.lower() not in ['lo', 'loopback', 'nul', 'any']]
        return len(valid_interfaces) > 0
    except Exception as e:
        # If we get an OSError about Npcap, it's not installed
        if "Npcap" in str(e) or "WinPcap" in str(e) or "No such device" in str(e):
            return False
        # Other errors might mean Npcap is installed but there's a different issue
        # Try to be more lenient - if we can import scapy, assume Npcap might be available
        try:
            interfaces = get_if_list()
            return len(interfaces) > 0
        except:
            return False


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


def capture_rtsp_traffic_windows(
    rtsp_url: str,
    output_dir: Path,
    duration: int = 30,
    interface: Optional[str] = None
) -> str:
    """
    Capture network traffic from an RTSP stream using Npcap (Windows).
    
    This works much better than WSL's tcpdump because it can see Windows application traffic!
    
    Args:
        rtsp_url: RTSP stream URL
        output_dir: Directory to save the PCAP file
        duration: Capture duration in seconds (default: 30)
        interface: Network interface to capture on (None = auto-detect)
    
    Returns:
        Path to the captured PCAP file (Windows path)
    
    Raises:
        ImportError: If scapy is not installed
        RuntimeError: If Npcap is not available or capture fails
    """
    if not SCAPY_AVAILABLE:
        raise ImportError(
            "scapy is not installed. Install it with:\n"
            "  pip install scapy\n"
            "And make sure Npcap is installed from https://npcap.com/"
        )
    
    if not check_npcap_installed():
        raise RuntimeError(
            "Npcap is not installed or not available.\n"
            "Please install Npcap from https://npcap.com/\n"
            "Make sure to install with 'WinPcap API-compatible Mode' enabled."
        )
    
    # Check admin privileges
    admin_status = is_admin()
    if not admin_status:
        print("[Npcap] WARNING: Not running as Administrator!")
        print("[Npcap] Npcap may not work without admin privileges.")
        print("[Npcap] SOLUTION: Run as Administrator or install Npcap in WinPcap compatibility mode")
    else:
        print("[Npcap] Running as Administrator")
    
    # Parse RTSP URL
    ip, port = parse_rtsp_url(rtsp_url)
    
    # Check if RTSP stream is active
    print(f"[Stream Check] Checking if RTSP stream is active: {rtsp_url}")
    stream_active = check_rtsp_stream_active(rtsp_url, timeout=5)
    if not stream_active:
        print(f"[Stream Check] WARNING: Cannot connect to {ip}:{port}")
        print(f"[Stream Check] Make sure:")
        print(f"[Stream Check]    1. The RTSP stream is active")
        print(f"[Stream Check]    2. VLC or another player can access the stream")
        print(f"[Stream Check]    3. Firewall is not blocking the connection")
        print(f"[Stream Check] Continuing anyway, but capture may fail...")
    else:
        print(f"[Stream Check] Stream is reachable at {ip}:{port}")
    
    # Create output filename
    timestamp = int(time.time())
    pcap_name = f"rtsp_capture_{ip}_{port}_{timestamp}.pcap"
    win_pcap_path = output_dir / pcap_name
    
    # Handle "any" or "auto-detect" - use None to let scapy capture on all interfaces
    if interface == "any" or interface == "auto-detect":
        print("[Npcap] Interface set to 'any' - will capture on all interfaces")
        interface = None
    
    # Auto-detect interface if not provided
    if interface is None:
        print(f"[Interface Detection] Auto-detecting best interface for target {ip}...")
        interface = find_interface_for_target(ip)
        
        if not interface:
            try:
                # Fallback: Get list of interfaces
                interfaces = get_if_list()
                print(f"[Npcap] Available interfaces: {interfaces[:5]}...")  # Show first 5
                
                # Filter out loopback and prefer Ethernet/WiFi
                for iface in interfaces:
                    iface_lower = iface.lower()
                    if iface_lower in ['lo', 'loopback', 'nul', 'any']:
                        continue
                    # Try to get IP address for this interface
                    try:
                        addr = get_if_addr(iface)
                        if addr and addr != '0.0.0.0':
                            print(f"[Npcap] Selected interface: {iface} (IP: {addr})")
                            interface = iface
                            break
                    except:
                        continue
                
                # Fallback to first non-loopback interface
                if not interface and interfaces:
                    for iface in interfaces:
                        if iface.lower() not in ['lo', 'loopback', 'nul', 'any']:
                            interface = iface
                            print(f"[Npcap] Using fallback interface: {interface}")
                            break
                
                if not interface:
                    print("[Npcap] WARNING: Could not auto-detect interface, will capture on ALL interfaces")
                    interface = None  # Let scapy auto-detect
            except Exception as e:
                print(f"[Npcap] WARNING: Could not auto-detect interface: {e}")
                interface = None
    
    # Build filter expression
    # RTSP uses port 554 for control, but video data is on other ports (RTP/UDP)
    # Capture ALL traffic to/from the camera IP to get complete picture
    filter_expr = f"host {ip}"
    print(f"[Npcap] Using broad filter: {filter_expr} (captures all traffic to/from {ip})")
    print(f"[Npcap] This will capture RTSP control (port {port}) + RTP video streams (other ports)")
    
    print(f"[RTSP Capture (Windows/Npcap)] Starting capture for {duration}s...")
    print(f"  URL: {rtsp_url}")
    print(f"  Target: {ip}:{port}")
    print(f"  Interface: {interface or 'auto-detect'}")
    print(f"  Output: {win_pcap_path}")
    
    try:
        # Capture packets using scapy
        # Note: On Windows, you may need admin privileges or Npcap in WinPcap mode
        print(f"[Npcap] Starting capture...")
        print(f"[Npcap] Filter: {filter_expr}")
        print(f"[Npcap] Interface: {interface or 'auto-detect (all interfaces)'}")
        print(f"[Npcap] Duration: {duration}s")
        print(f"[Npcap] Target: {ip}:{port}")
        print(f"[Npcap] Make sure VLC is PLAYING the stream RIGHT NOW!")
        
        # If interface was "any" or "auto-detect", use None to capture on ALL interfaces
        # Also use None if we couldn't find a good interface
        capture_interface = None if (interface is None or interface == "any" or interface == "auto-detect") else interface
        
        # Use the detected interface - don't restrict by subnet
        # The interface detection should have found the right one
        # Restricting by subnet can cause issues when target is in different subnet
        
        # Pre-capture test: Verify Npcap can capture ANY traffic
        print(f"[Npcap] Pre-capture test: Verifying Npcap can capture traffic...")
        try:
            test_start = time.time()
            test_packets = sniff(
                iface=capture_interface,
                timeout=3,  # 3 second test
                store=True
            )
            test_elapsed = time.time() - test_start
            print(f"[Npcap] Pre-test complete: {len(test_packets)} packets in {test_elapsed:.2f}s")
            
            if len(test_packets) == 0 and not admin_status:
                raise RuntimeError(
                    f"ERROR: NPCAP CAPTURED NO TRAFFIC IN PRE-TEST!\n\n"
                    f"This usually means:\n"
                    f"1. NOT RUNNING AS ADMINISTRATOR\n"
                    f"   SOLUTION: Right-click Python/your app -> 'Run as Administrator'\n\n"
                    f"2. NPCAP NOT IN WINPCAP MODE\n"
                    f"   SOLUTION: Reinstall Npcap with 'WinPcap API-compatible Mode' enabled\n\n"
                    f"3. WRONG INTERFACE\n"
                    f"   Current interface: {capture_interface or 'ALL'}\n"
                    f"   Try specifying a different interface manually\n\n"
                    f"4. NO NETWORK TRAFFIC\n"
                    f"   Make sure you have active network connections"
                )
            elif len(test_packets) == 0:
                print(f"[Npcap] WARNING: Pre-test captured 0 packets - this may indicate an issue")
            else:
                print(f"[Npcap] Pre-test successful - Npcap is working!")
        except PermissionError:
            raise RuntimeError(
                "ERROR: PERMISSION DENIED IN PRE-TEST!\n\n"
                "Npcap requires administrator privileges.\n\n"
                "SOLUTION:\n"
                "1. Run as Administrator:\n"
                "   - Right-click Python/your app\n"
                "   - Select 'Run as Administrator'\n\n"
                "2. OR install Npcap in WinPcap compatibility mode:\n"
                "   - Reinstall Npcap from https://npcap.com/\n"
                "   - Check 'WinPcap API-compatible Mode' during install"
            )
        except Exception as e:
            if "Permission" in str(e) or "permission" in str(e).lower():
                raise RuntimeError(
                    f"ERROR: PERMISSION ERROR IN PRE-TEST: {e}\n\n"
                    "Run as Administrator or install Npcap in WinPcap compatibility mode!"
                )
            print(f"[Npcap] WARNING: Pre-test error (continuing anyway): {e}")
        
        # Try capturing - if no packets, try without filter to see if ANY traffic is captured
        print(f"[Npcap] Starting main capture with filter: {filter_expr}")
        print(f"[Npcap] Using interface: {capture_interface or 'ALL INTERFACES'}")
        print(f"[Npcap] Duration: {duration} seconds - Starting NOW...")
        print(f"[Npcap] Make sure VLC is PLAYING the stream RIGHT NOW!")
        start_time = time.time()
        
        try:
            packets = sniff(
                iface=capture_interface,
                filter=filter_expr,
                timeout=duration,
                store=True
            )
        except PermissionError:
            raise RuntimeError(
                "ERROR: PERMISSION DENIED DURING CAPTURE!\n\n"
                "Npcap requires administrator privileges.\n\n"
                "SOLUTION:\n"
                "1. Run as Administrator:\n"
                "   - Right-click Python/your app\n"
                "   - Select 'Run as Administrator'\n\n"
                "2. OR install Npcap in WinPcap compatibility mode:\n"
                "   - Reinstall Npcap from https://npcap.com/\n"
                "   - Check 'WinPcap API-compatible Mode' during install"
            )
        
        elapsed = time.time() - start_time
        print(f"[Npcap] Capture complete. Duration: {elapsed:.2f}s, Packets captured: {len(packets)}")
        
        # If no packets with filter, try without filter to debug
        if len(packets) == 0:
            print(f"[Npcap] WARNING: No packets with filter. Testing without filter (capturing ANY traffic)...")
            print(f"[Npcap] This will help us see if Npcap is working at all...")
            
            # Try without specifying interface (capture on all)
            print(f"[Npcap] Trying to capture on ALL interfaces (no interface specified)...")
            try:
                print(f"[Npcap] Test capture starting (all interfaces, no filter, 10s)...")
                test_start = time.time()
                test_packets = sniff(
                    timeout=10,  # 10 seconds for testing (longer to ensure we catch traffic)
                    store=True
                )
                test_elapsed = time.time() - test_start
                print(f"[Npcap] Test capture complete (all interfaces, no filter, {test_elapsed:.2f}s): {len(test_packets)} packets")
                if len(test_packets) > 0:
                    print(f"[Npcap] Npcap IS working! But no traffic matches filter '{filter_expr}'")
                    print(f"[Npcap] This means:")
                    print(f"[Npcap]    - Either the RTSP stream isn't active")
                    print(f"[Npcap]    - Or traffic is going through a different interface")
                    print(f"[Npcap]    - Or the IP/port is different")
                    print(f"[Npcap] SOLUTION: Capture on ALL interfaces without filter")
                    print(f"[Npcap] Attempting capture on ALL interfaces without filter...")
                    
                    # Capture on all interfaces without filter, then we'll filter in post-processing
                    print(f"[Npcap] Starting full capture on ALL interfaces (no filter, {duration}s)...")
                    print(f"[Npcap] Make sure VLC is PLAYING the stream NOW!")
                    all_start = time.time()
                    all_packets = sniff(
                        timeout=duration,
                        store=True
                    )
                    all_elapsed = time.time() - all_start
                    print(f"[Npcap] Full capture complete. Duration: {all_elapsed:.2f}s, Captured {len(all_packets)} total packets (all traffic)")
                    
                    # Filter packets manually - capture ALL traffic to/from camera IP
                    # This includes RTSP control (port 554) + RTP video streams (other ports)
                    from scapy.all import IP, TCP, UDP
                    filtered_packets = []
                    for pkt in all_packets:
                        if IP in pkt:
                            ip_layer = pkt[IP]
                            # Capture ALL traffic to/from camera IP (not just port 554)
                            # This gets RTSP control + RTP video streams
                            if ip_layer.src == ip or ip_layer.dst == ip:
                                filtered_packets.append(pkt)
                    
                    print(f"[Npcap] After filtering: {len(filtered_packets)} packets match {ip} (ALL ports)")
                    
                    if len(filtered_packets) > 0:
                        packets = filtered_packets
                        print(f"[Npcap] SUCCESS! Found {len(packets)} packets to/from {ip}!")
                        print(f"[Npcap] This includes ALL traffic: RTSP, RTP, HTTP, DNS, etc.")
                    else:
                        # Show what IPs/ports we're actually seeing
                        seen_ips = set()
                        seen_ports = set()
                        for pkt in all_packets[:100]:  # Check first 100 packets
                            if IP in pkt:
                                ip_layer = pkt[IP]
                                seen_ips.add(ip_layer.src)
                                seen_ips.add(ip_layer.dst)
                                if TCP in pkt:
                                    seen_ports.add(pkt[TCP].sport)
                                    seen_ports.add(pkt[TCP].dport)
                                elif UDP in pkt:
                                    seen_ports.add(pkt[UDP].sport)
                                    seen_ports.add(pkt[UDP].dport)
                        
                        raise RuntimeError(
                            f"ERROR: NO PACKETS TO {ip}!\n\n"
                            f"Captured {len(all_packets)} total packets, but none to/from {ip}\n\n"
                            f"IPs seen in traffic: {', '.join(list(seen_ips)[:10])}\n"
                            f"Ports seen in traffic: {', '.join(map(str, list(seen_ports)[:20]))}\n\n"
                            f"SOLUTIONS:\n"
                            f"1. Make sure VLC is ACTUALLY PLAYING the stream (video showing)\n"
                            f"2. Check if the camera IP is correct\n"
                            f"3. The camera might be using a different IP\n"
                            f"4. Try accessing the stream in VLC first to verify it works"
                        )
                else:
                    # Try with the specific interface
                    print(f"[Npcap] No packets on all interfaces. Trying specific interface: {interface}")
                    print(f"[Npcap] Test capture starting (interface {interface}, no filter, 10s)...")
                    test2_start = time.time()
                    test_packets2 = sniff(
                        iface=interface,
                        timeout=10,  # 10 seconds for testing
                        store=True
                    )
                    test2_elapsed = time.time() - test2_start
                    print(f"[Npcap] Test capture complete (interface {interface}, no filter, {test2_elapsed:.2f}s): {len(test_packets2)} packets")
                    if len(test_packets2) == 0:
                        raise RuntimeError(
                            f"ERROR: NPCAP CAPTURED NO TRAFFIC AT ALL!\n\n"
                            f"SOLUTION:\n"
                            f"1. Run as Administrator:\n"
                            f"   - Right-click Python/your app\n"
                            f"   - Select 'Run as Administrator'\n\n"
                            f"2. OR install Npcap in WinPcap compatibility mode:\n"
                            f"   - Reinstall Npcap from https://npcap.com/\n"
                            f"   - Check 'WinPcap API-compatible Mode' during install\n\n"
                            f"3. Check Npcap installation:\n"
                            f"   - Open Npcap installation folder\n"
                            f"   - Make sure npcap.sys is present\n\n"
                            f"Current interface: {interface}\n"
                            f"Try different interfaces or run as Administrator!"
                        )
            except PermissionError:
                raise RuntimeError(
                    "ERROR: PERMISSION DENIED!\n\n"
                    "Npcap requires administrator privileges.\n\n"
                    "SOLUTION:\n"
                    "1. Run as Administrator:\n"
                    "   - Right-click your Python script/application\n"
                    "   - Select 'Run as Administrator'\n\n"
                    "2. OR install Npcap in WinPcap compatibility mode:\n"
                    "   - Reinstall Npcap from https://npcap.com/\n"
                    "   - Check 'WinPcap API-compatible Mode' during installation\n"
                    "   - This allows non-admin capture"
                )
            except Exception as e:
                if "Permission" in str(e) or "permission" in str(e).lower():
                    raise RuntimeError(
                        f"ERROR: PERMISSION ERROR: {e}\n\n"
                        "Run as Administrator or install Npcap in WinPcap compatibility mode!"
                    )
                raise
        
        # Check if we captured any packets
        if len(packets) == 0:
            # Provide helpful troubleshooting
            available_ifaces = list_available_interfaces()
            raise RuntimeError(
                f"ERROR: No packets captured during {duration}s.\n\n"
                f"Possible issues:\n"
                f"  1. RTSP stream is not active - Make sure VLC is playing the stream!\n"
                f"  2. No traffic to/from {ip}:{port} during capture\n"
                f"  3. Wrong network interface selected\n"
                f"  4. Firewall blocking traffic\n\n"
                f"Available interfaces: {', '.join(available_ifaces[:5]) if available_ifaces else 'none detected'}\n\n"
                f"TROUBLESHOOTING:\n"
                f"  - Open VLC and play: {rtsp_url}\n"
                f"  - Make sure the stream is actually playing (not just connected)\n"
                f"  - Try capturing on a different interface\n"
                f"  - Check Windows Firewall settings"
            )
        
        # Save packets to PCAP file
        wrpcap(str(win_pcap_path), packets)
        
        file_size = win_pcap_path.stat().st_size
        print(f"[RTSP Capture] Captured {len(packets)} packets ({file_size} bytes) to {win_pcap_path}")
        
        return str(win_pcap_path)
        
    except PermissionError:
        raise RuntimeError(
            "Permission denied. Npcap requires administrator privileges.\n"
            "Please run the application as Administrator, or install Npcap with\n"
            "'WinPcap API-compatible Mode' enabled."
        )
    except Exception as e:
        raise RuntimeError(
            f"Failed to capture packets: {str(e)}\n"
            f"Make sure:\n"
            f"  1. Npcap is installed from https://npcap.com/\n"
            f"  2. You're running as Administrator (or Npcap is in WinPcap mode)\n"
            f"  3. The RTSP stream is active"
        )


def list_available_interfaces() -> list:
    """List available network interfaces."""
    if not SCAPY_AVAILABLE:
        return []
    
    try:
        interfaces = get_if_list()
        result = []
        for iface in interfaces:
            try:
                addr = get_if_addr(iface)
                result.append(f"{iface} ({addr})" if addr else iface)
            except:
                result.append(iface)
        return result
    except Exception:
        return []

