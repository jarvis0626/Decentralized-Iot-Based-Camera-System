package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.MLPredictionRequest;
import com.dics.dics_backend.Dto.MLPredictionResponse;
import com.dics.dics_backend.Util.MLFeaturePreprocessor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.*;

/**
 * Implementation of ML inference service using TensorFlow Serving REST API.
 */
@Service
public class MLInferenceServiceImpl implements MLInferenceService {

    private static final Logger logger = LoggerFactory.getLogger(MLInferenceServiceImpl.class);

    private final WebClient webClient;
    private final MLFeaturePreprocessor preprocessor;
    private final ObjectMapper objectMapper;
    private final MLHealthMonitor healthMonitor;

    @Value("${dics.ml.tf-serving-url:http://localhost:8501}")
    private String tfServingUrl;

    @Value("${dics.ml.model-name:vuln_predictor}")
    private String modelName;

    @Value("${dics.ml.timeout-seconds:30}")
    private int timeoutSeconds;

    @Value("${dics.ml.warmup-enabled:true}")
    private boolean warmupEnabled;

    public MLInferenceServiceImpl(
            WebClient.Builder webClientBuilder,
            MLFeaturePreprocessor preprocessor,
            ObjectMapper objectMapper,
            MLHealthMonitor healthMonitor
    ) {
        this.preprocessor = preprocessor;
        this.objectMapper = objectMapper;
        this.healthMonitor = healthMonitor;
        this.webClient = webClientBuilder
                .baseUrl(tfServingUrl != null ? tfServingUrl : "http://localhost:8501")
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public boolean isModelAvailable() {
        // Use cached status from health monitor for fast response
        // This ensures frontend gets immediate, accurate status
        return healthMonitor.isModelAvailable();
    }

    @Override
    public MLPredictionResponse predict(MLPredictionRequest request) throws Exception {
        logger.info("Starting ML prediction for device: {}", request.getDeviceId());

        try {
            // Step 1: Preprocess features
            List<List<Double>> featureVectors = preprocessor.preprocess(request);
            if (featureVectors.isEmpty()) {
                throw new IllegalArgumentException("No features extracted from request");
            }

            logger.debug("Preprocessed {} feature vectors", featureVectors.size());

            // Step 2: Prepare TensorFlow Serving request
            Map<String, Object> tfRequest = new HashMap<>();
            tfRequest.put("instances", featureVectors);

            String requestBody = objectMapper.writeValueAsString(tfRequest);
            logger.debug("TF Serving request body size: {} bytes", requestBody.length());

            // Step 3: Call TensorFlow Serving
            String responseBody = webClient.post()
                    .uri("/v1/models/{modelName}:predict", modelName)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .retryWhen(Retry.fixedDelay(2, Duration.ofSeconds(1))
                            .filter(throwable -> throwable instanceof WebClientResponseException
                                    && ((WebClientResponseException) throwable).getStatusCode().is5xxServerError()))
                    .block();

            if (responseBody == null) {
                throw new RuntimeException("Empty response from TensorFlow Serving");
            }

            logger.debug("TF Serving response received, size: {} bytes", responseBody.length());

            // Step 4: Parse response
            JsonNode responseJson = objectMapper.readTree(responseBody);
            JsonNode predictionsNode = responseJson.get("predictions");
            JsonNode probabilitiesNode = responseJson.get("probabilities");

            if (predictionsNode == null || !predictionsNode.isArray()) {
                throw new RuntimeException("Invalid response format: missing predictions array");
            }

            // Step 5: Process predictions
            List<MLPredictionResponse.PredictionResult> results = new ArrayList<>();
            List<String> classNames = preprocessor.getClassNames();

            for (int i = 0; i < predictionsNode.size(); i++) {
                int predictedClass = predictionsNode.get(i).asInt();
                JsonNode probsNode = probabilitiesNode != null && probabilitiesNode.isArray() 
                        ? probabilitiesNode.get(i) 
                        : null;

                // Extract probabilities
                Map<String, Double> probabilities = new LinkedHashMap<>();
                if (probsNode != null && probsNode.isArray()) {
                    for (int j = 0; j < probsNode.size(); j++) {
                        String className = j < classNames.size() ? classNames.get(j) : "class_" + j;
                        double prob = probsNode.get(j).asDouble();
                        probabilities.put(className, prob);
                    }
                }

                // Get top prediction
                String predictedLabel = predictedClass < classNames.size() 
                        ? classNames.get(predictedClass) 
                        : "class_" + predictedClass;
                double confidence = probabilities.getOrDefault(predictedLabel, 0.0);

                // Get top-k predictions
                List<MLPredictionResponse.TopPrediction> topK = new ArrayList<>();
                probabilities.entrySet().stream()
                        .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                        .limit(5)
                        .forEach(entry -> topK.add(new MLPredictionResponse.TopPrediction(
                                entry.getKey(),
                                entry.getValue()
                        )));

                // Generate recommendations
                List<String> recommendations = generateRecommendations(predictedLabel, confidence);

                results.add(new MLPredictionResponse.PredictionResult(
                        predictedLabel,
                        confidence,
                        topK,
                        recommendations
                ));
            }

            logger.info("ML prediction completed. Predicted: {} (confidence: {})", 
                    results.get(0).getPredictedLabel(), 
                    results.get(0).getConfidence());

            return new MLPredictionResponse(
                    true,
                    "Prediction successful",
                    results,
                    System.currentTimeMillis()
            );

        } catch (WebClientResponseException e) {
            String errorBody = e.getResponseBodyAsString();
            logger.error("TensorFlow Serving HTTP error: {} - Response body: {}", e.getStatusCode(), errorBody);
            
            // Try to extract error message from JSON response
            String errorMessage = "ML inference failed";
            if (errorBody != null && !errorBody.isEmpty()) {
                try {
                    JsonNode errorJson = objectMapper.readTree(errorBody);
                    if (errorJson.has("error")) {
                        errorMessage = errorJson.get("error").asText();
                        logger.error("Extracted error from ML service: {}", errorMessage);
                    }
                    if (errorJson.has("traceback")) {
                        logger.error("ML service traceback: {}", errorJson.get("traceback").asText());
                    }
                } catch (Exception parseEx) {
                    logger.warn("Could not parse error response as JSON: {}", errorBody);
                    errorMessage = errorBody.length() > 200 ? errorBody.substring(0, 200) + "..." : errorBody;
                }
            }
            
            throw new RuntimeException("ML inference failed: " + errorMessage, e);
        } catch (Exception e) {
            logger.error("ML prediction error", e);
            throw new Exception("ML prediction failed: " + e.getMessage(), e);
        }
    }

    @Override
    public void warmup() throws Exception {
        if (!warmupEnabled) {
            logger.info("Model warmup is disabled");
            return;
        }

        logger.info("Starting model warmup...");

        try {
            // Check if model is available
            if (!isModelAvailable()) {
                logger.warn("Model not available for warmup");
                return;
            }

            // Create a dummy request with minimal features
            MLPredictionRequest warmupRequest = new MLPredictionRequest();
            warmupRequest.setDeviceId("warmup-device");
            warmupRequest.setOpenPorts(0);
            warmupRequest.setCveCount(0);
            warmupRequest.setMaxCvssScore(0.0);
            warmupRequest.setFirmwareAgeDays(0);
            warmupRequest.setVendor("Unknown");
            warmupRequest.setModel("Unknown");

            // Run prediction
            predict(warmupRequest);

            logger.info("Model warmup completed successfully");
        } catch (Exception e) {
            logger.warn("Model warmup failed (non-critical): {}", e.getMessage());
            // Don't throw - warmup failure shouldn't prevent startup
        }
    }

    /**
     * Generate mitigation recommendations based on prediction.
     */
    private List<String> generateRecommendations(String predictedLabel, double confidence) {
        List<String> recommendations = new ArrayList<>();

        if (predictedLabel == null || predictedLabel.equalsIgnoreCase("Benign")) {
            recommendations.add("Device appears safe. Continue monitoring.");
            return recommendations;
        }

        // High confidence threat
        if (confidence >= 0.8) {
            recommendations.add("IMMEDIATE ACTION REQUIRED: High-confidence threat detected");
        }

        // Label-specific recommendations
        String labelLower = predictedLabel.toLowerCase();
        if (labelLower.contains("ddos") || labelLower.contains("flood")) {
            recommendations.add("Implement DDoS protection: rate limiting, traffic filtering");
            recommendations.add("Monitor network traffic patterns for anomalies");
            recommendations.add("Consider using a DDoS mitigation service");
        } else if (labelLower.contains("portscan") || labelLower.contains("scan")) {
            recommendations.add("Block suspicious IP addresses");
            recommendations.add("Review firewall rules and restrict unnecessary ports");
            recommendations.add("Enable intrusion detection system (IDS)");
        } else if (labelLower.contains("c&c") || labelLower.contains("botnet") || labelLower.contains("backdoor")) {
            recommendations.add("CRITICAL: Device may be compromised. Isolate immediately");
            recommendations.add("Perform full system scan and malware removal");
            recommendations.add("Review all network connections and processes");
            recommendations.add("Change all credentials and certificates");
        } else if (labelLower.contains("attack") || labelLower.contains("exploit")) {
            recommendations.add("Apply security patches immediately");
            recommendations.add("Review device logs for attack patterns");
            recommendations.add("Consider network segmentation");
        }

        // General recommendations
        if (confidence >= 0.6) {
            recommendations.add("Update firmware to latest version");
            recommendations.add("Review and strengthen access controls");
        }

        return recommendations;
    }
}

