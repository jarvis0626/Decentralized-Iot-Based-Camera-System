package com.dics.dics_backend.Controller;

import com.dics.dics_backend.shodan.service.CveUpdateService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/cve")
public class CveUpdateController {

    private final CveUpdateService cveUpdateService;

    @org.springframework.beans.factory.annotation.Value("${ADMIN_API_KEY:}")
    private String adminApiKey;

    public CveUpdateController(CveUpdateService cveUpdateService) {
        this.cveUpdateService = cveUpdateService;
    }

    @PostMapping("/update")
    public ResponseEntity<?> update(@RequestHeader(value = "X-API-KEY", required = false) String headerKey,
                                    @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (adminApiKey != null && !adminApiKey.isBlank()) {
            String bearer = authHeader != null && authHeader.startsWith("Bearer ") ? authHeader.substring(7) : null;
            if (!adminApiKey.equals(headerKey) && !adminApiKey.equals(bearer)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "admin authentication failed"));
            }
        }
        CveUpdateService.UpdateResult result = cveUpdateService.updateIndex();
        if (result.success()) {
            return ResponseEntity.ok(Map.of(
                    "updated", true,
                    "entries", result.entries(),
                    "message", result.message()
            ));
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("updated", false, "error", result.message()));
    }
}

