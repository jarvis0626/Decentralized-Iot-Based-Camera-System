package com.dics.dics_backend.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;

/**
 * Implementation of AI Agent service using HTTP calls to the FastAPI AI Agent.
 */
@Service
public class AIAgentServiceImpl implements AIAgentService {

    private static final Logger logger = LoggerFactory.getLogger(AIAgentServiceImpl.class);

    private final RestTemplate restTemplate;

    @Value("${dics.ai-agent.url:http://localhost:8002}")
    private String aiAgentUrl;

    public AIAgentServiceImpl() {
        this.restTemplate = new RestTemplate();
    }

    @Override
    public Map<String, Object> getAgentStatus() {
        try {
            String url = aiAgentUrl + "/status";
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (RestClientException e) {
            logger.error("Failed to get AI Agent status", e);
            return createErrorResponse("Status fetch failed", e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getThreatReports(Integer limit, Integer offset, 
                                                  String severity, String action, 
                                                  String attackType) {
        try {
            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(aiAgentUrl + "/api/reports");
            
            if (limit != null) builder.queryParam("limit", limit);
            if (offset != null) builder.queryParam("offset", offset);
            if (severity != null && !severity.isEmpty()) builder.queryParam("severity", severity);
            if (action != null && !action.isEmpty()) builder.queryParam("action", action);
            if (attackType != null && !attackType.isEmpty()) builder.queryParam("attack_type", attackType);
            
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                builder.toUriString(),
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (RestClientException e) {
            logger.error("Failed to get threat reports", e);
            return createErrorResponse("Reports fetch failed", e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getThreatReportById(String reportId) {
        try {
            String url = aiAgentUrl + "/api/reports/" + reportId;
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (RestClientException e) {
            logger.error("Failed to get threat report by ID: " + reportId, e);
            return createErrorResponse("Report fetch failed", e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getThreatReportByEventId(String eventId) {
        try {
            String url = aiAgentUrl + "/api/reports/event/" + eventId;
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (RestClientException e) {
            logger.error("Failed to get threat report by event ID: " + eventId, e);
            return createErrorResponse("Report fetch failed", e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getStatistics() {
        try {
            String url = aiAgentUrl + "/api/stats";
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (RestClientException e) {
            logger.error("Failed to get AI Agent statistics", e);
            return createErrorResponse("Statistics fetch failed", e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getConfiguration() {
        try {
            String url = aiAgentUrl + "/api/config";
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getBody();
        } catch (RestClientException e) {
            logger.error("Failed to get AI Agent configuration", e);
            return createErrorResponse("Configuration fetch failed", e.getMessage());
        }
    }

    @Override
    public boolean isHealthy() {
        try {
            String url = aiAgentUrl + "/health";
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<Map<String, Object>>() {}
            );
            return response.getStatusCode().is2xxSuccessful();
        } catch (RestClientException e) {
            logger.debug("AI Agent health check failed", e);
            return false;
        }
    }

    private Map<String, Object> createErrorResponse(String error, String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("error", error);
        response.put("message", message);
        response.put("available", false);
        return response;
    }
}

