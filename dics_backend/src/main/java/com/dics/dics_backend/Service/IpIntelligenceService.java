package com.dics.dics_backend.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for IP geolocation and ISP intelligence.
 * Uses ip-api.com (primary) with freeipapi.com fallback.
 */
@Service
public class IpIntelligenceService {

    private static final Logger logger = LoggerFactory.getLogger(IpIntelligenceService.class);

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, IpIntelligenceData> cache = new ConcurrentHashMap<>();

    @Value("${dics.cidr-intelligence.ip-api.primary:http://ip-api.com/json/{ip}?fields=status,message,country,countryCode,region,regionName,city,lat,lon,isp,org,as,asname}")
    private String ipApiPrimaryUrl;

    @Value("${dics.cidr-intelligence.ip-api.fallback:https://freeipapi.com/api/json/{ip}}")
    private String ipApiFallbackUrl;

    @Value("${dics.cidr-intelligence.ip-api.rate-limit-per-minute:45}")
    private int rateLimitPerMinute;

    private long lastApiCallTime = 0;
    private int apiCallCount = 0;
    private final long rateLimitWindowMs = 60000; // 1 minute

    /**
     * Get IP intelligence data (geolocation, ISP, ASN, etc.)
     */
    public IpIntelligenceData getIpIntelligence(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return null;
        }

        // Check cache first
        if (cache.containsKey(ipAddress)) {
            return cache.get(ipAddress);
        }

        // Skip private IPs
        if (isPrivateIp(ipAddress)) {
            logger.debug("Skipping private IP: {}", ipAddress);
            return null;
        }

        // Rate limiting
        enforceRateLimit();

        // Try primary API (ip-api.com)
        IpIntelligenceData data = lookupFromPrimaryApi(ipAddress);
        
        // Fallback to secondary API if primary fails
        if (data == null) {
            logger.debug("Primary API failed for {}, trying fallback", ipAddress);
            data = lookupFromFallbackApi(ipAddress);
        }

        // Cache result
        if (data != null) {
            cache.put(ipAddress, data);
        }

        return data;
    }

    private void enforceRateLimit() {
        long currentTime = System.currentTimeMillis();
        
        // Reset counter if window expired
        if (currentTime - lastApiCallTime > rateLimitWindowMs) {
            apiCallCount = 0;
            lastApiCallTime = currentTime;
        }

        // Wait if rate limit exceeded
        if (apiCallCount >= rateLimitPerMinute) {
            long waitTime = rateLimitWindowMs - (currentTime - lastApiCallTime);
            if (waitTime > 0) {
                try {
                    logger.debug("Rate limit reached, waiting {} ms", waitTime);
                    Thread.sleep(waitTime);
                    apiCallCount = 0;
                    lastApiCallTime = System.currentTimeMillis();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        apiCallCount++;
    }

    private IpIntelligenceData lookupFromPrimaryApi(String ipAddress) {
        try {
            String url = ipApiPrimaryUrl.replace("{ip}", ipAddress);
            String response = restTemplate.getForObject(url, String.class);
            
            if (response == null || response.isBlank()) {
                return null;
            }

            JsonNode json = objectMapper.readTree(response);
            
            // Check for error
            if (json.has("status") && "fail".equals(json.get("status").asText())) {
                logger.debug("ip-api.com returned error for {}: {}", ipAddress, 
                    json.has("message") ? json.get("message").asText() : "Unknown error");
                return null;
            }

            IpIntelligenceData data = new IpIntelligenceData();
            data.setCountry(json.path("country").asText(null));
            data.setCountryCode(json.path("countryCode").asText(null));
            data.setRegion(json.path("regionName").asText(null));
            data.setCity(json.path("city").asText(null));
            
            if (json.has("lat") && !json.get("lat").isNull()) {
                data.setLatitude(json.get("lat").asDouble());
            }
            if (json.has("lon") && !json.get("lon").isNull()) {
                data.setLongitude(json.get("lon").asDouble());
            }
            
            data.setIsp(json.path("isp").asText(null));
            data.setOrganization(json.path("org").asText(null));
            data.setAsn(json.path("as").asText(null));
            data.setAsName(json.path("asname").asText(null));

            return data;

        } catch (Exception e) {
            logger.debug("Primary API lookup failed for {}: {}", ipAddress, e.getMessage());
            return null;
        }
    }

    private IpIntelligenceData lookupFromFallbackApi(String ipAddress) {
        try {
            String url = ipApiFallbackUrl.replace("{ip}", ipAddress);
            String response = restTemplate.getForObject(url, String.class);
            
            if (response == null || response.isBlank()) {
                return null;
            }

            JsonNode json = objectMapper.readTree(response);
            
            IpIntelligenceData data = new IpIntelligenceData();
            data.setCountry(json.path("countryName").asText(null));
            data.setCountryCode(json.path("countryCode").asText(null));
            data.setRegion(json.path("regionName").asText(null));
            data.setCity(json.path("cityName").asText(null));
            
            if (json.has("latitude") && !json.get("latitude").isNull()) {
                data.setLatitude(json.get("latitude").asDouble());
            }
            if (json.has("longitude") && !json.get("longitude").isNull()) {
                data.setLongitude(json.get("longitude").asDouble());
            }
            
            data.setIsp(json.path("isp").asText(null));
            data.setOrganization(json.path("organization").asText(null));

            return data;

        } catch (Exception e) {
            logger.debug("Fallback API lookup failed for {}: {}", ipAddress, e.getMessage());
            return null;
        }
    }

    private boolean isPrivateIp(String ip) {
        if (ip == null) return true;
        return ip.startsWith("192.168.") || 
               ip.startsWith("10.") || 
               ip.startsWith("172.16.") || 
               ip.startsWith("172.17.") ||
               ip.startsWith("172.18.") ||
               ip.startsWith("172.19.") ||
               ip.startsWith("172.20.") ||
               ip.startsWith("172.21.") ||
               ip.startsWith("172.22.") ||
               ip.startsWith("172.23.") ||
               ip.startsWith("172.24.") ||
               ip.startsWith("172.25.") ||
               ip.startsWith("172.26.") ||
               ip.startsWith("172.27.") ||
               ip.startsWith("172.28.") ||
               ip.startsWith("172.29.") ||
               ip.startsWith("172.30.") ||
               ip.startsWith("172.31.") ||
               ip.startsWith("127.") ||
               ip.equals("localhost");
    }

    /**
     * Data class for IP intelligence information.
     */
    public static class IpIntelligenceData {
        private String country;
        private String countryCode;
        private String region;
        private String city;
        private Double latitude;
        private Double longitude;
        private String isp;
        private String organization;
        private String asn;
        private String asName;

        // Getters and setters
        public String getCountry() { return country; }
        public void setCountry(String country) { this.country = country; }

        public String getCountryCode() { return countryCode; }
        public void setCountryCode(String countryCode) { this.countryCode = countryCode; }

        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }

        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }

        public Double getLatitude() { return latitude; }
        public void setLatitude(Double latitude) { this.latitude = latitude; }

        public Double getLongitude() { return longitude; }
        public void setLongitude(Double longitude) { this.longitude = longitude; }

        public String getIsp() { return isp; }
        public void setIsp(String isp) { this.isp = isp; }

        public String getOrganization() { return organization; }
        public void setOrganization(String organization) { this.organization = organization; }

        public String getAsn() { return asn; }
        public void setAsn(String asn) { this.asn = asn; }

        public String getAsName() { return asName; }
        public void setAsName(String asName) { this.asName = asName; }
    }
}

