package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.CidrIntelligenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Controller for CIDR IP Intelligence & Exposure Analysis.
 * Provides OSINT-style intelligence gathering for CIDR ranges.
 */
@RestController
@RequestMapping("/api/scan/cidr-intelligence")
public class CidrIntelligenceController {

    private static final Logger logger = LoggerFactory.getLogger(CidrIntelligenceController.class);

    private final CidrIntelligenceService cidrIntelligenceService;

    public CidrIntelligenceController(CidrIntelligenceService cidrIntelligenceService) {
        this.cidrIntelligenceService = cidrIntelligenceService;
    }

    /**
     * POST /api/scan/cidr-intelligence
     * Analyze CIDR ranges for IP exposure and intelligence.
     * 
     * Request body:
     * {
     *   "cidrRanges": ["46.25.0.0/16", "218.76.0.0/16"],
     *   "maxIpsPerRange": 50,
     *   "ports": "80,443,554,22,23,3389",
     *   "scanDelayMs": 1000
     * }
     */
    @PostMapping
    public ResponseEntity<?> analyzeCidrRanges(@RequestBody Map<String, Object> body) {
        try {
            // Parse request
            @SuppressWarnings("unchecked")
            List<String> cidrRanges = (List<String>) body.getOrDefault("cidrRanges", Collections.emptyList());
            
            if (cidrRanges == null || cidrRanges.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("cidrRanges parameter is required and cannot be empty"));
            }

            // Validate CIDR format
            for (String cidr : cidrRanges) {
                if (!isValidCidr(cidr)) {
                    return ResponseEntity.badRequest()
                            .body(createErrorResponse("Invalid CIDR format: " + cidr));
                }
            }

            String ports = (String) body.getOrDefault("ports", "80,443,554,22,23,3389,3389,8000-9000");
            Integer maxIpsPerRange = ((Number) body.getOrDefault("maxIpsPerRange", 50)).intValue();
            Long scanDelayMs = ((Number) body.getOrDefault("scanDelayMs", 1000)).longValue();

            // Safety limits
            if (maxIpsPerRange > 100) {
                maxIpsPerRange = 100;
                logger.warn("maxIpsPerRange capped at 100 for safety");
            }
            if (maxIpsPerRange < 1) {
                maxIpsPerRange = 1;
            }

            logger.info("CIDR intelligence analysis requested: {} ranges, max {} IPs per range", 
                    cidrRanges.size(), maxIpsPerRange);

            // Perform analysis
            CidrIntelligenceService.CidrIntelligenceResult result = 
                    cidrIntelligenceService.analyzeCidrRanges(cidrRanges, ports);

            logger.info("CIDR intelligence analysis completed: {} IPs analyzed", 
                    result.getTotalIpsAnalyzed());

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            logger.error("CIDR intelligence analysis failed: {}", e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(createErrorResponse("CIDR intelligence analysis failed: " + e.getMessage()));
        }
    }

    /**
     * GET /api/scan/cidr-intelligence/status
     * Get status of CIDR intelligence service.
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("service", "cidr-intelligence");
        status.put("status", "available");
        status.put("description", "CIDR IP Intelligence & Exposure Analysis service");
        return ResponseEntity.ok(status);
    }

    private boolean isValidCidr(String cidr) {
        if (cidr == null || cidr.isBlank()) {
            return false;
        }
        try {
            String[] parts = cidr.split("/");
            if (parts.length != 2) {
                return false;
            }
            // Validate IP address
            String[] ipParts = parts[0].split("\\.");
            if (ipParts.length != 4) {
                return false;
            }
            for (String part : ipParts) {
                int num = Integer.parseInt(part);
                if (num < 0 || num > 255) {
                    return false;
                }
            }
            // Validate prefix length
            int prefix = Integer.parseInt(parts[1]);
            if (prefix < 0 || prefix > 32) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Map<String, String> createErrorResponse(String message) {
        Map<String, String> error = new HashMap<>();
        error.put("error", message);
        error.put("status", "error");
        return error;
    }
}

