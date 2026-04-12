package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Dto.SummaryDto;
import com.dics.dics_backend.Repo.CveRepo;
import com.dics.dics_backend.Repo.DeviceRepo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SummaryController {
    private final DeviceRepo deviceRepo;
    private final CveRepo cveRepo;

    public SummaryController(DeviceRepo deviceRepo, CveRepo cveRepo) {
        this.deviceRepo = deviceRepo;
        this.cveRepo = cveRepo;
    }

    @GetMapping("/summary")
    public SummaryDto summary() {
        try {
            SummaryDto s = new SummaryDto();
            s.totalDevices = deviceRepo.count();
            
            // Count high risk devices (riskScore > 75.0) - handle null risk scores safely
            s.highRiskCount = deviceRepo.findAll().stream()
                    .filter(d -> d.getRiskScore() != null && d.getRiskScore() > 75.0)
                    .count();
            
            s.totalCves = cveRepo.count();
            return s;
        } catch (Exception e) {
            // Log error and return safe defaults
            System.err.println("Error in summary endpoint: " + e.getMessage());
            e.printStackTrace();
            SummaryDto s = new SummaryDto();
            s.totalDevices = 0;
            s.highRiskCount = 0;
            s.totalCves = 0;
            return s;
        }
    }

}
