package com.dics.dics_backend.Repo;

import com.dics.dics_backend.Model.Finding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FindingRepo extends JpaRepository<Finding, UUID> {
    List<Finding> findByJobId(UUID jobId);
    List<Finding> findByDeviceId(Long deviceId);
}

