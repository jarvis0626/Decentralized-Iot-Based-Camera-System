# Edge Agent RTSP Recording

The edge agent can now record video directly from RTSP streams (CCTV cameras) and automatically submit metadata to the backend.

## Features

- **RTSP Stream Recording**: Records video from RTSP streams using FFmpeg
- **Automatic Segmentation**: Creates hourly video segments (configurable)
- **Metadata Extraction**: Automatically extracts metadata from filenames
- **Blockchain Submission**: Submits metadata with canonical hashing and ECDSA signatures
- **Queue Management**: Queues failed submissions for retry

## Prerequisites

1. **FFmpeg**: Must be installed and available in PATH
   - Download from: https://ffmpeg.org/download.html
   - Verify installation: `ffmpeg -version`

2. **Python Dependencies**:
   ```bash
   pip install cryptography requests
   ```

## Usage

### Command Line

```bash
python edge_agent.py \
  --rtsp-url "rtsp://username:password@ip:port/stream1" \
  --camera-id "CAM-001" \
  --watch-dir "./recorded_videos" \
  --backend-url "http://localhost:9090" \
  --edge-id "EDGE-001" \
  --segment-duration 3600
```

### Parameters

- `--rtsp-url`: RTSP stream URL (required for RTSP mode)
  - Format: `rtsp://username:password@ip:port/path`
  - Example: `rtsp://Garuda:12345678@10.92.247.53:554/stream1`
  
- `--camera-id`: Camera identifier (default: "CAM-001")
- `--watch-dir`: Directory to store recorded segments (default: `~/Documents/CCTV/recorded_videos`)
- `--backend-url`: Backend API URL (default: "http://localhost:9090")
- `--edge-id`: Edge agent identifier (default: "EDGE-001")
- `--segment-duration`: Segment duration in seconds (default: 3600 = 1 hour)

### Configuration File

Create a JSON config file:

```json
{
  "rtsp_url": "rtsp://Garuda:12345678@10.92.247.53:554/stream1",
  "camera_id": "CAM-001",
  "watch_directory": "./recorded_videos",
  "backend_url": "http://localhost:9090",
  "edge_id": "EDGE-001",
  "segment_duration": 3600,
  "retry_attempts": 3,
  "retry_delay": 5
}
```

Then run:
```bash
python edge_agent.py --config config.json
```

## How It Works

1. **RTSP Recording**: FFmpeg connects to the RTSP stream and records video segments
2. **File Watching**: The agent watches the output directory for new video files
3. **Metadata Extraction**: Extracts camera ID and timestamps from filenames
4. **Hash Computation**: Computes SHA-256 hash and Merkle root (for large files)
5. **Canonical JSON**: Creates canonical JSON representation of metadata
6. **ECDSA Signing**: Signs the metadata with the edge agent's private key
7. **Backend Submission**: Submits to `/api/edge/submit` endpoint
8. **Queue Management**: Failed submissions are queued for retry

## File Naming

Recorded files follow this format:
- `CAM-001_2024-01-15T00-00-00-000000.mp4`

The agent extracts:
- Camera ID: `CAM-001`
- Start time: `2024-01-15T00:00:00`
- End time: Computed from segment duration

## Output Directory Structure

```
recorded_videos/
  └── CAM-001/
      ├── CAM-001_2024-01-15T00-00-00-000000.mp4
      ├── CAM-001_2024-01-15T01-00-00-000001.mp4
      └── CAM-001_2024-01-15T02-00-00-000002.mp4
```

## Troubleshooting

### FFmpeg Not Found
```
Error: ffmpeg not found. Please install ffmpeg.
```
**Solution**: Install FFmpeg and ensure it's in your PATH.

### RTSP Connection Failed
```
Error: FFmpeg process exited with code 1
```
**Solutions**:
- Verify RTSP URL is correct
- Check network connectivity to camera
- Verify camera credentials
- Test RTSP URL in VLC player first

### Backend Connection Failed
```
Warning: All submission attempts failed, adding to queue
```
**Solutions**:
- Verify backend is running on `http://localhost:9090`
- Check network connectivity
- Review backend logs for errors

## Integration with Start Script

The `start_all_services.ps1` script automatically starts the edge agent with RTSP recording enabled:

```powershell
# RTSP URL is configured in the script
$rtspUrl = "rtsp://Garuda:12345678@10.92.247.53:554/stream1"
```

## Demo Mode

For testing without RTSP stream:
```bash
python edge_agent.py --demo
```

This submits sample metadata without requiring FFmpeg or RTSP connection.

