package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.GeoEnrichmentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Controller for geo-enrichment operations.
 * POST /api/scan/history/geo-enrich - Enrich historical device records with geo coordinates
 */
@RestController
@RequestMapping("/api/scan/history")
public class GeoEnrichmentController {

    private final GeoEnrichmentService geoEnrichmentService;

    public GeoEnrichmentController(GeoEnrichmentService geoEnrichmentService) {
        this.geoEnrichmentService = geoEnrichmentService;
    }

    /**
     * POST /api/scan/history/geo-enrich
     * Enrich all historical device records that lack geo coordinates.
     */
    @PostMapping("/geo-enrich")
    public ResponseEntity<Map<String, Object>> enrichHistoricalRecords() {
        try {
            int count = geoEnrichmentService.enrichHistoricalRecords();
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("count_updated", count);
            response.put("message", "Geo-enrichment completed");
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            return ResponseEntity.status(500).body(response);
        }
    }
}

