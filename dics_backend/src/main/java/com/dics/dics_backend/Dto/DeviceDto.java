package com.dics.dics_backend.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeviceDto {
    private Long id;
    private String ip;
    private String vendor;
    private String manufacturer;
    private String model;
    private String firmwareVersion;
    private String serialNumber;
    private String rtspUrl;

    private Boolean approved;
    private Integer cveCount;
    private Double riskScore;
    private String riskLevel;

    private List<Integer> openPorts;
    private List<String> cveIds;

    private Double geoLat;
    private Double geoLon;
    private LocalDateTime firstSeen;
    private LocalDateTime lastSeen;
}
