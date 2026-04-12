package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import java.util.List;

public interface DeviceService {
    List<Device> discoverAndSaveDevices();
    List<Device> discoverManual(String target);
    List<Device> getAllDevices();
    Device getDevice(Long id);
    Device save(Device device);
    List<Device> saveAll(List<Device> devices);
    void delete(Long id);
}

