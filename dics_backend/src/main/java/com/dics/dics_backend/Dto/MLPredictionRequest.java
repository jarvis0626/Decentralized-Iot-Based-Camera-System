package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * DTO for ML prediction request.
 * Contains device metadata and features for vulnerability prediction.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MLPredictionRequest {

    @NotBlank(message = "Device ID is required")
    @JsonProperty("device_id")
    private String deviceId;

    @JsonProperty("ip_address")
    private String ipAddress;

    @JsonProperty("vendor")
    private String vendor;

    @JsonProperty("model")
    private String model;

    @JsonProperty("firmware_version")
    private String firmwareVersion;

    @JsonProperty("firmware_age_days")
    private Integer firmwareAgeDays;

    @NotNull(message = "Open ports count is required")
    @JsonProperty("open_ports")
    private Integer openPorts;

    @NotNull(message = "CVE count is required")
    @JsonProperty("cve_count")
    private Integer cveCount;

    @JsonProperty("risk_score")
    private Double riskScore;

    @JsonProperty("max_cvss_score")
    private Double maxCvssScore;

    @JsonProperty("port_list")
    private List<Integer> portList;

    @JsonProperty("cve_ids")
    private List<String> cveIds;

    @JsonProperty("network_flows")
    private Integer networkFlows;

    @JsonProperty("bytes_sent")
    private Long bytesSent;

    @JsonProperty("bytes_received")
    private Long bytesReceived;

    @JsonProperty("packets_sent")
    private Long packetsSent;

    @JsonProperty("packets_received")
    private Long packetsReceived;

    @JsonProperty("duration_seconds")
    private Double durationSeconds;

    @JsonProperty("protocol")
    private String protocol;

    @JsonProperty("service")
    private String service;
}

