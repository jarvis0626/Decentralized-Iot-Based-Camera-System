package com.dics.dics_backend.shodan.repo;

import com.dics.dics_backend.shodan.model.ScanFailure;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScanFailureRepository extends JpaRepository<ScanFailure, Long> {
}

