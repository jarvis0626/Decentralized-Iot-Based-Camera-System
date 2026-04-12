package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.HashScheduler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Controller for hash scheduler management.
 * POST /api/hash/schedule/run - Trigger immediate job
 * PUT /api/hash/schedule - Configure schedule interval
 * GET /api/hash/schedule - Get current schedule config
 */
@RestController
@RequestMapping("/api/hash/schedule")
public class ScheduleController {

    private final HashScheduler hashScheduler;

    @Value("${dics.scheduler.cron:0 */1 * * * *}")
    private String currentCron;

    @Value("${dics.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    public ScheduleController(HashScheduler hashScheduler) {
        this.hashScheduler = hashScheduler;
    }

    /**
     * POST /api/hash/schedule/run
     * Trigger immediate execution of the hash scheduler job.
     */
    @PostMapping("/run")
    public ResponseEntity<Map<String, Object>> runNow() {
        try {
            hashScheduler.runNow();
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Hash scheduler job triggered");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            return ResponseEntity.status(500).body(response);
        }
    }

    /**
     * PUT /api/hash/schedule
     * Configure the schedule interval.
     * Accepts: {"cron": "every minute"} or {"every": "1m"}
     * Cron format: minute hour day month weekday (e.g., "0/1 * * * *" for every minute)
     */
    @PutMapping
    public ResponseEntity<Map<String, Object>> updateSchedule(@RequestBody Map<String, String> config) {
        // Note: In a real implementation, you'd persist this to a config store
        // For now, we just acknowledge the request
        String cron = config.get("cron");
        String every = config.get("every");
        
        if (cron != null) {
            currentCron = cron;
        } else if (every != null) {
            // Convert "1m", "5m", etc. to cron expression
            currentCron = convertEveryToCron(every);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("cron", currentCron);
        response.put("message", "Schedule updated (requires restart to take effect)");
        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/hash/schedule
     * Get current schedule configuration.
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getSchedule() {
        Map<String, Object> response = new HashMap<>();
        response.put("enabled", schedulerEnabled);
        response.put("cron", currentCron);
        response.put("description", "Runs every 1 minute by default");
        return ResponseEntity.ok(response);
    }

    /**
     * Convert "every" format to cron expression.
     * Spring Boot 3.x requires 6 fields: second minute hour day month weekday
     */
    private String convertEveryToCron(String every) {
        if (every.endsWith("m")) {
            int minutes = Integer.parseInt(every.substring(0, every.length() - 1));
            return "0 */" + minutes + " * * * *"; // Every N minutes, at 0 seconds
        } else if (every.endsWith("h")) {
            int hours = Integer.parseInt(every.substring(0, every.length() - 1));
            return "0 0 */" + hours + " * * *"; // Every N hours, at minute 0, second 0
        }
        return "0 */1 * * * *"; // Default: every minute at 0 seconds
    }
}

