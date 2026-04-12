package com.dics.dics_backend.shodan.repo;

import com.dics.dics_backend.shodan.model.ScanJob;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScanJobRepository extends JpaRepository<ScanJob, String> {
}

