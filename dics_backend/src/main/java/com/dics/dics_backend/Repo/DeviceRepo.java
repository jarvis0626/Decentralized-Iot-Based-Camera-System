package com.dics.dics_backend.Repo;

import com.dics.dics_backend.Model.Device;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceRepo extends JpaRepository<Device, Long> {
    Optional<Device> findByIp(String ip);
    
    // Find all devices with the same IP (handles duplicates)
    List<Device> findAllByIp(String ip);
    
    // Find first device by IP (handles duplicates by taking the first one)
    default Optional<Device> findFirstByIp(String ip) {
        List<Device> devices = findAllByIp(ip);
        return devices.isEmpty() ? Optional.empty() : Optional.of(devices.get(0));
    }
}
