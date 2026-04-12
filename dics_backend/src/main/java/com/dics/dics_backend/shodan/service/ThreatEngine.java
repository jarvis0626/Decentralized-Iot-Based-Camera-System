package com.dics.dics_backend.shodan.service;

import com.dics.dics_backend.shodan.model.ShodanDevice;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * ThreatEngine encapsulates banner parsing, CVE lookups, and threat scoring for
 * Shodan-enriched devices. The score is normalized to 0.0–1.0.
 *
 * Formula (documented for transparency):
 *  - portFactor        = min(open_port_count / 20, 1)
 *  - cveFactor         = min(max_cvss / 10, 1)
 *  - defaultCredsFlag  = 1 if banner hints at default creds, else 0
 *  - exposureFactor    = 1 for public IP, 0.2 for RFC1918/private
 *  - bannerKeywordFlag = 1 if banner contains risky keywords (RTSP/Embedded/default password)
 *  - recencyFactor     = 1 if seen within 24h, else 0.7 (stale)
 *
 *  threat_score = clamp(
 *      0.25 * portFactor +
 *      0.30 * cveFactor +
 *      0.15 * defaultCredsFlag +
 *      0.15 * exposureFactor +
 *      0.10 * bannerKeywordFlag +
 *      0.05 * recencyFactor,
 *      0, 1
 *  )
 */
@Service
public class ThreatEngine {

    private static final Logger log = LoggerFactory.getLogger(ThreatEngine.class);
    private static final List<String> DEFAULT_KEYWORDS = List.of("default password", "admin:admin", "root:root", "factory");
    private static final List<String> RISKY_KEYWORDS = List.of("rtsp", "camera", "dvr", "embedded", "shell", "telnet");

    private final ObjectMapper mapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${dics.threat.ml-endpoint:}")
    private String mlEndpoint;

    private final Map<String, List<String>> cveIndexCache = new ConcurrentHashMap<>();

    public ThreatResult assess(ShodanDevice device) {
        if (device == null) return ThreatResult.builder().threatScore(0).cves(List.of()).build();

        List<String> cves = device.getCveList() != null ? new ArrayList<>(device.getCveList()) : new ArrayList<>();
        Double maxCvss = null;

        // Lightweight CVE mapping from bundled index if none provided
        if (cves.isEmpty()) {
            cves.addAll(lookupCves(device.getVendor(), device.getProduct(), device.getModel()));
        }

        if (!cves.isEmpty()) {
            maxCvss = 8.5; // default assumption when CVE list present but no score
        }

        // Feature extraction for scoring
        int openPorts = device.getPorts() != null ? device.getPorts().size() : 0;
        boolean defaultCreds = containsKeyword(device.getBanners(), DEFAULT_KEYWORDS);
        boolean riskyBanner = containsKeyword(device.getBanners(), RISKY_KEYWORDS);
        boolean publicIp = isPublicIp(device.getIp());
        boolean recent = device.getLastSeen() == null ||
                device.getLastSeen().isAfter(java.time.OffsetDateTime.now().minusHours(24));

        double portFactor = Math.min(openPorts / 20.0, 1.0);
        double cveFactor = Math.min(maxCvss != null ? maxCvss / 10.0 : 0.0, 1.0);
        double defaultCredFactor = defaultCreds ? 1.0 : 0.0;
        double exposureFactor = publicIp ? 1.0 : 0.2;
        double bannerFactor = riskyBanner ? 1.0 : 0.0;
        double recencyFactor = recent ? 1.0 : 0.7;

        double rawScore = (0.25 * portFactor) +
                (0.30 * cveFactor) +
                (0.15 * defaultCredFactor) +
                (0.15 * exposureFactor) +
                (0.10 * bannerFactor) +
                (0.05 * recencyFactor);

        // Optional ML delta
        if (StringUtils.hasText(mlEndpoint)) {
            try {
                Double delta = callMlModel(device, rawScore);
                if (delta != null) rawScore += delta;
            } catch (Exception ex) {
                log.debug("ML hook failed, continuing without delta: {}", ex.getMessage());
            }
        }

        double threatScore = Math.max(0.0, Math.min(rawScore, 1.0));

        return ThreatResult.builder()
                .threatScore(threatScore)
                .cves(cves)
                .maxCvss(maxCvss)
                .defaultCreds(defaultCreds)
                .riskyBanner(riskyBanner)
                .build();
    }

