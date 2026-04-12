package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;
import java.util.Arrays;

/**
 * Controller for map and blockchain-specific device endpoints.
 * 
 * Note: /api/map/devices is handled by DashboardScanController
 * GET /api/map/device/{id} - Returns full device metadata with blockchain timeline
 */
@RestController
@RequestMapping("/api/map")
public class MapController {

    private static final Logger logger = LoggerFactory.getLogger(MapController.class);

    private final DeviceRepo deviceRepo;
    private final VideoHashLogRepository videoHashLogRepository;

    public MapController(DeviceRepo deviceRepo, VideoHashLogRepository videoHashLogRepository) {
        this.deviceRepo = deviceRepo;
        this.videoHashLogRepository = videoHashLogRepository;
    }

    /**
     * GET /api/map/device/{id}
     * 
     * Returns full device metadata with blockchain timeline.
     * This endpoint extends the basic device details with blockchain-specific information.
     */
    @GetMapping("/device/{id}")
    public ResponseEntity<Map<String, Object>> getDevice(@PathVariable Long id) {
        try {
            logger.debug("Fetching device with blockchain timeline: id={}", id);

            Optional<Device> deviceOpt = deviceRepo.findById(id);
            if (deviceOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            Device device = deviceOpt.get();
            Map<String, Object> response = new HashMap<>();
            
            // Device metadata
            Map<String, Object> deviceData = new HashMap<>();
            deviceData.put("id", device.getId());
            deviceData.put("ip", device.getIp());
            deviceData.put("vendor", device.getVendor());
            deviceData.put("manufacturer", device.getManufacturer());
            deviceData.put("model", device.getModel());
            deviceData.put("firmware_version", device.getFirmwareVersion());
            deviceData.put("serial_number", device.getSerialNumber());
            deviceData.put("mac_address", device.getMacAddress());
            deviceData.put("rtsp_url", device.getRtspUrl());
            deviceData.put("risk_score", device.getRiskScore());
            deviceData.put("risk_level", device.getRiskLevel());
            deviceData.put("geo_lat", device.getGeoLat());
            deviceData.put("geo_lon", device.getGeoLon());
            deviceData.put("first_seen", device.getFirstSeen());
            deviceData.put("last_seen", device.getLastSeen());
            deviceData.put("source", device.getSource());
            deviceData.put("scan_time", device.getScanTime());
            deviceData.put("ports", device.getPorts());
            deviceData.put("cve_ids", device.getCveIds());
            deviceData.put("snapshots", device.getSnapshots());
            
            // Blockchain timeline
            List<Map<String, Object>> timeline = videoHashLogRepository.findByCameraId(device.getIp())
                .stream()
                .map(log -> {
                    Map<String, Object> entry = new HashMap<>();
                    entry.put("timestamp", log.getCreatedAt());
                    entry.put("canonical_hash", log.getCanonicalMetadataHash());
                    entry.put("tx_id", log.getBlockchainTxId());
                    entry.put("blockchain_submitted_at", log.getBlockchainSubmittedAt());
                    entry.put("segment_start", log.getSegmentStart());
                    entry.put("segment_end", log.getSegmentEnd());
                    entry.put("producer_id", log.getProducerId());
                    return entry;
                })
                .collect(Collectors.toList());

            response.put("device", deviceData);
            response.put("blockchain_timeline", timeline);
            response.put("blockchain_status", determineBlockchainStatus(device));

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error fetching device", e);
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * GET /api/map/devices
     * Returns GeoJSON FeatureCollection of devices for map visualization.
     * Query params: source, from, to, min_risk, q, limit
     */
    @GetMapping("/devices")
    public ResponseEntity<Map<String, Object>> getDevicesForMap(
            @RequestParam(required = false, defaultValue = "all") String source,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Double min_risk,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "1000") int limit
    ) {
        try {
            List<Device> devices = deviceRepo.findAll();

            // Filter by source
            if (!"all".equals(source)) {
                devices = devices.stream()
                        .filter(d -> source.equals(d.getSource()))
                        .collect(Collectors.toList());
            }

            // Filter by risk
            if (min_risk != null) {
                devices = devices.stream()
                        .filter(d -> d.getRiskScore() != null && d.getRiskScore() >= min_risk)
                        .collect(Collectors.toList());
            }

            // Filter by search query
            if (q != null && !q.trim().isEmpty()) {
                String queryLower = q.toLowerCase();
                devices = devices.stream()
                        .filter(d -> (d.getIp() != null && d.getIp().toLowerCase().contains(queryLower)) ||
                                   (d.getVendor() != null && d.getVendor().toLowerCase().contains(queryLower)) ||
                                   (d.getModel() != null && d.getModel().toLowerCase().contains(queryLower)))
                        .collect(Collectors.toList());
            }

            // Limit results
            if (devices.size() > limit) {
                devices = devices.subList(0, limit);
            }

            // Build GeoJSON FeatureCollection
            List<Map<String, Object>> features = devices.stream()
                    .filter(d -> d.getGeoLat() != null && d.getGeoLon() != null)
                    .map(device -> {
                        Map<String, Object> feature = new HashMap<>();
                        feature.put("type", "Feature");
                        
                        // Geometry
                        Map<String, Object> geometry = new HashMap<>();
                        geometry.put("type", "Point");
                        geometry.put("coordinates", Arrays.asList(device.getGeoLon(), device.getGeoLat()));
                        feature.put("geometry", geometry);
                        
                        // Properties
                        Map<String, Object> properties = new HashMap<>();
                        properties.put("device_id", device.getId());
                        properties.put("ip", device.getIp());
                        properties.put("source", device.getSource());
                        properties.put("risk_score", device.getRiskScore());
                        properties.put("cve_list", device.getCveIds() != null ? device.getCveIds() : Collections.emptyList());
                        properties.put("first_seen", device.getFirstSeen() != null ? device.getFirstSeen().toString() : null);
                        properties.put("last_seen", device.getLastSeen() != null ? device.getLastSeen().toString() : null);
                        properties.put("vendor", device.getVendor());
                        properties.put("model", device.getModel());
                        properties.put("tampered", false); // In production, check hash integrity
                        
                        // Get blockchain tx_id from latest video hash log
                        videoHashLogRepository.findByCameraId(device.getIp()).stream()
                                .filter(log -> log.getBlockchainTxId() != null)
                                .findFirst()
                                .ifPresent(log -> properties.put("tx_id", log.getBlockchainTxId()));
                        
                        feature.put("properties", properties);
                        return feature;
                    })
                    .collect(Collectors.toList());

            Map<String, Object> geojson = new HashMap<>();
            geojson.put("type", "FeatureCollection");
            geojson.put("features", features);

            return ResponseEntity.ok(geojson);

        } catch (Exception e) {
            logger.error("Error fetching devices for map", e);
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * Determine blockchain status for a device.
     */
    private String determineBlockchainStatus(Device device) {
        // Check if device has any blockchain transactions
        boolean hasTx = videoHashLogRepository.findByCameraId(device.getIp())
            .stream()
            .anyMatch(log -> log.getBlockchainTxId() != null && !log.getBlockchainTxId().isEmpty());
        
        if (!hasTx) {
            return "pending";
        }
        
        // Check if all transactions are confirmed (simplified - in real implementation, check peer confirmations)
        boolean allConfirmed = videoHashLogRepository.findByCameraId(device.getIp())
            .stream()
            .filter(log -> log.getBlockchainTxId() != null)
            .allMatch(log -> log.getBlockchainSubmittedAt() != null);
        
        return allConfirmed ? "confirmed" : "pending";
    }
}

