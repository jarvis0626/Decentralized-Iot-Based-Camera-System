#!/usr/bin/env python3
"""
Edge Agent for CCTV Metadata Submission

Watches CCTV SD card directory, computes metadata hashes, signs with ECDSA,
and submits to backend endpoint POST /api/edge/submit.

Supports:
- File watching (inotify on Linux, polling fallback)
- Canonical JSON hashing (matches backend exactly)
- ECDSA signature generation
- Offline queueing and retries
- Local log retention
"""

import os
import sys
import json
import time
import hashlib
import logging
import argparse
import requests
import subprocess
import threading
from datetime import datetime, timedelta
from pathlib import Path
from typing import Dict, Optional, List
from dataclasses import dataclass, asdict
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.backends import default_backend

# Configuration
# Default watch directory - use Windows path on Windows, Linux path on Linux
# Can be overridden via --watch-dir argument or config file
import platform
if platform.system() == "Windows":
    DEFAULT_WATCH_DIR = os.path.join(os.path.expanduser("~"), "Documents", "CCTV", "recorded_videos")
else:
    DEFAULT_WATCH_DIR = "/mnt/sdcard/cameras"

DEFAULT_CONFIG = {
    "watch_directory": DEFAULT_WATCH_DIR,
    "backend_url": "http://localhost:9090",
    "edge_id": "EDGE-001",
    "private_key_path": "./edge_private_key.pem",
    "public_key_id": "edge-001-pub",
    "retry_attempts": 3,
    "retry_delay": 5,
    "log_file": "./edge_agent.log",
    "queue_file": "./edge_queue.json",
    "chunk_size_mb": 4,  # For Merkle root computation
    "metadata_version": "1.0",
    "create_watch_dir": True,  # Create directory if it doesn't exist
    "rtsp_url": None,  # RTSP stream URL (e.g., rtsp://user:pass@ip:port/stream1)
    "camera_id": "CAM-001",  # Camera ID for RTSP recording
    "segment_duration": 10,  # Segment duration in seconds (default: 1 hour)
    "rtsp_recording_enabled": False  # Enable RTSP recording mode
}

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s',
    handlers=[
        logging.FileHandler(DEFAULT_CONFIG["log_file"]),
        logging.StreamHandler()
    ]
)
logger = logging.getLogger(__name__)


@dataclass
class FileMetadata:
    """Metadata for a video file."""
    camera_id: str
    dvr_id: str
    segment_start: str  # ISO8601
    segment_end: str    # ISO8601
    file_size_bytes: int
    file_name: str
    filesystem_mod_time: str
    metadata_version: str
    video_checksum: Optional[str] = None
    merkle_root: Optional[str] = None


class CanonicalJson:
    """Canonical JSON implementation matching backend exactly."""
    
    @staticmethod
    def to_canonical_json(value):
        """
        Convert value to canonical JSON string.
        Matches backend CanonicalJsonUtil exactly.
        """
        if value is None:
            return "null"
        
        if isinstance(value, str):
            return json.dumps(value)
        
        if isinstance(value, (int, float, bool)):
            return json.dumps(value)
        
        if isinstance(value, list):
            canonical_elements = [json.loads(CanonicalJson.to_canonical_json(item)) 
                                 for item in value]
            return json.dumps(canonical_elements)
        
        if isinstance(value, dict):
            sorted_keys = sorted(value.keys())  # Lexicographic sort
            sorted_obj = {}
            for key in sorted_keys:
                canonical_value = CanonicalJson.to_canonical_json(value[key])
                sorted_obj[key] = json.loads(canonical_value)
            return json.dumps(sorted_obj)
        
        return json.dumps(value)
    
    @staticmethod
    def sha256_hex(input_str: str) -> str:
        """Compute SHA-256 hash, return lowercase hex."""
        return hashlib.sha256(input_str.encode('utf-8')).hexdigest()
    
    @staticmethod
    def compute_canonical_hash(data) -> str:
        """Compute canonical hash (canonical JSON + SHA-256)."""
        canonical_json = CanonicalJson.to_canonical_json(data)
        return CanonicalJson.sha256_hex(canonical_json)


