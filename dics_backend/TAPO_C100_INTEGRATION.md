# 📹 Tapo C100 Camera Integration Guide

## Overview
This guide explains how to add your **Tapo C100** camera to the network scan so it appears in the device list with full details.

---

## 🎯 Method 1: Network Scan with IP Address (Recommended)

### Step 1: Find Your Camera's IP Address

1. **Check your router's admin panel:**
   - Log into your router (usually `192.168.1.1` or `192.168.0.1`)
   - Look for "Connected Devices" or "DHCP Client List"
   - Find your Tapo C100 camera and note its IP address

2. **Or use the Tapo app:**
   - Open the Tapo app
   - Go to camera settings
   - Check network settings for the IP address

### Step 2: Scan the Camera IP

1. **Go to Network Scan page** in the frontend
2. **Select scan type:**
   - **Option A:** Use "Nmap Deep Scan" 
   - **Option B:** Use "Full Scan (Masscan + Nmap)" for comprehensive detection
3. **Enter the IP address:**
   ```
   192.168.0.10  (replace with your camera's IP)
   ```
4. **Click "Start Scan"**

### Step 3: Verify Detection

After scanning, the camera should appear in the results with:
- ✅ IP Address
- ✅ Open Ports (typically 80, 554 for RTSP, 443 for HTTPS)
- ✅ Vendor/Model detection
- ✅ Risk assessment

---

## 🔍 Method 2: Manual Device Addition via API

If the scan doesn't detect the camera automatically, you can add it manually:

### Using the Backend API:

```bash
POST /api/devices/scan?ip=192.168.0.10
```

This will trigger a deep scan of the specific IP address.

### Using ONVIF Discovery (if supported):

```bash
POST /api/devices/onvif/discover
```

Then probe the camera:
```bash
POST /api/devices/onvif/probe?xaddr=http://192.168.0.10/onvif/device_service&user=admin&pass=YOUR_PASSWORD
```

---

## 📋 Tapo C100 Camera Details

### Default Settings:
- **Default IP:** Usually assigned via DHCP
- **Default Ports:**
  - Port 80: HTTP web interface
  - Port 554: RTSP streaming
  - Port 443: HTTPS (if enabled)
  - Port 8000: Additional services

### RTSP Stream URL Format:
```
rtsp://admin:PASSWORD@192.168.0.10:554/stream1
```

Replace:
- `admin` with your camera username
- `PASSWORD` with your camera password
- `192.168.0.10` with your camera's IP address

---

## 🛠️ Troubleshooting

### Camera Not Detected?

1. **Check Network Connectivity:**
   ```bash
   ping 192.168.0.10
   ```

2. **Verify Ports are Open:**
   ```bash
   nmap -p 80,554,443 192.168.0.10
   ```

3. **Check Firewall:**
   - Ensure the camera isn't blocked by firewall rules
   - Some routers have device isolation enabled

4. **Try Different Scan Types:**
   - Start with "Nmap Deep Scan"
   - If that fails, try "Full Scan"
   - "Masscan Fast Host Discovery" is faster but less detailed

### Camera Detected but No Details?

1. **Run Deep Scan:**
   - Use "Full Scan" option for comprehensive analysis
   - This will scan all ports and services

2. **Check ONVIF Support:**
   - Tapo C100 may support ONVIF
   - Try ONVIF discovery endpoint

3. **Manual Port Scan:**
   - The backend will automatically scan common CCTV ports
   - If ports are non-standard, you may need to configure them

---

## 🎥 Using Camera for Continuous Monitoring

Once the camera is detected:

1. **Go to ML Threat Detection → Continuous Monitoring**
2. **Enter RTSP URL:**
   ```
   rtsp://admin:YOUR_PASSWORD@192.168.0.10:554/stream1
   ```
3. **Click "Start Monitoring"**
4. The system will:
   - Capture network traffic from the RTSP stream
   - Analyze packets using Zeek + ML + Suricata
   - Detect threats in real-time
   - Show alerts for C&C, DDoS, PortScan, and Malware

---

## 📝 Example Workflow

1. **Discover Camera:**
   ```
   Network Scan → Full Scan → 192.168.0.10 → Start Scan
   ```

2. **Verify Detection:**
   - Check "Devices" page
   - Camera should appear with IP, ports, and risk score

3. **Start Monitoring:**
   ```
   ML Threat Detection → Continuous Monitoring
   → rtsp://admin:pass@192.168.0.10:554/stream1
   → Start Monitoring
   ```

4. **View Analytics:**
   - Go to "AI Analytics" page
   - See real-time threat statistics
   - Monitor threat counts and flow analysis

---

## 🔐 Security Notes

- **Change Default Passwords:** Always change default camera passwords
- **Use Strong Passwords:** Use complex passwords for camera access
- **Network Isolation:** Consider placing cameras on a separate VLAN
- **Regular Updates:** Keep camera firmware updated

---

## 📞 Additional Resources

- **Tapo Support:** Check Tapo documentation for camera-specific settings
- **RTSP Configuration:** Verify RTSP is enabled in camera settings
- **Network Configuration:** Ensure camera is on the same network as the scanning system

---

**Need Help?** If the camera still doesn't appear after scanning, check:
1. Camera is powered on and connected to network
2. IP address is correct
3. Firewall isn't blocking the scan
4. Camera supports the protocols being scanned (HTTP, RTSP, ONVIF)

