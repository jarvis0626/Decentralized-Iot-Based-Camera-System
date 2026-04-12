package com.dics.dics_backend.Util;

import com.dics.dics_backend.Dto.MLPredictionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Preprocessor for ML features.
 * Converts device metadata to feature vectors matching the training format.
 */
@Component
public class MLFeaturePreprocessor {

    private static final Logger logger = LoggerFactory.getLogger(MLFeaturePreprocessor.class);

    private List<String> featureNames;
    private List<String> classNames;
    private Map<String, Map<String, Integer>> categoricalMappings;

    @PostConstruct
    public void init() {
        try {
            loadFeatureNames();
            loadClassNames();
            loadCategoricalMappings();
            logger.info("ML Feature Preprocessor initialized. Features: {}, Classes: {}", 
                    featureNames.size(), classNames.size());
        } catch (Exception e) {
            logger.warn("Failed to load ML preprocessing artifacts. Using defaults. Error: {}", e.getMessage());
            initializeDefaults();
        }
    }

    private void loadFeatureNames() {
        // Try to load from classpath first
        try {
            Resource resource = new ClassPathResource("ml/features.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    // Simple JSON array parsing
                    content = content.trim().replace("[", "").replace("]", "").replace("\"", "");
                    featureNames = Arrays.asList(content.split(","));
                    logger.info("Loaded {} features from classpath", featureNames.size());
                    return;
                }
            }
        } catch (Exception e) {
            logger.debug("Could not load features from classpath: {}", e.getMessage());
        }

        // Fallback: generate default feature list based on model_predict.py
        initializeDefaultFeatures();
    }

    private void loadClassNames() {
        try {
            Resource resource = new ClassPathResource("ml/label_classes.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    content = content.trim().replace("[", "").replace("]", "").replace("\"", "");
                    classNames = Arrays.asList(content.split(","));
                    logger.info("Loaded {} class names from classpath", classNames.size());
                    return;
                }
            }
        } catch (Exception e) {
            logger.debug("Could not load class names from classpath: {}", e.getMessage());
        }

        // Default classes based on model_predict.py
        classNames = Arrays.asList("Benign", "PortScan", "DDOS", "C&C", "botnet");
    }

    private void loadCategoricalMappings() {
        categoricalMappings = new HashMap<>();
        // Categorical mappings would be loaded from cat_mappings.json if available
        // For now, we'll use simple encoding
    }

    private void initializeDefaultFeatures() {
        // Based on model_predict.py and parser.py, these are common Zeek features
        featureNames = new ArrayList<>(Arrays.asList(
                "ts", "duration", "orig_bytes", "resp_bytes", "missed_bytes",
                "orig_pkts", "orig_ip_bytes", "resp_pkts", "resp_ip_bytes",
                "id.orig_p", "id.resp_p", "bytes_ratio", "pkt_ratio",
                "hour_sin", "hour_cos"
        ));
        
        // Add device-specific features
        featureNames.addAll(Arrays.asList(
                "open_ports_count", "cve_count", "max_cvss_score", "firmware_age_days",
                "vendor_encoded", "model_encoded", "protocol_encoded", "service_encoded"
        ));
    }

    private void initializeDefaults() {
        initializeDefaultFeatures();
        classNames = Arrays.asList("Benign", "PortScan", "DDOS", "C&C", "botnet");
        categoricalMappings = new HashMap<>();
    }

    /**
     * Preprocess request into feature vectors.
     */
    public List<List<Double>> preprocess(MLPredictionRequest request) {
        List<Double> features = new ArrayList<>();

        // Time-based features (use current time if not provided)
        double ts = System.currentTimeMillis() / 1000.0;
        features.add(ts);
        
        double duration = request.getDurationSeconds() != null ? request.getDurationSeconds() : 0.0;
        features.add(duration);

        // Byte features
        long origBytes = request.getBytesSent() != null ? request.getBytesSent() : 0L;
        long respBytes = request.getBytesReceived() != null ? request.getBytesReceived() : 0L;
        features.add((double) origBytes);
        features.add((double) respBytes);
        features.add(0.0); // missed_bytes (not available)

        // Packet features
        long origPkts = request.getPacketsSent() != null ? request.getPacketsSent() : 0L;
        long respPkts = request.getPacketsReceived() != null ? request.getPacketsReceived() : 0L;
        features.add((double) origPkts);
        features.add((double) (origPkts * 40)); // orig_ip_bytes estimate
        features.add((double) respPkts);
        features.add((double) (respPkts * 40)); // resp_ip_bytes estimate

        // Port features
        int origPort = request.getPortList() != null && !request.getPortList().isEmpty() 
                ? request.getPortList().get(0) 
                : 0;
        int respPort = request.getPortList() != null && request.getPortList().size() > 1 
                ? request.getPortList().get(1) 
                : 0;
        features.add((double) origPort);
        features.add((double) respPort);

        // Derived features
        double bytesRatio = respBytes > 0 ? (origBytes + 1.0) / (respBytes + 1.0) : 1.0;
        double pktRatio = respPkts > 0 ? (origPkts + 1.0) / (respPkts + 1.0) : 1.0;
        features.add(bytesRatio);
        features.add(pktRatio);

        // Time-based cyclic features
        int hour = (int) ((ts % 86400) / 3600);
        features.add(Math.sin(2 * Math.PI * hour / 24.0));
        features.add(Math.cos(2 * Math.PI * hour / 24.0));

        // Device-specific features
        features.add((double) (request.getOpenPorts() != null ? request.getOpenPorts() : 0));
        features.add((double) (request.getCveCount() != null ? request.getCveCount() : 0));
        features.add(request.getMaxCvssScore() != null ? request.getMaxCvssScore() : 0.0);
        features.add((double) (request.getFirmwareAgeDays() != null ? request.getFirmwareAgeDays() : 0));

        // Categorical encodings (simple hash-based)
        features.add((double) encodeCategorical(request.getVendor()));
        features.add((double) encodeCategorical(request.getModel()));
        features.add((double) encodeCategorical(request.getProtocol()));
        features.add((double) encodeCategorical(request.getService()));

        // Ensure we have the right number of features
        while (features.size() < featureNames.size()) {
            features.add(0.0);
        }

        // Truncate if too many
        if (features.size() > featureNames.size()) {
            features = features.subList(0, featureNames.size());
        }

        return Collections.singletonList(features);
    }

    private int encodeCategorical(String value) {
        if (value == null || value.isEmpty()) {
            return 0;
        }
        // Simple hash-based encoding
        return Math.abs(value.hashCode()) % 1000;
    }

    public List<String> getClassNames() {
        return classNames != null ? classNames : Collections.emptyList();
    }

    public List<String> getFeatureNames() {
        return featureNames != null ? featureNames : Collections.emptyList();
    }
}

