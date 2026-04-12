package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.ScanningSafetyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * Admin controller for service management.
 * Requires admin role (check should be added in security config).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final Logger logger = LoggerFactory.getLogger(AdminController.class);

    private final ScanningSafetyService scanningSafetyService;

    public AdminController(ScanningSafetyService scanningSafetyService) {
        this.scanningSafetyService = scanningSafetyService;
    }

    /**
     * Start a service.
     * POST /api/admin/service/start
     */
    @PostMapping("/service/start")
    public ResponseEntity<Map<String, Object>> startService(@RequestBody Map<String, String> request) {
        String service = request.get("service");
        logger.info("Admin request to start service: {}", service);

        // In production, implement actual service start logic
        // For now, return success
        return ResponseEntity.ok(Map.of(
                "success", true,
                "service", service,
                "status", "started",
                "message", "Service start requested (simulated)"
        ));
    }

    /**
     * Stop a service.
     * POST /api/admin/service/stop
     */
    @PostMapping("/service/stop")
    public ResponseEntity<Map<String, Object>> stopService(@RequestBody Map<String, String> request) {
        String service = request.get("service");
        logger.info("Admin request to stop service: {}", service);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "service", service,
                "status", "stopped",
                "message", "Service stop requested (simulated)"
        ));
    }

    /**
     * Model warmup.
     * POST /api/admin/model/warmup
     */
    @PostMapping("/model/warmup")
    public ResponseEntity<Map<String, Object>> warmupModel() {
        logger.info("Admin request to warmup model");

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Model warmup requested"
        ));
    }

    /**
     * Get model status.
     * GET /api/admin/model/status
     */
    @GetMapping("/model/status")
    public ResponseEntity<Map<String, Object>> getModelStatus() {
        return ResponseEntity.ok(Map.of(
                "loaded", true,
                "version", "1.0",
                "memory", "2.5GB",
                "status", "ready"
        ));
    }

    /**
     * Enable live external scanning.
     * POST /api/admin/enable_scanning
     *
     * Body:
     * {
     *   "justification": "short text",
     *   "two_factor_code": "123456"
     * }
     *
     * NOTE: This does NOT flip the SCANNING_ENABLED env flag; that must be set
     * out-of-band. This endpoint only toggles an in-memory approval gate and
     * records an audit log. Both must be true for real scanning.
     */
    @PostMapping("/enable_scanning")
    public ResponseEntity<Map<String, Object>> enableScanning(@RequestBody Map<String, String> body,
                                                              HttpServletRequest request) {
        String justification = body.getOrDefault("justification", "");
        String twoFactor = body.getOrDefault("two_factor_code", "");

        if (twoFactor == null || twoFactor.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "two_factor_code is required"
            ));
        }

        String actor = request.getHeader("X-Admin-User");
        if (actor == null || actor.isBlank()) actor = "admin-demo";

        boolean approved = scanningSafetyService.approveScanning(
                actor,
                justification,
                request.getRemoteAddr(),
                request.getHeader("User-Agent")
        );

        Map<String, Object> resp = new HashMap<>();
        resp.put("success", approved);
        resp.put("env_enabled", scanningSafetyService.isEnvEnabled());
        resp.put("runtime_approved", scanningSafetyService.isAdminApproved());
        if (!approved) {
            resp.put("message", "SCANNING_ENABLED env is false; set SCANNING_ENABLED=true and restart backend to allow real scans.");
        } else {
            resp.put("message", "Runtime scanning approval granted. Ensure SCANNING_ENABLED=true for real scans; otherwise only demo mode will run.");
        }
        return ResponseEntity.ok(resp);
    }
}

