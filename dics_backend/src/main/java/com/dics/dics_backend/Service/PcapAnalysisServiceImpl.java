package com.dics.dics_backend.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.util.retry.Retry;

import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Implementation of PCAP analysis service using FastAPI ML engine.
 */
@Service
public class PcapAnalysisServiceImpl implements PcapAnalysisService {

    private static final Logger logger = LoggerFactory.getLogger(PcapAnalysisServiceImpl.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${dics.ml.fastapi-url:http://localhost:8000}")
    private String fastApiUrl;

    @Value("${dics.ml.pcap-timeout-seconds:600}")
    private int timeoutSeconds;

    public PcapAnalysisServiceImpl(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restTemplate = new RestTemplate();
        this.webClient = webClientBuilder
                .baseUrl(fastApiUrl != null ? fastApiUrl : "http://localhost:8000")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.MULTIPART_FORM_DATA_VALUE)
                .build();
    }

    @Override
    public Map<String, Object> analyzePcap(MultipartFile file, boolean detail) throws Exception {
        logger.info("Starting PCAP analysis for file: {} (detail: {})", file.getOriginalFilename(), detail);

        try {
            // Save uploaded file to temp location
            File tempFile = File.createTempFile("pcap_", ".pcap");
            try {
                file.transferTo(tempFile);

                // Prepare multipart form data
                MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
                body.add("file", new FileSystemResource(tempFile));

                // Build request with query parameters
                String url = "/detect/v2?detail=" + detail;

                // Use RestTemplate for multipart file upload
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.MULTIPART_FORM_DATA);

                HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

                ResponseEntity<Map> response = restTemplate.exchange(
                        fastApiUrl + url,
                        HttpMethod.POST,
                        requestEntity,
                        Map.class
                );

                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    logger.info("PCAP analysis completed successfully");
                    return response.getBody();
                } else {
                    throw new RuntimeException("PCAP analysis failed: " + response.getStatusCode());
                }

            } finally {
                // Clean up temp file
                if (tempFile.exists()) {
                    Files.delete(tempFile.toPath());
                }
            }

        } catch (WebClientResponseException e) {
            String errorBody = e.getResponseBodyAsString();
            logger.error("FastAPI HTTP error: {} - Response: {}", e.getStatusCode(), errorBody);
            
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", true);
            errorResponse.put("message", "PCAP analysis failed: " + e.getMessage());
            
            // Try to parse error from response
            if (errorBody != null && !errorBody.isEmpty()) {
                try {
                    Map<String, Object> errorJson = objectMapper.readValue(errorBody, Map.class);
                    errorResponse.put("details", errorJson);
                } catch (Exception parseEx) {
                    errorResponse.put("details", errorBody);
                }
            }
            
            throw new RuntimeException("PCAP analysis failed", e);
        } catch (Exception e) {
            logger.error("PCAP analysis error", e);
            throw new Exception("PCAP analysis failed: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getThreatsOnly(MultipartFile file) throws Exception {
        logger.info("Getting threats-only results for file: {}", file.getOriginalFilename());

        try {
            // Save uploaded file to temp location
            File tempFile = File.createTempFile("pcap_", ".pcap");
            try {
                file.transferTo(tempFile);

                // Prepare multipart form data
                MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
                body.add("file", new FileSystemResource(tempFile));

                // Use RestTemplate for multipart file upload
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.MULTIPART_FORM_DATA);

                HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

                ResponseEntity<Map> response = restTemplate.exchange(
                        fastApiUrl + "/threats",
                        HttpMethod.POST,
                        requestEntity,
                        Map.class
                );

                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    logger.info("Threats extraction completed successfully");
                    return response.getBody();
                } else {
                    throw new RuntimeException("Threats extraction failed: " + response.getStatusCode());
                }

            } finally {
                // Clean up temp file
                if (tempFile.exists()) {
                    Files.delete(tempFile.toPath());
                }
            }

        } catch (Exception e) {
            logger.error("Threats extraction error", e);
            throw new Exception("Threats extraction failed: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getPipelineStatus() {
        logger.debug("Checking ML engine pipeline status");

        try {
            ResponseEntity<Map> response = restTemplate.exchange(
                    fastApiUrl + "/status",
                    HttpMethod.GET,
                    null,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            } else {
                Map<String, Object> errorStatus = new HashMap<>();
                errorStatus.put("error", true);
                errorStatus.put("message", "Failed to get pipeline status: " + response.getStatusCode());
                return errorStatus;
            }

        } catch (Exception e) {
            logger.error("Failed to get pipeline status", e);
            Map<String, Object> errorStatus = new HashMap<>();
            errorStatus.put("error", true);
            errorStatus.put("message", "Failed to connect to ML engine: " + e.getMessage());
            return errorStatus;
        }
    }
}

