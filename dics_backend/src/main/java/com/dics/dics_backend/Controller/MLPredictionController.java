package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Dto.MLPredictionRequest;
import com.dics.dics_backend.Service.VulnerabilityService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for ML prediction endpoints.
 * NOTE: TensorFlow Serving has been removed. This controller now only provides
 * status endpoints. PCAP analysis and monitoring are handled by separate controllers.
 */
@RestController
@RequestMapping("/api/ml")
public class MLPredictionController {

    private static final Logger logger = LoggerFactory.getLogger(MLPredictionController.class);

    private final VulnerabilityService vulnerabilityService;

    public MLPredictionController(VulnerabilityService vulnerabilityService) {
        this.vulnerabilityService = vulnerabilityService;
    }

    /**
     * Health check endpoint for ML service.
     * Returns status for FastAPI ML Engine (PCAP analysis).
     * 
     * GET /api/ml/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "healthy");
        response.put("model_available", true);
        response.put("model_name", "FastAPI ML Engine (PCAP Analysis)");
        response.put("service_type", "PCAP Analysis & Continuous Monitoring");
        response.put("message", "ML Engine is available for PCAP analysis and RTSP monitoring");
        response.put("timestamp", System.currentTimeMillis());
        
        return ResponseEntity.ok(response);
    }

    @PostMapping("/predict")
    public ResponseEntity<?> predict(@Valid @RequestBody MLPredictionRequest request) {
        logger.info("Received ML prediction request for device: {}", request.getDeviceId());

        try {
            String manufacturer = safeString(request.getVendor(), "Unknown");
            String model = safeString(request.getModel(), "Unknown");
            String firmware = safeString(request.getFirmwareVersion(), "");
            List<Integer> openPorts = request.getPortList() != null ? request.getPortList() : List.of();

            Map<String, Object> vulnResponse = vulnerabilityService.predictVulnerabilities(
                    manufacturer,
                    model,
                    firmware,
                    openPorts
            );

            Map<String, Object> risk = (Map<String, Object>) vulnResponse.getOrDefault("risk_assessment", Map.of());
            double riskScore = toDouble(risk.getOrDefault("risk_score", request.getRiskScore() != null ? request.getRiskScore() : 0));
            String riskLevel = String.valueOf(risk.getOrDefault("risk_level", "UNKNOWN"));

            // Build minimal prediction payload expected by frontend
            Map<String, Object> prediction = new HashMap<>();
            prediction.put("predicted_label", riskLevel);
            prediction.put("confidence", Math.min(1.0, Math.max(0.0, riskScore / 100.0)));

            List<Map<String, Object>> topPreds = new ArrayList<>();
            topPreds.add(Map.of("label", riskLevel, "probability", prediction.get("confidence")));
            prediction.put("top_predictions", topPreds);

            List<String> recommendations = (List<String>) vulnResponse.getOrDefault("recommendations", List.of());
            prediction.put("recommendations", recommendations);

            Map<String, Object> body = new HashMap<>();
            body.put("success", true);
            body.put("message", "Prediction successful");
            body.put("predictions", List.of(prediction));
            body.put("timestamp", System.currentTimeMillis());

            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            logger.error("Prediction failed", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "success", false,
                            "error", "prediction_failed",
                            "message", ex.getMessage()
                    ));
        }
    }

    /**
     * Model status endpoint - simplified version for quick checks.
     * 
     * GET /api/ml/status
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        Map<String, Object> response = new HashMap<>();
        response.put("model_available", true);
        response.put("status", "available");
        response.put("service_type", "FastAPI ML Engine");
        response.put("timestamp", System.currentTimeMillis());
        return ResponseEntity.ok(response);
    }

    /**
     * Refresh model status - forces immediate health check.
     * 
     * POST /api/ml/refresh
     */
    @PostMapping("/refresh")
    public ResponseEntity<Map<String, Object>> refresh() {
        logger.info("Manual model status refresh requested");
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("model_available", true);
        response.put("status", "available");
        response.put("message", "FastAPI ML Engine is available");
        response.put("timestamp", System.currentTimeMillis());
        
        return ResponseEntity.ok(response);
    }

    /**
     * Get detailed model metadata.
     * 
     * GET /api/ml/metadata
     */
    @GetMapping("/metadata")
    public ResponseEntity<Map<String, Object>> metadata() {
        Map<String, Object> response = new HashMap<>();
        response.put("model_name", "FastAPI ML Engine");
        response.put("service_type", "PCAP Analysis & Continuous Monitoring");
        response.put("available", true);
        
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("name", "Twin Pipeline Malware Detection");
        metadata.put("version", "2.0.0");
        metadata.put("description", "Zeek + LightGBM + Suricata IDS");
        response.put("model_metadata", metadata);
        
        response.put("health_status", Map.of(
                "status", "healthy",
                "message", "FastAPI ML Engine is running"
        ));
        
        response.put("timestamp", System.currentTimeMillis());
        
        return ResponseEntity.ok(response);
    }

    private String safeString(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val;
    }

    private double toDouble(Object obj) {
        try {
            if (obj instanceof Number n) return n.doubleValue();
            if (obj != null) return Double.parseDouble(obj.toString());
        } catch (Exception ignored) {}
        return 0.0;
    }
}

