package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.Cve;
import com.dics.dics_backend.Service.CveService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/cve")
public class CveController {

    private final CveService cveService;

    public CveController(CveService cveService) {
        this.cveService = cveService;
    }

    @GetMapping("/{deviceId}")
    public List<Cve> getCvesForDevice(@PathVariable Long deviceId) {
        return cveService.getCvesForDevice(deviceId);
    }
}

