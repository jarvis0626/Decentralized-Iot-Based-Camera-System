package com.dics.dics_backend.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Implementation of continuous monitoring service using FastAPI ML engine.
 */
@Service
public class MonitoringServiceImpl implements MonitoringService {

    private static final Logger logger = LoggerFactory.getLogger(MonitoringServiceImpl.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${dics.ml.fastapi-url:http://localhost:8000}")
    private String fastApiUrl;

    public MonitoringServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restTemplate = new RestTemplate();
    }

    @Override
    public Map<String, Object> startMonitoring(String rtspUrl, String interfaceName) throws Exception {
        logger.info("Starting continuous monitoring for RTSP stream: {}", rtspUrl);

        try {
            // Build URL with query parameters
            String url = fastApiUrl + "/monitor/start?rtsp_url=" + 
                    java.net.URLEncoder.encode(rtspUrl, "UTF-8");
            
            if (interfaceName != null && !interfaceName.trim().isEmpty()) {
                url += "&interface=" + java.net.URLEncoder.encode(interfaceName, "UTF-8");
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    requestEntity,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                logger.info("Monitoring started successfully");
                return response.getBody();
            } else {
                throw new RuntimeException("Failed to start monitoring: " + response.getStatusCode());
            }

        } catch (Exception e) {
            logger.error("Failed to start monitoring", e);
            throw new Exception("Failed to start monitoring: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> stopMonitoring() throws Exception {
        logger.info("Stopping continuous monitoring");

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    fastApiUrl + "/monitor/stop",
                    HttpMethod.POST,
                    requestEntity,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                logger.info("Monitoring stopped successfully");
                return response.getBody();
            } else {
                throw new RuntimeException("Failed to stop monitoring: " + response.getStatusCode());
            }

        } catch (Exception e) {
            logger.error("Failed to stop monitoring", e);
            throw new Exception("Failed to stop monitoring: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getMonitoringStatus() {
        logger.debug("Getting monitoring status");

        try {
            ResponseEntity<Map> response = restTemplate.exchange(
                    fastApiUrl + "/monitor/status",
                    HttpMethod.GET,
                    null,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            } else {
                Map<String, Object> errorStatus = new HashMap<>();
                errorStatus.put("active", false);
                errorStatus.put("error", true);
                errorStatus.put("message", "Failed to get monitoring status: " + response.getStatusCode());
                return errorStatus;
            }

        } catch (Exception e) {
            logger.error("Failed to get monitoring status", e);
            Map<String, Object> errorStatus = new HashMap<>();
            errorStatus.put("active", false);
            errorStatus.put("error", true);
            errorStatus.put("message", "Failed to connect to ML engine: " + e.getMessage());
            return errorStatus;
        }
    }
}