class EdgeAgent:
    """Main edge agent class."""
    
    def __init__(self, config: Dict):
        self.config = config
        self.private_key = self._load_private_key()
        self.queue: List[Dict] = self._load_queue()
        self.watched_files = set()
        self.rtsp_process: Optional[subprocess.Popen] = None
        self.recording_thread: Optional[threading.Thread] = None
        
    def _load_private_key(self) -> Optional[ec.EllipticCurvePrivateKey]:
        """Load ECDSA private key from file."""
        key_path = Path(self.config["private_key_path"])
        if not key_path.exists():
            logger.warning(f"Private key not found at {key_path}, generating new key...")
            return self._generate_private_key(key_path)
        
        try:
            with open(key_path, 'rb') as f:
                private_key = serialization.load_pem_private_key(
                    f.read(),
                    password=None,
                    backend=default_backend()
                )
            logger.info("Loaded private key")
            return private_key
        except Exception as e:
            logger.error(f"Failed to load private key: {e}")
            return None
    
    def _generate_private_key(self, key_path: Path) -> ec.EllipticCurvePrivateKey:
        """Generate new ECDSA private key."""
        private_key = ec.generate_private_key(ec.SECP256R1(), default_backend())
        
        # Save private key
        pem = private_key.private_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PrivateFormat.PKCS8,
            encryption_algorithm=serialization.NoEncryption()
        )
        key_path.parent.mkdir(parents=True, exist_ok=True)
        with open(key_path, 'wb') as f:
            f.write(pem)
        
        logger.info(f"Generated and saved new private key to {key_path}")
        return private_key
    
    def _load_queue(self) -> List[Dict]:
        """Load submission queue from file."""
        queue_path = Path(self.config["queue_file"])
        if not queue_path.exists():
            return []
        
        try:
            with open(queue_path, 'r') as f:
                return json.load(f)
        except Exception as e:
            logger.error(f"Failed to load queue: {e}")
            return []
    
    def _save_queue(self):
        """Save submission queue to file."""
        queue_path = Path(self.config["queue_file"])
        try:
            with open(queue_path, 'w') as f:
                json.dump(self.queue, f, indent=2)
        except Exception as e:
            logger.error(f"Failed to save queue: {e}")
    
    def _compute_file_hash(self, file_path: Path) -> str:
        """Compute SHA-256 hash of file."""
        sha256 = hashlib.sha256()
        with open(file_path, 'rb') as f:
            for chunk in iter(lambda: f.read(4096), b''):
                sha256.update(chunk)
        return sha256.hexdigest()
    
    def _compute_merkle_root(self, file_path: Path) -> str:
        """
        Compute Merkle root for large files (>1GB).
        Uses 4MB chunks as specified.
        """
        chunk_size = self.config["chunk_size_mb"] * 1024 * 1024
        file_size = file_path.stat().st_size
        
        if file_size <= chunk_size:
            # Small file, just return full hash
            return self._compute_file_hash(file_path)
        
        # Large file: compute Merkle root
        hashes = []
        with open(file_path, 'rb') as f:
            while True:
                chunk = f.read(chunk_size)
                if not chunk:
                    break
                hashes.append(hashlib.sha256(chunk).hexdigest())
        
        # Build Merkle tree
        while len(hashes) > 1:
            next_level = []
            for i in range(0, len(hashes), 2):
                if i + 1 < len(hashes):
                    combined = hashes[i] + hashes[i + 1]
                else:
                    combined = hashes[i] + hashes[i]
                next_level.append(hashlib.sha256(combined.encode()).hexdigest())
            hashes = next_level
        
        return hashes[0]
    
    def _extract_metadata_from_filename(self, file_path: Path) -> Optional[FileMetadata]:
        """
        Extract metadata from filename.
        Supports multiple formats:
        1. CAM-001_2024-01-15T00-00-00_2024-01-15T12-00-00.mp4 (two timestamps)
        2. CAM-001_2024-01-15T00-00-00.mp4 (single timestamp - compute end from segment duration)
        3. CAM-001_000.mp4 (FFmpeg segment format - use file creation time as timestamp)
        """
        filename = file_path.stem
        parts = filename.split('_')
        
        if len(parts) < 2:
            logger.warning(f"Cannot parse filename: {filename}")
            return None
        
        try:
            camera_id = parts[0]
            dvr_id = parts[0]  # Default to camera_id if not specified
            
            file_stat = file_path.stat()
            
            # Check if filename is just segment number (e.g., CAM-001_000.mp4)
            if len(parts) == 2 and parts[1].isdigit():
                # Format 3: FFmpeg segment number only - use file creation time
                # Use file creation time (or modification time if creation not available)
                try:
                    # Try to get creation time (Windows)
                    if hasattr(file_stat, 'st_birthtime'):
                        creation_time = datetime.fromtimestamp(file_stat.st_birthtime)
                    else:
                        # Fallback to modification time minus segment duration
                        creation_time = datetime.fromtimestamp(file_stat.st_mtime)
                        segment_duration = self.config.get("segment_duration", 10)
                        creation_time = creation_time - timedelta(seconds=segment_duration)
                    
                    segment_start = creation_time.isoformat().replace('+00:00', 'Z')
                    if not segment_start.endswith('Z'):
                        segment_start += 'Z'
                    
                    # Compute end time from segment duration
                    segment_duration = self.config.get("segment_duration", 10)
                    end_dt = creation_time + timedelta(seconds=segment_duration)
                    segment_end = end_dt.isoformat().replace('+00:00', 'Z')
                    if not segment_end.endswith('Z'):
                        segment_end += 'Z'
                    
                    logger.debug(f"Extracted timestamp from file metadata: {segment_start} to {segment_end}")
                    
                except Exception as e:
                    logger.warning(f"Failed to extract timestamp from file metadata: {e}, using current time")
                    # Fallback: use current time
                    now = datetime.utcnow()
                    segment_start = now.isoformat() + 'Z'
                    segment_duration = self.config.get("segment_duration", 10)
                    segment_end = (now + timedelta(seconds=segment_duration)).isoformat() + 'Z'
            else:
                # Format 1 or 2: Filename contains timestamp(s)
                timestamp_str = parts[1]
                
                # Parse timestamp (may have FFmpeg segment index suffix like -000 or -000000)
                if 'T' in timestamp_str:
                    date_part, time_and_index = timestamp_str.split('T', 1)
                    # Remove segment index if present (e.g., "2024-01-15T00-00-00-000" -> "2024-01-15T00-00-00")
                    if '-' in time_and_index:
                        time_parts = time_and_index.rsplit('-', 1)
                        if len(time_parts) == 2 and time_parts[1].isdigit() and len(time_parts[1]) in [3, 6]:
                            time_part = time_parts[0]  # Remove index
                        else:
                            time_part = time_and_index
                    else:
                        time_part = time_and_index
                    # Replace - with : in time part
                    time_part = time_part.replace('-', ':')
                    segment_start = f"{date_part}T{time_part}"
                else:
                    segment_start = timestamp_str.replace('-', ':')
                
                if len(parts) >= 3:
                    # Format 1: Two timestamps provided
                    timestamp_str2 = parts[2]
                    if 'T' in timestamp_str2:
                        date_part2, time_and_index2 = timestamp_str2.split('T', 1)
                        if '-' in time_and_index2:
                            time_parts2 = time_and_index2.rsplit('-', 1)
                            if len(time_parts2) == 2 and time_parts2[1].isdigit():
                                time_part2 = time_parts2[0]
                            else:
                                time_part2 = time_and_index2
                        else:
                            time_part2 = time_and_index2
                        time_part2 = time_part2.replace('-', ':')
                        segment_end = f"{date_part2}T{time_part2}"
                    else:
                        segment_end = timestamp_str2.replace('-', ':')
                else:
                    # Format 2: Single timestamp - compute end from segment duration
                    try:
                        # Ensure proper ISO8601 format
                        if not segment_start.endswith('Z') and '+' not in segment_start:
                            segment_start = segment_start + 'Z'
                        start_dt = datetime.fromisoformat(segment_start.replace('Z', '+00:00'))
                        segment_duration = self.config.get("segment_duration", 10)
                        end_dt = start_dt + timedelta(seconds=segment_duration)
                        segment_end = end_dt.isoformat().replace('+00:00', 'Z')
                    except Exception as e:
                        logger.warning(f"Failed to compute segment_end from duration: {e}")
                        # Fallback: use file modification time
                        segment_end = datetime.fromtimestamp(file_stat.st_mtime).isoformat()
            
            return FileMetadata(
                camera_id=camera_id,
                dvr_id=dvr_id,
                segment_start=segment_start,
                segment_end=segment_end,
                file_size_bytes=file_stat.st_size,
                file_name=file_path.name,
                filesystem_mod_time=datetime.fromtimestamp(file_stat.st_mtime).isoformat(),
                metadata_version=self.config["metadata_version"]
            )
        except Exception as e:
            logger.error(f"Failed to extract metadata: {e}")
            return None
    
    def _sign_data(self, data: str) -> str:
        """Sign data with ECDSA private key, return base64-encoded signature."""
        if not self.private_key:
            logger.error("Private key not available")
            return ""
        
        try:
            signature = self.private_key.sign(
                data.encode('utf-8'),
                ec.ECDSA(hashes.SHA256())
            )
            import base64
            return base64.b64encode(signature).decode('utf-8')
        except Exception as e:
            logger.error(f"Failed to sign data: {e}")
            return ""
    
    def _submit_to_backend(self, metadata: FileMetadata, file_path: Path) -> bool:
        """Submit metadata to backend."""
        logger.info(f"Submitting metadata for {file_path.name} to backend...")
        
        # Compute checksums
        logger.debug("Computing file hash...")
        full_hash = self._compute_file_hash(file_path)
        merkle_root = self._compute_merkle_root(file_path) if file_path.stat().st_size > 1024 * 1024 * 1024 else full_hash
        logger.debug(f"File hash: {full_hash[:16]}...")
        
        # Build metadata dict
        metadata_dict = {
            "camera_id": metadata.camera_id,
            "dvr_id": metadata.dvr_id,
            "segment_start": metadata.segment_start,
            "segment_end": metadata.segment_end,
            "duration_seconds": self._compute_duration(metadata.segment_start, metadata.segment_end),
            "file_size_bytes": metadata.file_size_bytes,
            "file_name": metadata.file_name,
            "filesystem_mod_time": metadata.filesystem_mod_time,
            "metadata_version": metadata.metadata_version,
            "video_checksum": full_hash
        }
        
        logger.debug(f"Metadata: camera={metadata.camera_id}, start={metadata.segment_start}, end={metadata.segment_end}")
        
        # Compute canonical hash
        canonical_hash = CanonicalJson.compute_canonical_hash(metadata_dict)
        logger.debug(f"Canonical hash: {canonical_hash[:16]}...")
        
        # Get canonical JSON for signing
        canonical_json = CanonicalJson.to_canonical_json(metadata_dict)
        
        # Sign metadata hash
        signature = self._sign_data(canonical_json)
        
        if not signature:
            logger.error("Failed to generate signature")
            return False
        
        # Build submission payload
        payload = {
            "edge_id": self.config["edge_id"],
            "public_key_id": self.config["public_key_id"],
            "metadata": metadata_dict,
            "metadata_hash": canonical_hash,
            "signature": signature,
            "file_checksums": {
                "full_sha256": full_hash,
                "merkle_root": merkle_root
            },
            "timestamp": datetime.utcnow().isoformat() + "Z"
        }
        
        # Submit to backend
        backend_url = f"{self.config['backend_url']}/api/edge/submit"
        logger.info(f"Submitting to {backend_url}...")
        
        for attempt in range(self.config["retry_attempts"]):
            try:
                response = requests.post(
                    backend_url,
                    json=payload,
                    timeout=30,
                    verify=False  # Disable TLS verification for local development
                )
                
                if response.status_code == 200:
                    result = response.json()
                    tx_id = result.get('tx_id', 'N/A')
                    logger.info(f"Successfully submitted metadata! Transaction ID: {tx_id}")
                    return True
                else:
                    logger.warning(f"Backend returned {response.status_code}: {response.text}")
                    
            except requests.exceptions.RequestException as e:
                logger.warning(f"Submission attempt {attempt + 1} failed: {e}")
                if attempt < self.config["retry_attempts"] - 1:
                    time.sleep(self.config["retry_delay"])
        
        # If all attempts failed, add to queue
        logger.warning("All submission attempts failed, adding to queue")
        self.queue.append(payload)
        self._save_queue()
        return False
    
    def _compute_duration(self, start: str, end: str) -> int:
        """Compute duration in seconds from ISO8601 timestamps."""
        try:
            start_dt = datetime.fromisoformat(start.replace('Z', '+00:00'))
            end_dt = datetime.fromisoformat(end.replace('Z', '+00:00'))
            return int((end_dt - start_dt).total_seconds())
        except Exception as e:
            logger.error(f"Failed to compute duration: {e}")
            return 0
    
    def process_file(self, file_path: Path):
        """Process a single file."""
        if file_path in self.watched_files:
            return
        
        logger.info(f"Processing file: {file_path}")
        self.watched_files.add(file_path)
        
        # Extract metadata
        metadata = self._extract_metadata_from_filename(file_path)
        if not metadata:
            return
        
        # Submit to backend
        success = self._submit_to_backend(metadata, file_path)
        if success:
            logger.info(f"Successfully processed: {file_path.name}")
        else:
            logger.warning(f"Failed to process: {file_path.name}")
    
    def process_queue(self):
        """Process queued submissions."""
        if not self.queue:
            return
        
        logger.info(f"Processing {len(self.queue)} queued submissions")
        remaining = []
        
        for payload in self.queue:
            backend_url = f"{self.config['backend_url']}/api/edge/submit"
            try:
                response = requests.post(backend_url, json=payload, timeout=30, verify=True)
                if response.status_code == 200:
                    logger.info(f"Successfully submitted queued item")
                else:
                    remaining.append(payload)
            except Exception as e:
                logger.warning(f"Failed to submit queued item: {e}")
                remaining.append(payload)
        
        self.queue = remaining
        self._save_queue()
    
    def check_ffmpeg(self) -> bool:
        """Check if ffmpeg is available."""
        try:
            result = subprocess.run(
                ["ffmpeg", "-version"],
                capture_output=True,
                timeout=5
            )
            return result.returncode == 0
        except (FileNotFoundError, subprocess.TimeoutExpired):
            return False
    
    def start_rtsp_recording(self):
        """Start recording from RTSP stream using FFmpeg."""
        rtsp_url = self.config.get("rtsp_url")
        if not rtsp_url:
            logger.error("RTSP URL not configured")
            return False
        
        if not self.check_ffmpeg():
            logger.error("ffmpeg not found. Please install ffmpeg.")
            logger.error("Download from: https://ffmpeg.org/download.html")
            return False
        
        camera_id = self.config.get("camera_id", "CAM-001")
        segment_duration = self.config.get("segment_duration", 10)
        watch_path = Path(self.config["watch_directory"])
        
        # Create camera-specific directory
        camera_dir = watch_path / camera_id
        camera_dir.mkdir(parents=True, exist_ok=True)
        
        # Generate output filename pattern
        # FFmpeg segment format: Use segment number only, we'll add timestamp from file metadata
        # Pattern: CAM-001_%03d.mp4 (segment number: 000, 001, 002, etc.)
        # We'll extract timestamp from file creation time or use current time
        output_pattern = str(camera_dir / f"{camera_id}_%03d.mp4")
        
        # FFmpeg command for RTSP recording with segmenting
        # Note: Using re-encoding for MP4 segments as -c copy may not work reliably with segment muxer
        # Using h264 codec for video and aac for audio (if present)
        # Key parameters for proper segmenting:
        # - force_key_frames: Force keyframes at segment boundaries (critical for segmenting)
        # - segment_time: Duration of each segment
        # - segment_wrap: Wrap around segment numbers (0-999)
        cmd = [
            "ffmpeg",
            "-rtsp_transport", "tcp",  # Use TCP (more reliable)
            "-i", rtsp_url,            # Input RTSP URL
            "-c:v", "libx264",         # Re-encode video with H.264
            "-preset", "ultrafast",    # Fast encoding (lower quality but faster)
            "-crf", "23",              # Quality setting (lower = better quality)
            "-g", str(int(segment_duration * 15)),  # GOP size (keyframe interval) - assume ~15fps, keyframe every segment
            "-keyint_min", str(int(segment_duration * 15)),  # Minimum keyframe interval
            "-force_key_frames", f"expr:gte(t,n_forced*{segment_duration})",  # Force keyframes at segment time boundaries
            "-c:a", "aac",             # Re-encode audio with AAC (if audio stream exists)
            "-b:a", "128k",            # Audio bitrate
            "-f", "segment",           # Segment output
            "-segment_time", str(segment_duration),  # Segment duration in seconds
            "-segment_format", "mp4",   # Output format
            "-reset_timestamps", "1",   # Reset timestamps for each segment
            "-avoid_negative_ts", "make_zero",  # Handle timestamp issues
            "-segment_list_type", "flat",  # Create flat segment list
            "-segment_wrap", "1000",    # Wrap segment numbers after 1000
            "-movflags", "+faststart",  # Enable fast start for web playback
            "-y",                       # Overwrite output files
            output_pattern
        ]
        
        logger.info(f"FFmpeg command: {' '.join(cmd)}")
        logger.info(f"Output pattern: {output_pattern} (timestamps will be extracted from file metadata)")
        
        logger.info(f"Starting RTSP recording for {camera_id} from {rtsp_url}")
        logger.info(f"Output directory: {camera_dir}")
        logger.info(f"Segment duration: {segment_duration} seconds")
        
        try:
            # Start ffmpeg process with real-time stderr logging
            self.rtsp_process = subprocess.Popen(
                cmd,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                bufsize=1  # Line buffered
            )
            
            logger.info(f"RTSP recording started (PID: {self.rtsp_process.pid})")
            
            # Monitor process and log FFmpeg output in real-time
            def monitor_rtsp():
                import select
                import sys
                last_file_check = 0
                
                # Read stderr in real-time to see FFmpeg output
                while self.rtsp_process and self.rtsp_process.poll() is None:
                    # Try to read stderr (non-blocking)
                    if self.rtsp_process.stderr:
                        try:
                            # On Windows, we can't use select, so read line by line
                            line = self.rtsp_process.stderr.readline()
                            if line:
                                line = line.strip()
                                # Log important FFmpeg messages
                                if any(keyword in line.lower() for keyword in ['error', 'failed', 'cannot', 'unable', 'time=', 'stream']):
                                    logger.info(f"[FFmpeg] {line}")
                        except Exception:
                            pass
                    
                    # Periodically check if files are being created and have content
                    current_time = time.time()
                    if current_time - last_file_check > 15:  # Every 15 seconds
                        if camera_dir.exists():
                            files = list(camera_dir.glob("*.mp4"))
                            if files:
                                # Check file sizes
                                file_sizes = [(f.name, f.stat().st_size) for f in files]
                                logger.info(f"[FFmpeg Monitor] {len(files)} file(s) found in output directory")
                                for name, size in file_sizes:
                                    if size == 0:
                                        logger.warning(f"[FFmpeg Monitor] File {name} is 0 bytes - FFmpeg may not be writing data")
                                    else:
                                        logger.info(f"[FFmpeg Monitor] File {name}: {size} bytes")
                            else:
                                logger.warning(f"[FFmpeg Monitor] No files created yet in {camera_dir}")
                        last_file_check = current_time
                    
                    time.sleep(1)
                
                # Process exited, read remaining stderr
                if self.rtsp_process:
                    return_code = self.rtsp_process.returncode
                    if return_code != 0:
                        try:
                            stderr = self.rtsp_process.stderr.read() if self.rtsp_process.stderr else ""
                            logger.error(f"FFmpeg process exited with code {return_code}")
                            if stderr:
                                logger.error(f"FFmpeg error output:\n{stderr}")
                        except Exception as e:
                            logger.error(f"Failed to read FFmpeg stderr: {e}")
                    else:
                        logger.info("FFmpeg process exited normally")
            
            self.recording_thread = threading.Thread(target=monitor_rtsp, daemon=True)
            self.recording_thread.start()
            
            # Give FFmpeg a moment to start and check for immediate errors
            time.sleep(3)
            if self.rtsp_process.poll() is not None:
                # Process exited immediately (error)
                try:
                    stderr = self.rtsp_process.stderr.read() if self.rtsp_process.stderr else ""
                    logger.error(f"FFmpeg exited immediately with code {self.rtsp_process.returncode}")
                    if stderr:
                        logger.error(f"FFmpeg error output:\n{stderr}")
                    # Common errors
                    if "Connection refused" in stderr or "Unable to open" in stderr:
                        logger.error("RTSP connection failed. Check:")
                        logger.error("  1. RTSP URL is correct")
                        logger.error("  2. Camera is accessible on network")
                        logger.error("  3. Credentials are correct")
                        logger.error(f"  4. Test URL in VLC: {rtsp_url}")
                    elif "No such file or directory" in stderr:
                        logger.error(f"Output directory issue: {camera_dir}")
                except Exception as e:
                    logger.error(f"Failed to read FFmpeg error: {e}")
                return False
            else:
                logger.info("FFmpeg process is running. Waiting for first segment...")
                # Check if output directory exists and is writable
                if not camera_dir.exists():
                    logger.error(f"Output directory does not exist: {camera_dir}")
                elif not os.access(camera_dir, os.W_OK):
                    logger.error(f"Output directory is not writable: {camera_dir}")
                else:
                    logger.info(f"Output directory is ready: {camera_dir}")
            
            return True
            
        except Exception as e:
            logger.error(f"Failed to start RTSP recording: {e}")
            return False
    
    def stop_rtsp_recording(self):
        """Stop RTSP recording."""
        if self.rtsp_process:
            logger.info("Stopping RTSP recording...")
            self.rtsp_process.terminate()
            try:
                self.rtsp_process.wait(timeout=5)
            except subprocess.TimeoutExpired:
                self.rtsp_process.kill()
            self.rtsp_process = None
            logger.info("RTSP recording stopped")
    
    def watch_directory(self):
        """Watch directory for new files (polling mode for cross-platform)."""
        watch_path = Path(self.config["watch_directory"])
        
        if not watch_path.exists():
            if self.config.get("create_watch_dir", False):
                try:
                    watch_path.mkdir(parents=True, exist_ok=True)
                    logger.info(f"Created watch directory: {watch_path}")
                except Exception as e:
                    logger.error(f"Failed to create watch directory {watch_path}: {e}")
                    logger.warning("Edge agent will not watch for files. Use --watch-dir to specify a valid directory.")
                    return
            else:
                logger.warning(f"Watch directory does not exist: {watch_path}")
                logger.warning("Edge agent will not watch for files. Use --watch-dir to specify a valid directory or set create_watch_dir=true in config.")
                logger.info("Example: python edge_agent.py --watch-dir ./recorded_videos")
                return
        
        logger.info(f"Watching directory: {watch_path}")
        
        # Start RTSP recording if enabled
        if self.config.get("rtsp_recording_enabled") and self.config.get("rtsp_url"):
            if not self.start_rtsp_recording():
                logger.error("Failed to start RTSP recording. Continuing with file watching only.")
        
        # Process queue on startup
        self.process_queue()
        
        # Poll for new files
        known_files = set()
        last_log_time = 0
        
        try:
            while True:
                try:
                    # Check all subdirectories for video files (for RTSP recording)
                    current_files = set()
                    for ext in ["*.mp4", "*.avi", "*.mkv", "*.mov"]:
                        current_files.update(watch_path.rglob(ext))
                    
                    # Log file count periodically (every 30 seconds)
                    current_time = time.time()
                    if current_time - last_log_time > 30:
                        logger.info(f"Watching for files. Current files: {len(current_files)}, Known: {len(known_files)}")
                        if current_files:
                            logger.info(f"Sample files: {list(current_files)[:3]}")
                        last_log_time = current_time
                    
                    new_files = current_files - known_files
                    if new_files:
                        logger.info(f"Found {len(new_files)} new file(s): {[f.name for f in list(new_files)[:5]]}")
                    
                    for file_path in new_files:
                        # Wait for file to be fully written (no recent modifications)
                        # For 10-second segments, wait 5 seconds after file appears to ensure it's complete
                        time.sleep(5)
                        try:
                            file_stat = file_path.stat()
                            initial_size = file_stat.st_size
                            # Wait a bit more and check if file size is stable (not being written)
                            time.sleep(2)
                            file_stat2 = file_path.stat()
                            # Check if file is still being written (size changed or modified recently)
                            if file_stat2.st_size == initial_size and file_stat2.st_mtime < time.time() - 3:
                                logger.info(f"Processing new file: {file_path.name} ({file_stat2.st_size} bytes)")
                                self.process_file(file_path)
                                # Mark as known immediately to prevent reprocessing
                                known_files.add(file_path)
                            else:
                                logger.debug(f"File {file_path.name} still being written (size: {initial_size} -> {file_stat2.st_size}), will check later")
                                # Don't add to known_files yet - will check again next iteration
                        except FileNotFoundError:
                            logger.warning(f"File disappeared: {file_path.name}")
                        except Exception as e:
                            logger.error(f"Error checking file {file_path.name}: {e}")
                    
                    # Update known_files with all current files (including ones still being written)
                    known_files = current_files
                    time.sleep(5)  # Poll every 5 seconds (faster for 10-second segments)
                    
                except Exception as e:
                    logger.error(f"Error in watch loop: {e}")
                    time.sleep(10)
        except KeyboardInterrupt:
            logger.info("Stopping edge agent...")
            self.stop_rtsp_recording()


