package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Model.Device.PortInfo;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.hibernate.Hibernate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import java.net.UnknownHostException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;

import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * ShodanScanService - Unified service for Shodan scanning with enriched device objects.
 * Handles API calls, rate limiting, and device enrichment.
 */
@Service
public class ShodanScanService {

    private static final Logger logger = LoggerFactory.getLogger(ShodanScanService.class);
    private static final String SHODAN_API_BASE = "https://api.shodan.io/shodan/host/search";
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_RETRY_DELAY_MS = 1000;
    
    // Patterns for IP address and CIDR notation
    private static final Pattern IP_PATTERN = Pattern.compile(
        "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
    );
    private static final Pattern CIDR_PATTERN = Pattern.compile(
        "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)/([0-9]|[12][0-9]|3[0-2])$"
    );

    private final ObjectMapper mapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();
    private final DeviceRepo deviceRepo;
    private final CveService cveService;
    private final WebSocketEventService webSocketEventService;

    @Value("${SHODAN_API_KEY:${dics.shodan.api-key:}}")
    private String apiKey;
    
    @PostConstruct
    public void init() {
        logger.info("ShodanScanService initialized. API Key configured: {}", 
                (apiKey != null && !apiKey.isBlank()) ? "YES (length: " + apiKey.length() + ")" : "NO");
    }

    public ShodanScanService(
            DeviceRepo deviceRepo,
            CveService cveService,
            WebSocketEventService webSocketEventService
    ) {
        this.deviceRepo = deviceRepo;
        this.cveService = cveService;
        this.webSocketEventService = webSocketEventService;
    }

    /**
     * Scan Shodan with query and return enriched devices.
     * 
     * @param query Shodan query string (e.g., "port:554 country:IN"), IP address (e.g., "1.2.3.4"), 
     *              or CIDR notation (e.g., "1.2.3.0/24")
     * @param maxResults Maximum number of results to fetch
     * @return List of enriched Device objects
     */
    public List<Device> scan(String query, int maxResults) {
        if (apiKey == null || apiKey.isBlank()) {
            logger.warn("SHODAN_API_KEY not set, returning empty results");
            throw new IllegalStateException("SHODAN_API_KEY not set");
        }

        // Normalize query to handle IP addresses and CIDR notation
        String normalizedQuery = normalizeQuery(query);
        logger.debug("Normalized Shodan query: '{}' -> '{}'", query, normalizedQuery);

        List<Device> devices = new ArrayList<>();
        int page = 1;
        int fetched = 0;

        try {
            while (fetched < maxResults) {
                int pageSize = Math.min(100, maxResults - fetched); // Shodan max is 100 per page
                List<Device> pageDevices = fetchPageWithRetry(normalizedQuery, page, pageSize);
                
                if (pageDevices.isEmpty()) {
                    break; // No more results
                }

                for (Device device : pageDevices) {
                    if (fetched >= maxResults) break;
                    
                    try {
                        // Enrich and save device (each in its own transaction)
                        Device enriched = enrichAndSaveDevice(device);
                        if (enriched != null) {
                            devices.add(enriched);
                            
                            // Broadcast via WebSocket (both formats for compatibility)
                            webSocketEventService.broadcastDeviceFound(enriched);
                            webSocketEventService.broadcastScanResult("shodan", enriched);
                            
                            fetched++;
                        }
                    } catch (Exception e) {
                        logger.warn("Failed to save device {}: {}", device.getIp(), e.getMessage());
                        // Continue with next device instead of failing entire scan
                    }
                }

                if (pageDevices.size() < pageSize) {
                    break; // Last page
                }
                page++;
            }

            logger.info("Shodan scan completed: {} devices found", devices.size());
            return devices;

        } catch (Exception e) {
            logger.error("Shodan scan failed: {}", e.getMessage(), e);
            throw new RuntimeException("Shodan scan failed: " + e.getMessage(), e);
        }
    }

