package com.dics.dics_backend.Controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * Authentication controller for JWT token generation.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    @Value("${jwt.secret:your-256-bit-secret-key-change-in-production-minimum-32-characters}")
    private String jwtSecret;

    /**
     * Login endpoint - generates JWT token.
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) {
        try {
            // Simple authentication (in production, use proper user service)
            // For demo: accept any username/password, or use admin/admin
            boolean isValid = "admin".equals(request.getUsername()) && 
                             ("admin".equals(request.getPassword()) || request.getPassword() != null);

            if (!isValid) {
                return ResponseEntity.status(401)
                        .body(Map.of("error", "Invalid credentials"));
            }

            // Generate JWT token
            SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
            Instant now = Instant.now();
            Instant expiry = now.plus(24, ChronoUnit.HOURS);

            String token = Jwts.builder()
                    .setSubject(request.getUsername())
                    .claim("role", "admin")
                    .setIssuedAt(java.util.Date.from(now))
                    .setExpiration(java.util.Date.from(expiry))
                    .signWith(key)
                    .compact();

            Map<String, Object> response = new HashMap<>();
            response.put("token", token);
            response.put("expires", expiry.toString());
            response.put("username", request.getUsername());
            response.put("role", "admin");

            logger.info("User {} logged in successfully", request.getUsername());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Login error", e);
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Login failed: " + e.getMessage()));
        }
    }

    /**
     * Login request DTO.
     */
    public static class LoginRequest {
        private String username;
        private String password;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}

