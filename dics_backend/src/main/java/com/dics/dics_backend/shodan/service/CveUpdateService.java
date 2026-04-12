package com.dics.dics_backend.shodan.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

@Service
public class CveUpdateService {

    private static final Logger log = LoggerFactory.getLogger(CveUpdateService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${dics.cve.nvd-feed:}")
    private String nvdFeed;

    @Value("${dics.cve.osv-feed:}")
    private String osvFeed;

    public UpdateResult updateIndex() {
        try {
            if (nvdFeed != null && !nvdFeed.isBlank()) {
                return downloadAndStore(nvdFeed, "nvd-cache.json");
            }
            if (osvFeed != null && !osvFeed.isBlank()) {
                return downloadAndStore(osvFeed, "osv-cache.json");
            }
            // Fallback to bundled cve_data.json for offline/demo
            return copyBundled();
        } catch (Exception e) {
            log.error("CVE update failed: {}", e.getMessage(), e);
            return new UpdateResult(false, 0, e.getMessage());
        }
    }

    private UpdateResult downloadAndStore(String url, String filename) {
        try {
            ResponseEntity<String> resp = restTemplate.getForEntity(url, String.class);
            if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
                return new UpdateResult(false, 0, "remote feed returned " + resp.getStatusCode());
            }
            File out = new File("target/" + filename);
            out.getParentFile().mkdirs();
            Files.write(out.toPath(), resp.getBody().getBytes());
            int count = countEntries(resp.getBody());
            return new UpdateResult(true, count, "downloaded");
        } catch (Exception e) {
            return new UpdateResult(false, 0, e.getMessage());
        }
    }

    private UpdateResult copyBundled() {
        try (InputStream in = new ClassPathResource("cve_data.json").getInputStream()) {
            File out = new File("target/cve-cache.json");
            out.getParentFile().mkdirs();
            try (FileOutputStream fos = new FileOutputStream(out)) {
                in.transferTo(fos);
            }
            List<Map<String, Object>> parsed = mapper.readValue(out, new TypeReference<>() {});
            return new UpdateResult(true, parsed.size(), "bundled");
        } catch (Exception e) {
            return new UpdateResult(false, 0, e.getMessage());
        }
    }

    private int countEntries(String json) throws Exception {
        JsonNode node = mapper.readTree(json);
        if (node.isArray()) return node.size();
        if (node.has("vulnerabilities")) return node.path("vulnerabilities").size();
        return 0;
    }

    public record UpdateResult(boolean success, int entries, String message) {}
}

