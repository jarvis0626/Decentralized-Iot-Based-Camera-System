package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.MonitoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST Controller for continuous RTSP stream monitoring.
 */
@RestController
@RequestMapping("/api/monitoring")
public class MonitoringController {
    
    private static final Logger logger = LoggerFactory.getLogger(MonitoringController.class);
    
    private final MonitoringService monitoringService;
    
    public MonitoringController(MonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }
    
    /**
     * Start continuous monitoring of an RTSP stream.
     * 
     * POST /api/monitoring/start
     * 
     * @param rtspUrl RTSP stream URL (required)
     * @param interfaceName Network interface to capture on (optional)
     * @return Monitoring start response
     */
    @PostMapping("/start")
    public ResponseEntity<?> startMonitoring(
            @RequestParam("rtsp_url") String rtspUrl,
            @RequestParam(value = "interface", required = false) String interfaceName
    ) {
        try {
            logger.info("Starting continuous monitoring for RTSP stream: {}", rtspUrl);
            
            if (rtspUrl == null || rtspUrl.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "success", false,
                                "error", "Invalid RTSP URL",
                                "message", "RTSP URL is required"
                        ));
            }
            
            Map<String, Object> result = monitoringService.startMonitoring(rtspUrl, interfaceName);
            
            logger.info("Monitoring started successfully");
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            logger.error("Failed to start monitoring", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "success", false,
                            "error", "Failed to start monitoring",
                            "message", e.getMessage()
                    ));
        }
    }
    
    /**
     * Stop continuous monitoring.
     * 
     * POST /api/monitoring/stop
     * 
     * @return Stop response
     */
    @PostMapping("/stop")
    public ResponseEntity<?> stopMonitoring() {
        try {
            logger.info("Stopping continuous monitoring");
            
            Map<String, Object> result = monitoringService.stopMonitoring();
            
            logger.info("Monitoring stopped successfully");
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            logger.error("Failed to stop monitoring", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "success", false,
                            "error", "Failed to stop monitoring",
                            "message", e.getMessage()
                    ));
        }
    }
    
    /**
     * Get current monitoring status and threat counts.
     * 
     * GET /api/monitoring/status
     * 
     * @return Monitoring status
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getMonitoringStatus() {
        try {
            Map<String, Object> status = monitoringService.getMonitoringStatus();
            return ResponseEntity.ok(status);
        } catch (Exception e) {
            logger.error("Failed to get monitoring status", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "active", false,
                            "error", true,
                            "message", "Failed to get monitoring status: " + e.getMessage()
                    ));
        }
    }
}