    private boolean containsKeyword(Map<String, String> banners, List<String> keywords) {
        if (banners == null || banners.isEmpty()) return false;
        String haystack = banners.values().stream()
                .filter(Objects::nonNull)
                .map(String::toLowerCase)
                .collect(Collectors.joining(" "));
        return keywords.stream().anyMatch(k -> haystack.contains(k.toLowerCase()));
    }

    private boolean isPublicIp(String ip) {
        try {
            InetAddress addr = InetAddress.getByName(ip);
            return !(addr.isAnyLocalAddress() || addr.isLinkLocalAddress() || addr.isLoopbackAddress() || addr.isSiteLocalAddress());
        } catch (Exception e) {
            return true; // default to public if unknown
        }
    }

    private List<String> lookupCves(String vendor, String product, String model) {
        try {
            if (cveIndexCache.isEmpty()) {
                loadCveIndex();
            }
            String key = buildKey(vendor, product, model);
            return cveIndexCache.getOrDefault(key, List.of());
        } catch (Exception e) {
            log.debug("CVE lookup failed: {}", e.getMessage());
            return List.of();
        }
    }

    private String buildKey(String vendor, String product, String model) {
        return String.join("|",
                Optional.ofNullable(vendor).orElse("").toLowerCase(),
                Optional.ofNullable(product).orElse("").toLowerCase(),
                Optional.ofNullable(model).orElse("").toLowerCase());
    }

    private void loadCveIndex() {
        try (InputStream in = new ClassPathResource("cve_data.json").getInputStream()) {
            List<Map<String, Object>> idx = mapper.readValue(in, new TypeReference<>() {});
            for (Map<String, Object> entry : idx) {
                String vendor = ((String) entry.getOrDefault("vendor", "")).toLowerCase();
                String product = ((String) entry.getOrDefault("product", "")).toLowerCase();
                String model = ((String) entry.getOrDefault("model", "")).toLowerCase();
                String key = buildKey(vendor, product, model);
                List<String> cves = new ArrayList<>();
                Object vulns = entry.get("cves");
                if (vulns instanceof List<?> list) {
                    for (Object item : list) {
                        if (item != null) cves.add(item.toString());
                    }
                }
                cveIndexCache.put(key, cves);
            }
        } catch (Exception ex) {
            log.warn("Failed to load CVE index, continuing with empty cache: {}", ex.getMessage());
        }
    }

    private Double callMlModel(ShodanDevice device, double deterministicScore) {
        if (!StringUtils.hasText(mlEndpoint)) return null;
        Map<String, Object> payload = new HashMap<>();
        payload.put("ip", device.getIp());
        payload.put("ports", device.getPorts());
        payload.put("vendor", device.getVendor());
        payload.put("product", device.getProduct());
        payload.put("model", device.getModel());
        payload.put("deterministic_score", deterministicScore);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

        try {
            JsonNode response = restTemplate.postForObject(mlEndpoint, entity, JsonNode.class);
            if (response != null && response.has("risk_score_delta")) {
                return response.get("risk_score_delta").asDouble();
            }
        } catch (Exception e) {
            log.debug("ML predict call failed: {}", e.getMessage());
        }
        return null;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ThreatResult {
        private double threatScore;
        private List<String> cves;
        private Double maxCvss;
        private boolean defaultCreds;
        private boolean riskyBanner;
    }
}

