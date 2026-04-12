package com.dics.dics_backend.shodan.repo;

import com.dics.dics_backend.shodan.model.ShodanDevice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ShodanDeviceRepository extends JpaRepository<ShodanDevice, UUID> {
    Optional<ShodanDevice> findFirstByIpAndSource(String ip, String source);
    Optional<ShodanDevice> findFirstByIp(String ip);
}

