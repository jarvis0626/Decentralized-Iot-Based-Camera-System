package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for broadcasting real-time events via WebSocket.
 * 
 * Events:
 * - device_found: New device discovered
 * - device_updated: Device metadata updated
 * - job_completed: Scan job finished
 * - alert_high_risk: High-risk device detected
 */
@Service
public class WebSocketEventService {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketEventService.class);
    private static final String TOPIC_SCANS = "/topic/scans";

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketEventService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Broadcast device_found event.
     */
    public void broadcastDeviceFound(Device device) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "device_found");
        event.put("timestamp", OffsetDateTime.now().toString());
        
        Map<String, Object> deviceData = new HashMap<>();
        deviceData.put("id", device.getId());
        deviceData.put("ip", device.getIp());
        deviceData.put("lat", device.getGeoLat());
        deviceData.put("lon", device.getGeoLon());
        deviceData.put("vendor", device.getVendor());
        deviceData.put("model", device.getModel());
        deviceData.put("risk_score", device.getRiskScore());
        deviceData.put("risk_level", device.getRiskLevel());
        deviceData.put("first_seen", device.getFirstSeen() != null ? device.getFirstSeen().toString() : null);
        
        event.put("device", deviceData);
        
        messagingTemplate.convertAndSend(TOPIC_SCANS, event);
        logger.debug("Broadcasted device_found event for device: {}", device.getId());
    }

    /**
     * Broadcast device_updated event.
     */
    public void broadcastDeviceUpdated(Device device) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "device_updated");
        event.put("timestamp", OffsetDateTime.now().toString());
        
        Map<String, Object> deviceData = new HashMap<>();
        deviceData.put("id", device.getId());
        deviceData.put("ip", device.getIp());
        deviceData.put("risk_score", device.getRiskScore());
        deviceData.put("risk_level", device.getRiskLevel());
        deviceData.put("last_seen", device.getLastSeen() != null ? device.getLastSeen().toString() : null);
        
        event.put("device", deviceData);
        
        messagingTemplate.convertAndSend(TOPIC_SCANS, event);
        logger.debug("Broadcasted device_updated event for device: {}", device.getId());
    }

    /**
     * Broadcast job_completed event.
     */
    public void broadcastJobCompleted(String jobId, String status, Long scannedCount, Long openFound) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "job_completed");
        event.put("timestamp", OffsetDateTime.now().toString());
        
        Map<String, Object> jobData = new HashMap<>();
        jobData.put("job_id", jobId);
        jobData.put("status", status);
        jobData.put("scanned_count", scannedCount);
        jobData.put("open_found", openFound);
        
        event.put("job", jobData);
        
        messagingTemplate.convertAndSend(TOPIC_SCANS, event);
        logger.info("Broadcasted job_completed event for job: {}", jobId);
    }

    /**
     * Broadcast alert_high_risk event.
     */
    public void broadcastHighRiskAlert(Device device, String reason) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "alert_high_risk");
        event.put("timestamp", OffsetDateTime.now().toString());
        event.put("reason", reason);
        
        Map<String, Object> deviceData = new HashMap<>();
        deviceData.put("id", device.getId());
        deviceData.put("ip", device.getIp());
        deviceData.put("lat", device.getGeoLat());
        deviceData.put("lon", device.getGeoLon());
        deviceData.put("risk_score", device.getRiskScore());
        deviceData.put("risk_level", device.getRiskLevel());
        deviceData.put("vendor", device.getVendor());
        deviceData.put("model", device.getModel());
        
        event.put("device", deviceData);
        
        messagingTemplate.convertAndSend(TOPIC_SCANS, event);
        logger.warn("Broadcasted high-risk alert for device: {} - {}", device.getId(), reason);
    }

    /**
     * Broadcast scan progress update.
     */
    public void broadcastScanProgress(String jobId, long scanned, long total, long openFound) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "scan_progress");
        event.put("timestamp", OffsetDateTime.now().toString());
        event.put("job_id", jobId);
        event.put("scanned", scanned);
        event.put("total", total);
        event.put("open_found", openFound);
        event.put("progress_percent", total > 0 ? (scanned * 100.0 / total) : 0.0);
        
        messagingTemplate.convertAndSend(TOPIC_SCANS, event);
    }

    /**
     * Broadcast scan result for /ws/scan endpoint.
     * Format: { "source": "shodan" | "global", "device": {...} }
     */
    public void broadcastScanResult(String source, Device device) {
        Map<String, Object> event = new HashMap<>();
        event.put("source", source);
        event.put("timestamp", OffsetDateTime.now().toString());
        
        Map<String, Object> deviceData = new HashMap<>();
        deviceData.put("id", device.getId());
        deviceData.put("ip", device.getIp());
        deviceData.put("lat", device.getGeoLat());
        deviceData.put("lon", device.getGeoLon());
        deviceData.put("country", extractCountryFromMetadata(device));
        deviceData.put("ports", device.getPorts() != null ? 
                device.getPorts().stream()
                        .map(p -> p != null ? p.getPort() : null)
                        .filter(java.util.Objects::nonNull)
                        .collect(java.util.stream.Collectors.toList())
                : new ArrayList<>());
        deviceData.put("product", device.getModel());
        deviceData.put("cpe", extractCpeFromMetadata(device));
        deviceData.put("vulns", device.getCveIds() != null ? device.getCveIds() : new ArrayList<>());
        deviceData.put("location", device.getGeoLat() != null && device.getGeoLon() != null ?
                Map.of("lat", device.getGeoLat(), "lon", device.getGeoLon()) : null);
        deviceData.put("vendor", device.getVendor());
        deviceData.put("risk_score", device.getRiskScore());
        deviceData.put("risk_level", device.getRiskLevel());
        
        event.put("device", deviceData);
        
        // Send to /ws/scan topic (using /topic/scans for compatibility)
        messagingTemplate.convertAndSend("/topic/scans", event);
        logger.debug("Broadcasted scan result: source={}, device={}", source, device.getIp());
    }

    private String extractCountryFromMetadata(Device device) {
        if (device.getShodanMetadata() == null) return null;
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode json = mapper.readTree(device.getShodanMetadata());
            return json.path("country").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    private String extractCpeFromMetadata(Device device) {
        if (device.getShodanMetadata() == null) return null;
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode json = mapper.readTree(device.getShodanMetadata());
            return json.path("cpe").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Broadcast metadata_anchored event for real-time UI updates.
     */
    public void broadcastMetadataAnchored(Map<String, Object> eventData) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "metadata_anchored");
        event.put("timestamp", OffsetDateTime.now().toString());
        event.putAll(eventData);
        
        messagingTemplate.convertAndSend("/topic/stream", event);
        logger.debug("Broadcasted metadata_anchored event: cameraId={}, txId={}", 
                eventData.get("camera_id"), eventData.get("tx_id"));
    }

    /**
     * Broadcast metadata_submitted event (before blockchain anchoring).
     */
    public void broadcastMetadataSubmitted(Map<String, Object> eventData) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "metadata_submitted");
        event.put("timestamp", OffsetDateTime.now().toString());
        event.putAll(eventData);
        
        messagingTemplate.convertAndSend("/topic/stream", event);
        logger.debug("Broadcasted metadata_submitted event: cameraId={}", eventData.get("camera_id"));
    }

    /**
     * Broadcast provenance_update event.
     */
    public void broadcastProvenanceUpdate(String cameraId, Map<String, Object> provenanceData) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "provenance_update");
        event.put("timestamp", OffsetDateTime.now().toString());
        event.put("camera_id", cameraId);
        event.putAll(provenanceData);
        
        messagingTemplate.convertAndSend("/topic/stream", event);
        logger.debug("Broadcasted provenance_update event: cameraId={}", cameraId);
    }
}