    /**
     * Fetch a page of results from Shodan with exponential backoff retry.
     */
    private List<Device> fetchPageWithRetry(String query, int page, int pageSize) {
        int retries = 0;
        long delay = INITIAL_RETRY_DELAY_MS;

        while (retries <= MAX_RETRIES) {
            try {
                // URL encode the query to handle special characters, spaces, etc.
                String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
                String url = String.format("%s?key=%s&query=%s&page=%d", 
                        SHODAN_API_BASE, apiKey, encodedQuery, page);
                
                String responseBody = restTemplate.getForObject(url, String.class);
                if (responseBody == null || responseBody.isBlank()) {
                    return Collections.emptyList();
                }

                JsonNode root = mapper.readTree(responseBody);
                JsonNode matches = root.path("matches");
                
                if (!matches.isArray()) {
                    return Collections.emptyList();
                }

                List<Device> devices = new ArrayList<>();
                for (JsonNode match : matches) {
                    Device device = parseShodanMatch(match);
                    if (device != null) {
                        devices.add(device);
                    }
                }

                return devices;

            } catch (HttpClientErrorException.TooManyRequests e) {
                retries++;
                if (retries > MAX_RETRIES) {
                    logger.error("Shodan rate limit exceeded after {} retries", MAX_RETRIES);
                    throw new RuntimeException("Shodan API rate limit exceeded. Please try again later.", e);
                }
                
                logger.warn("Shodan rate limit hit, retrying in {}ms (attempt {}/{})", delay, retries, MAX_RETRIES);
                try {
                    TimeUnit.MILLISECONDS.sleep(delay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted during retry delay", ie);
                }
                delay *= 2; // Exponential backoff

            } catch (HttpClientErrorException.Unauthorized e) {
                logger.error("Shodan API authentication failed - invalid API key");
                throw new IllegalStateException("Shodan API authentication failed. Please check your API key configuration.", e);
                
            } catch (HttpClientErrorException.Forbidden e) {
                logger.error("Shodan API access forbidden - API key may not have required permissions");
                throw new IllegalStateException("Shodan API access forbidden. Your API key may not have the required permissions.", e);
                
            } catch (HttpClientErrorException e) {
                logger.error("Shodan API client error (HTTP {}): {}", e.getStatusCode(), e.getMessage());
                throw new RuntimeException("Shodan API error (HTTP " + e.getStatusCode() + "): " + 
                    (e.getResponseBodyAsString() != null && !e.getResponseBodyAsString().isBlank() 
                        ? e.getResponseBodyAsString() : e.getMessage()), e);
                
            } catch (HttpServerErrorException e) {
                logger.error("Shodan API server error (HTTP {}): {}", e.getStatusCode(), e.getMessage());
                throw new RuntimeException("Shodan API server error (HTTP " + e.getStatusCode() + "). Please try again later.", e);
                
            } catch (ResourceAccessException e) {
                // Check for specific network errors
                Throwable cause = e.getCause();
                if (cause instanceof UnknownHostException) {
                    logger.error("Cannot resolve Shodan API hostname. Check your internet connection and DNS settings.");
                    throw new RuntimeException("Network error: Cannot connect to Shodan API. Please check your internet connection and DNS settings.", e);
                } else if (cause instanceof ConnectException) {
                    logger.error("Cannot connect to Shodan API. Connection refused.");
                    throw new RuntimeException("Network error: Cannot connect to Shodan API. The service may be unreachable or blocked by firewall.", e);
                } else if (cause instanceof SocketTimeoutException) {
                    logger.error("Connection to Shodan API timed out.");
                    throw new RuntimeException("Network error: Connection to Shodan API timed out. Please try again later.", e);
                } else {
                    logger.error("Network error accessing Shodan API: {}", e.getMessage(), e);
                    throw new RuntimeException("Network error: Cannot access Shodan API. " + 
                        (cause != null ? cause.getMessage() : e.getMessage()) + 
                        ". Please check your internet connection.", e);
                }
                
            } catch (Exception e) {
                logger.error("Unexpected error fetching Shodan page {}: {}", page, e.getMessage(), e);
                throw new RuntimeException("Shodan API error: " + e.getMessage(), e);
            }
        }

        return Collections.emptyList();
    }

    /**
     * Parse a Shodan match JSON into a Device object.
     */
    private Device parseShodanMatch(JsonNode match) {
        try {
            Device device = new Device();
            
            // Basic IP and location
            device.setIp(match.path("ip_str").asText(""));
            if (device.getIp().isBlank()) {
                return null; // Skip invalid entries
            }

            // Country
            String country = match.path("location").path("country_code").asText("");
            
            // Ports
            List<PortInfo> ports = new ArrayList<>();
            JsonNode portNode = match.path("port");
            if (portNode.isInt()) {
                int port = portNode.asInt();
                String protocol = match.path("transport").asText("tcp");
                String service = match.path("product").asText("");
                String banner = match.path("data").asText("");
                
                PortInfo portInfo = new PortInfo(port, protocol, service, banner);
                ports.add(portInfo);
            }

            // Product/Vendor
            String product = match.path("product").asText("");
            device.setModel(product);
            device.setVendor(match.path("org").asText("Unknown"));

            // CPE
            JsonNode cpeArray = match.path("cpe");
            String cpe = "";
            if (cpeArray.isArray() && cpeArray.size() > 0) {
                cpe = cpeArray.get(0).asText("");
            }

            // Location
            JsonNode location = match.path("location");
            if (location.has("latitude") && location.has("longitude")) {
                device.setGeoLat(location.path("latitude").asDouble());
                device.setGeoLon(location.path("longitude").asDouble());
            }

            // Vulnerabilities
            List<String> vulns = new ArrayList<>();
            JsonNode vulnArray = match.path("vulns");
            if (vulnArray.isObject()) {
                vulnArray.fields().forEachRemaining(entry -> {
                    String cveId = entry.getKey();
                    if (cveId.startsWith("CVE-")) {
                        vulns.add(cveId);
                    }
                });
            }

            device.setPorts(ports);
            device.setCveIds(vulns);
            device.setSource("shodan");
            device.setScanTime(LocalDateTime.now());

            // Store Shodan metadata as JSON
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("country", country);
            metadata.put("cpe", cpe);
            metadata.put("org", match.path("org").asText(""));
            metadata.put("isp", match.path("isp").asText(""));
            metadata.put("hostnames", match.path("hostnames"));
            metadata.put("os", match.path("os").asText(""));
            
            try {
                device.setShodanMetadata(mapper.writeValueAsString(metadata));
            } catch (Exception e) {
                logger.warn("Failed to serialize Shodan metadata: {}", e.getMessage());
            }

            return device;

        } catch (Exception e) {
            logger.warn("Failed to parse Shodan match: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Enrich device with CVEs and risk scoring, then save to database.
     * Each device save runs in its own transaction to prevent rollback of entire scan.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    private Device enrichAndSaveDevice(Device device) {
        try {
            // Check if device already exists (handle duplicates by taking first)
            Optional<Device> existing = deviceRepo.findFirstByIp(device.getIp());
            if (existing.isPresent()) {
                Device existingDevice = existing.get();
                // Initialize lazy collections within transaction
                Hibernate.initialize(existingDevice.getPorts());
                Hibernate.initialize(existingDevice.getCveIds());
                
                // Merge: update with Shodan data but preserve existing fields
                if (device.getGeoLat() != null) existingDevice.setGeoLat(device.getGeoLat());
                if (device.getGeoLon() != null) existingDevice.setGeoLon(device.getGeoLon());
                if (device.getModel() != null && !device.getModel().isBlank()) {
                    existingDevice.setModel(device.getModel());
                }
                if (device.getVendor() != null && !device.getVendor().isBlank()) {
                    existingDevice.setVendor(device.getVendor());
                }
                // Merge ports
                if (device.getPorts() != null) {
                    for (PortInfo port : device.getPorts()) {
                        boolean exists = existingDevice.getPorts().stream()
                                .anyMatch(p -> p.getPort().equals(port.getPort()));
                        if (!exists) {
                            existingDevice.addPort(port);
                        }
                    }
                }
                // Merge CVEs
                if (device.getCveIds() != null) {
                    for (String cveId : device.getCveIds()) {
                        if (!existingDevice.getCveIds().contains(cveId)) {
                            existingDevice.getCveIds().add(cveId);
                        }
                    }
                }
                existingDevice.setSource("shodan");
                existingDevice.setScanTime(LocalDateTime.now());
                if (device.getShodanMetadata() != null) {
                    existingDevice.setShodanMetadata(device.getShodanMetadata());
                }
                device = existingDevice;
            } else {
                device.setFirstSeen(LocalDateTime.now());
            }

            device.setLastSeen(LocalDateTime.now());

            // Fetch CVEs from NVD
            try {
                List<com.dics.dics_backend.Model.Cve> cves = cveService.fetchAndSaveCvesForDevice(device);
                int cveCount = cves.size();
                device.setCveCount(cveCount);
                
                // Update CVE IDs list
                if (device.getCveIds() == null) {
                    device.setCveIds(new ArrayList<>());
                }
                for (com.dics.dics_backend.Model.Cve cve : cves) {
                    if (cve.getCveId() != null && !device.getCveIds().contains(cve.getCveId())) {
                        device.getCveIds().add(cve.getCveId());
                    }
                }
            } catch (Exception e) {
                logger.warn("CVE enrichment failed for device {}: {}", device.getIp(), e.getMessage());
            }

            // Calculate risk score (basic implementation)
            int openPorts = device.getPorts() != null ? device.getPorts().size() : 0;
            int cveCount = device.getCveCount() != null ? device.getCveCount() : 0;
            double riskScore = calculateRiskScore(openPorts, cveCount);
            device.setRiskScore(riskScore);
            device.setRiskLevel(getRiskLevel(riskScore));

            // Save to database
            device = deviceRepo.save(device);
            
            // Initialize lazy collections before returning (for JSON serialization)
            Hibernate.initialize(device.getPorts());
            Hibernate.initialize(device.getCveIds());
            
            logger.debug("Saved Shodan device: {} ({} ports, {} CVEs, risk: {})", 
                    device.getIp(), openPorts, cveCount, riskScore);

            return device;

        } catch (Exception e) {
            logger.error("Failed to enrich and save device {}: {}", device.getIp(), e.getMessage(), e);
            return device;
        }
    }

    private double calculateRiskScore(int openPorts, int cveCount) {
        double score = 0.0;
        score += Math.min(openPorts * 5, 40); // Max 40 points for ports
        score += Math.min(cveCount * 10, 50); // Max 50 points for CVEs
        score += Math.random() * 10; // Small random component
        return Math.min(score, 100.0);
    }

    private String getRiskLevel(double score) {
        if (score >= 75) return "High";
        if (score >= 45) return "Medium";
        return "Low";
    }

    /**
     * Normalize query string to handle IP addresses and CIDR notation.
     * Shodan API accepts:
     * - Direct IP: "1.2.3.4"
     * - CIDR: "1.2.3.0/24" or "net:1.2.3.0/24"
     * - Regular query: "port:554 country:IN"
     * - Combined: "net:1.2.3.0/24 port:554"
     * 
     * @param query Original query string
     * @return Normalized query string for Shodan API
     */
    private String normalizeQuery(String query) {
        if (query == null || query.isBlank()) {
            return query;
        }
        
        String trimmed = query.trim();
        
        // Check if it's a pure IP address
        if (IP_PATTERN.matcher(trimmed).matches()) {
            logger.debug("Detected IP address in query: {}", trimmed);
            return trimmed; // Shodan accepts direct IP addresses
        }
        
        // Check if it's a pure CIDR notation
        if (CIDR_PATTERN.matcher(trimmed).matches()) {
            logger.debug("Detected CIDR notation in query: {}", trimmed);
            // Shodan accepts CIDR directly, but we can also use "net:" prefix
            // Using direct format as it's simpler and Shodan supports it
            return trimmed;
        }
        
        // Check if query contains IP or CIDR mixed with other filters
        // Example: "1.2.3.0/24 port:554" or "1.2.3.4 product:camera"
        String[] parts = trimmed.split("\\s+");
        boolean hasIpOrCidr = false;
        StringBuilder normalized = new StringBuilder();
        
        for (String part : parts) {
            if (IP_PATTERN.matcher(part).matches() || CIDR_PATTERN.matcher(part).matches()) {
                // Convert IP/CIDR to "net:" format when mixed with other filters
                if (!hasIpOrCidr) {
                    normalized.append("net:").append(part);
                    hasIpOrCidr = true;
                } else {
                    // Multiple IPs/CIDRs - append with space
                    normalized.append(" net:").append(part);
                }
            } else {
                // Regular query part (e.g., "port:554", "country:IN")
                if (normalized.length() > 0) {
                    normalized.append(" ");
                }
                normalized.append(part);
            }
        }
        
        // If we found IP/CIDR and formatted it, return the normalized version
        if (hasIpOrCidr) {
            return normalized.toString();
        }
        
        // Otherwise, it's a regular Shodan query string - return as-is
        return trimmed;
    }
}

