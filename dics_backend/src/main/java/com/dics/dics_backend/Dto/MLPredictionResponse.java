package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for ML prediction response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MLPredictionResponse {

    @JsonProperty("success")
    private boolean success;

    @JsonProperty("message")
    private String message;

    @JsonProperty("predictions")
    private List<PredictionResult> predictions;

    @JsonProperty("timestamp")
    private long timestamp;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PredictionResult {
        @JsonProperty("predicted_label")
        private String predictedLabel;

        @JsonProperty("confidence")
        private double confidence;

        @JsonProperty("top_predictions")
        private List<TopPrediction> topPredictions;

        @JsonProperty("recommendations")
        private List<String> recommendations;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopPrediction {
        @JsonProperty("label")
        private String label;

        @JsonProperty("probability")
        private double probability;
    }
}

