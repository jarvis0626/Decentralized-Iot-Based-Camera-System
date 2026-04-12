package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Service.DeviceService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DiscoveryController {

    private final DeviceService deviceService;

    public DiscoveryController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    // Main discovery trigger
    @GetMapping("/discover")
    public List<Device> discover() {
        return deviceService.discoverAndSaveDevices();
    }

    // Keep other endpoints (CRUD) elsewhere if needed
}
