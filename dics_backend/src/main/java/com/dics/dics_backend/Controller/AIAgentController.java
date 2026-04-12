package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.AIAgentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST Controller for AI Agent integration.
 * Provides endpoints to access AI Agent status, threat reports, and configuration.
 */
@RestController
@RequestMapping("/api/ai-agent")
@CrossOrigin(origins = "*")
public class AIAgentController {

    private static final Logger logger = LoggerFactory.getLogger(AIAgentController.class);

    private final AIAgentService aiAgentService;

    public AIAgentController(AIAgentService aiAgentService) {
        this.aiAgentService = aiAgentService;
    }

    /**
     * Get AI Agent status and statistics.
     * 
     * GET /api/ai-agent/status
     * 
     * @return Agent status including uptime, alerts processed, etc.
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getAgentStatus() {
        try {
            Map<String, Object> status = aiAgentService.getAgentStatus();
            if (status.containsKey("error")) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(status);
            }
            return ResponseEntity.ok(status);
        } catch (Exception e) {
            logger.error("Failed to get AI Agent status", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Status fetch failed", "message", e.getMessage()));
        }
    }

    /**
     * List threat reports with optional filters.
     * 
     * GET /api/ai-agent/reports
     * 
     * @param limit Maximum number of reports to return (default: 50)
     * @param offset Offset for pagination (default: 0)
     * @param severity Filter by severity (critical, high, medium, low, info)
     * @param action Filter by triage action (auto_mitigate, escalate, monitor, ignore)
     * @param attackType Filter by attack type
     * @return List of threat reports
     */
    @GetMapping("/reports")
    public ResponseEntity<Map<String, Object>> getThreatReports(
            @RequestParam(value = "limit", defaultValue = "50") Integer limit,
            @RequestParam(value = "offset", defaultValue = "0") Integer offset,
            @RequestParam(value = "severity", required = false) String severity,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "attack_type", required = false) String attackType
    ) {
        try {
            Map<String, Object> reports = aiAgentService.getThreatReports(
                limit, offset, severity, action, attackType
            );
            if (reports.containsKey("error")) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(reports);
            }
            return ResponseEntity.ok(reports);
        } catch (Exception e) {
            logger.error("Failed to get threat reports", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Reports fetch failed", "message", e.getMessage()));
        }
    }

    /**
     * Get a specific threat report by ID.
     * 
     * GET /api/ai-agent/reports/{reportId}
     * 
     * @param reportId Report ID
     * @return Threat report details
     */
    @GetMapping("/reports/{reportId}")
    public ResponseEntity<Map<String, Object>> getThreatReportById(
            @PathVariable String reportId
    ) {
        try {
            Map<String, Object> report = aiAgentService.getThreatReportById(reportId);
            if (report.containsKey("error")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(report);
            }
            return ResponseEntity.ok(report);
        } catch (Exception e) {
            logger.error("Failed to get threat report by ID: " + reportId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Report fetch failed", "message", e.getMessage()));
        }
    }

    /**
     * Get threat report by event ID.
     * 
     * GET /api/ai-agent/reports/event/{eventId}
     * 
     * @param eventId Event ID from ML Engine
     * @return Threat report details
     */
    @GetMapping("/reports/event/{eventId}")
    public ResponseEntity<Map<String, Object>> getThreatReportByEventId(
            @PathVariable String eventId
    ) {
        try {
            Map<String, Object> report = aiAgentService.getThreatReportByEventId(eventId);
            if (report.containsKey("error")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(report);
            }
            return ResponseEntity.ok(report);
        } catch (Exception e) {
            logger.error("Failed to get threat report by event ID: " + eventId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Report fetch failed", "message", e.getMessage()));
        }
    }

    /**
     * Get AI Agent statistics.
     * 
     * GET /api/ai-agent/stats
     * 
     * @return Statistics including report counts, actions taken, etc.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStatistics() {
        try {
            Map<String, Object> stats = aiAgentService.getStatistics();
            if (stats.containsKey("error")) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(stats);
            }
            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            logger.error("Failed to get AI Agent statistics", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Statistics fetch failed", "message", e.getMessage()));
        }
    }

    /**
     * Get current AI Agent configuration.
     * 
     * GET /api/ai-agent/config
     * 
     * @return Configuration including thresholds, attack weights, etc.
     */
    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getConfiguration() {
        try {
            Map<String, Object> config = aiAgentService.getConfiguration();
            if (config.containsKey("error")) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(config);
            }
            return ResponseEntity.ok(config);
        } catch (Exception e) {
            logger.error("Failed to get AI Agent configuration", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Configuration fetch failed", "message", e.getMessage()));
        }
    }

    /**
     * Check if AI Agent is healthy/available.
     * 
     * GET /api/ai-agent/health
     * 
     * @return Health status
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        boolean healthy = aiAgentService.isHealthy();
        return ResponseEntity.ok(Map.of(
            "status", healthy ? "ok" : "unavailable",
            "available", healthy
        ));
    }
}

