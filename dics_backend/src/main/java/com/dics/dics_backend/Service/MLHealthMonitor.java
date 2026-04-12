package com.dics.dics_backend.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Background health monitor for ML model service.
 * Continuously checks model availability and caches status to ensure
 * frontend always gets accurate, fast responses.
 */
@Service
public class MLHealthMonitor {

    private static final Logger logger = LoggerFactory.getLogger(MLHealthMonitor.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${dics.ml.tf-serving-url:http://localhost:8501}")
    private String tfServingUrl;

    @Value("${dics.ml.model-name:vuln_predictor}")
    private String modelName;

    @Value("${dics.ml.health-check-interval-seconds:30}")
    private int healthCheckIntervalSeconds;

    @Value("${dics.ml.health-check-timeout-seconds:5}")
    private int healthCheckTimeoutSeconds;

    @Value("${dics.ml.health-check-enabled:true}")
    private boolean healthCheckEnabled;

    // Cached status
    private final AtomicBoolean isModelAvailable = new AtomicBoolean(false);
    private final AtomicReference<LocalDateTime> lastCheckTime = new AtomicReference<>(LocalDateTime.now());
    private final AtomicReference<LocalDateTime> lastSuccessTime = new AtomicReference<>(null);
    private final AtomicReference<String> lastError = new AtomicReference<>(null);
    private final AtomicReference<ModelMetadata> cachedMetadata = new AtomicReference<>(null);

    public MLHealthMonitor(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.webClient = webClientBuilder
                .baseUrl(tfServingUrl != null ? tfServingUrl : "http://localhost:8501")
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @PostConstruct
    public void init() {
        if (!healthCheckEnabled) {
            logger.info("ML Health Monitor is disabled. TensorFlow Serving health checks will be skipped.");
            return;
        }
        logger.info("Initializing ML Health Monitor for model: {} at {}", modelName, tfServingUrl);
        // Perform initial check immediately
        performHealthCheck();
    }

    /**
     * Scheduled health check - runs every configured interval.
     * Uses fixedDelay to ensure checks happen even if previous check takes time.
     */
    @Scheduled(fixedDelayString = "${dics.ml.health-check-interval-seconds:30}000")
    public void scheduledHealthCheck() {
        if (!healthCheckEnabled) {
            return; // Skip if disabled
        }
        performHealthCheck();
    }

    /**
     * Perform health check with retry logic.
     */
    private void performHealthCheck() {
        try {
            // Try health endpoint first (faster)
            boolean healthOk = checkHealthEndpoint();
            
            if (healthOk) {
                // If health is OK, try to get model info for metadata
                ModelMetadata metadata = fetchModelMetadata();
                if (metadata != null) {
                    cachedMetadata.set(metadata);
                }
                
                isModelAvailable.set(true);
                lastSuccessTime.set(LocalDateTime.now());
                lastError.set(null);
                lastCheckTime.set(LocalDateTime.now());
                
                logger.debug("ML model health check passed");
            } else {
                // Health endpoint failed, try model info endpoint as fallback
                boolean modelInfoOk = checkModelInfoEndpoint();
                isModelAvailable.set(modelInfoOk);
                lastCheckTime.set(LocalDateTime.now());
                
                if (!modelInfoOk) {
                    lastError.set("TensorFlow Serving not available (this is OK if you're only using PCAP analysis)");
                    // Only log at debug level to reduce noise - TensorFlow Serving is optional
                    logger.debug("TensorFlow Serving health check failed (optional service)");
                }
            }
        } catch (Exception e) {
            // Only log at debug level - TensorFlow Serving is optional
            logger.debug("TensorFlow Serving health check error (optional service): {}", e.getMessage());
            isModelAvailable.set(false);
            lastError.set("TensorFlow Serving not available (optional - PCAP analysis uses FastAPI ML engine)");
            lastCheckTime.set(LocalDateTime.now());
        }
    }

    /**
     * Check /health endpoint (fast check).
     */
    private boolean checkHealthEndpoint() {
        try {
            String response = webClient.get()
                    .uri("/health")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(healthCheckTimeoutSeconds))
                    .block();

            if (response != null) {
                JsonNode json = objectMapper.readTree(response);
                String status = json.has("status") ? json.get("status").asText() : null;
                boolean modelLoaded = json.has("model_loaded") ? json.get("model_loaded").asBoolean() : false;
                
                return "healthy".equalsIgnoreCase(status) && modelLoaded;
            }
            return false;
        } catch (Exception e) {
            logger.debug("Health endpoint check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Check /v1/models/{modelName} endpoint (more detailed).
     */
    private boolean checkModelInfoEndpoint() {
        try {
            String response = webClient.get()
                    .uri("/v1/models/{modelName}", modelName)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(healthCheckTimeoutSeconds))
                    .block();

            if (response != null && response.contains("AVAILABLE")) {
                return true;
            }
            return false;
        } catch (Exception e) {
            logger.debug("Model info endpoint check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Fetch model metadata for status reporting.
     */
    private ModelMetadata fetchModelMetadata() {
        try {
            String response = webClient.get()
                    .uri("/v1/models/{modelName}", modelName)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(healthCheckTimeoutSeconds))
                    .block();

            if (response != null) {
                JsonNode json = objectMapper.readTree(response);
                JsonNode modelVersionStatus = json.get("model_version_status");
                
                if (modelVersionStatus != null && modelVersionStatus.isArray() && modelVersionStatus.size() > 0) {
                    JsonNode firstVersion = modelVersionStatus.get(0);
                    String state = firstVersion.has("state") ? firstVersion.get("state").asText() : "UNKNOWN";
                    String version = firstVersion.has("version") ? firstVersion.get("version").asText() : "1";
                    
                    return new ModelMetadata(modelName, version, state, LocalDateTime.now());
                }
            }
        } catch (Exception e) {
            logger.debug("Failed to fetch model metadata: {}", e.getMessage());
        }
        return null;
    }

    /**
     * Get current cached status (thread-safe, fast).
     */
    public boolean isModelAvailable() {
        return isModelAvailable.get();
    }

    /**
     * Get comprehensive status information.
     */
    public MLHealthStatus getHealthStatus() {
        ModelMetadata metadata = cachedMetadata.get();
        
        return new MLHealthStatus(
                isModelAvailable.get(),
                lastCheckTime.get(),
                lastSuccessTime.get(),
                lastError.get(),
                metadata,
                tfServingUrl,
                modelName
        );
    }

    /**
     * Force immediate health check (for manual refresh).
     */
    public void forceHealthCheck() {
        logger.info("Forcing immediate ML health check");
        performHealthCheck();
    }

    /**
     * Model metadata holder.
     */
    public static class ModelMetadata {
        private final String modelName;
        private final String version;
        private final String state;
        private final LocalDateTime lastUpdated;

        public ModelMetadata(String modelName, String version, String state, LocalDateTime lastUpdated) {
            this.modelName = modelName;
            this.version = version;
            this.state = state;
            this.lastUpdated = lastUpdated;
        }

        public String getModelName() { return modelName; }
        public String getVersion() { return version; }
        public String getState() { return state; }
        public LocalDateTime getLastUpdated() { return lastUpdated; }
    }

    /**
     * Comprehensive health status.
     */
    public static class MLHealthStatus {
        private final boolean available;
        private final LocalDateTime lastCheck;
        private final LocalDateTime lastSuccess;
        private final String lastError;
        private final ModelMetadata metadata;
        private final String serviceUrl;
        private final String modelName;

        public MLHealthStatus(boolean available, LocalDateTime lastCheck, LocalDateTime lastSuccess,
                            String lastError, ModelMetadata metadata, String serviceUrl, String modelName) {
            this.available = available;
            this.lastCheck = lastCheck;
            this.lastSuccess = lastSuccess;
            this.lastError = lastError;
            this.metadata = metadata;
            this.serviceUrl = serviceUrl;
            this.modelName = modelName;
        }

        public boolean isAvailable() { return available; }
        public LocalDateTime getLastCheck() { return lastCheck; }
        public LocalDateTime getLastSuccess() { return lastSuccess; }
        public String getLastError() { return lastError; }
        public ModelMetadata getMetadata() { return metadata; }
        public String getServiceUrl() { return serviceUrl; }
        public String getModelName() { return modelName; }
    }
}

