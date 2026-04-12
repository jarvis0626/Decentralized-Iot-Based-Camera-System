package com.dics.dics_backend.Dto;

import com.dics.dics_backend.Model.Device;

import java.util.stream.Collectors;

public class DeviceMapper {

    public static DeviceDto toDto(Device d) {

        DeviceDto dto = new DeviceDto();
        dto.setId(d.getId());
        dto.setIp(d.getIp());
        dto.setVendor(d.getVendor());
        dto.setManufacturer(d.getManufacturer());
        dto.setModel(d.getModel());
        dto.setFirmwareVersion(d.getFirmwareVersion());
        dto.setSerialNumber(d.getSerialNumber());
        dto.setRtspUrl(d.getRtspUrl());

        dto.setApproved(d.isApproved());
        dto.setCveCount(d.getCveCount());
        dto.setRiskScore(d.getRiskScore());
        dto.setRiskLevel(d.getRiskLevel());

        // Extract port numbers only
        if (d.getPorts() != null) {
            dto.setOpenPorts(
                    d.getPorts()
                            .stream()
                            .map(p -> p.getPort())
                            .collect(Collectors.toList())
            );
        }

        // Forward stored CVE IDs
        dto.setCveIds(d.getCveIds());

        dto.setGeoLat(d.getGeoLat());
        dto.setGeoLon(d.getGeoLon());
        dto.setFirstSeen(d.getFirstSeen());
        dto.setLastSeen(d.getLastSeen());

        return dto;
    }
}
