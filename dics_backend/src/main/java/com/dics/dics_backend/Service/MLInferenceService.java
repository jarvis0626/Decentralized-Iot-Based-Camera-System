package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.MLPredictionRequest;
import com.dics.dics_backend.Dto.MLPredictionResponse;

/**
 * Service for ML model inference via TensorFlow Serving.
 */
public interface MLInferenceService {
    
    /**
     * Check if TensorFlow Serving is available and ready.
     * 
     * @return true if TF Serving is ready, false otherwise
     */
    boolean isModelAvailable();
    
    /**
     * Perform ML prediction on device metadata.
     * 
     * @param request Prediction request with device features
     * @return Prediction response with CVE predictions, confidence scores, and recommendations
     * @throws Exception if prediction fails
     */
    MLPredictionResponse predict(MLPredictionRequest request) throws Exception;
    
    /**
     * Warm up the model by running a test prediction.
     * This helps reduce cold start latency.
     * 
     * @throws Exception if warmup fails
     */
    void warmup() throws Exception;
}