def main():
    parser = argparse.ArgumentParser(description="CCTV Edge Agent")
    parser.add_argument("--config", help="Config file path (JSON)")
    parser.add_argument("--watch-dir", help="Directory to watch")
    parser.add_argument("--backend-url", help="Backend URL")
    parser.add_argument("--edge-id", help="Edge agent ID")
    parser.add_argument("--rtsp-url", help="RTSP stream URL (e.g., rtsp://user:pass@ip:port/stream1)")
    parser.add_argument("--camera-id", help="Camera ID for RTSP recording", default="CAM-001")
    parser.add_argument("--segment-duration", type=int, help="Segment duration in seconds (default: 10 = 1 hour)", default=10)
    parser.add_argument("--demo", action="store_true", help="Run in demo mode (submit sample data)")
    
    args = parser.parse_args()
    
    # Load config
    config = DEFAULT_CONFIG.copy()
    if args.config:
        with open(args.config, 'r') as f:
            config.update(json.load(f))
    
    if args.watch_dir:
        config["watch_directory"] = args.watch_dir
    if args.backend_url:
        config["backend_url"] = args.backend_url
    if args.edge_id:
        config["edge_id"] = args.edge_id
    if args.rtsp_url:
        config["rtsp_url"] = args.rtsp_url
        config["rtsp_recording_enabled"] = True
    if args.camera_id:
        config["camera_id"] = args.camera_id
    if args.segment_duration:
        config["segment_duration"] = args.segment_duration
    
    # Create edge agent
    agent = EdgeAgent(config)
    
    if args.demo:
        # Demo mode: submit sample data
        logger.info("Running in demo mode")
        sample_metadata = FileMetadata(
            camera_id="CAM-001",
            dvr_id="DVR-001",
            segment_start="2024-01-15T00:00:00Z",
            segment_end="2024-01-15T12:00:00Z",
            file_size_bytes=1024 * 1024 * 100,  # 100 MB
            file_name="CAM-001_2024-01-15T00-00-00_2024-01-15T12-00-00.mp4",
            filesystem_mod_time=datetime.utcnow().isoformat() + "Z",
            metadata_version="1.0"
        )
        # Create dummy file for demo
        demo_file = Path("/tmp/demo_video.mp4")
        demo_file.touch()
        agent._submit_to_backend(sample_metadata, demo_file)
    else:
        # Normal mode: watch directory (and optionally record from RTSP)
        agent.watch_directory()


if __name__ == "__main__":
    main()

