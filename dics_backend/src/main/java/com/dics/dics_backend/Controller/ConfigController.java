package com.dics.dics_backend.Controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Controller for configuration endpoints.
 * GET /api/config - Returns public configuration (Mapbox key hint, etc.)
 */
@RestController
@RequestMapping("/api/config")
public class ConfigController {

    @Value("${mapbox.token:}")
    private String mapboxToken;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getConfig() {
        Map<String, Object> config = new HashMap<>();
        
        // Check if Mapbox token is present
        boolean mapboxKeyPresent = mapboxToken != null && !mapboxToken.trim().isEmpty();
        config.put("mapbox_key_present", mapboxKeyPresent);
        
        // Provide hint (first few chars) if present
        if (mapboxKeyPresent && mapboxToken.length() > 4) {
            String hint = mapboxToken.substring(0, Math.min(4, mapboxToken.length()));
            config.put("mapbox_public_key_hint", "startsWith(" + hint + "...)");
        } else {
            config.put("mapbox_public_key_hint", null);
        }
        
        // In production, you might want to return the full public key
        // For now, we return a hint for security
        if (mapboxKeyPresent) {
            // Return full token for frontend (in production, use a public key only)
            config.put("mapbox_token", mapboxToken);
        }
        
        return ResponseEntity.ok(config);
    }
}

