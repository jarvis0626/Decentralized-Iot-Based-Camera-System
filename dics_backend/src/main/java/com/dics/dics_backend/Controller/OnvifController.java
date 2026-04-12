package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Service.OnvifService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/onvif")
public class OnvifController {

    private final OnvifService onvifService;

    public OnvifController(OnvifService onvifService) {
        this.onvifService = onvifService;
    }

    // Run WS-Discovery and probe discovered cameras (may take ~3-6s)
    @GetMapping("/discover")
    public List<Device> discover() throws Exception {
        return onvifService.discoverCameras();
    }

    // Probe a given xaddr/ip with optional username/password
    @PostMapping("/probe")
    public Device probe(@RequestBody Map<String,String> body) throws Exception {
        String xaddr = body.get("xaddr");
        String user = body.get("username");
        String pass = body.get("password");
        if (xaddr == null) throw new IllegalArgumentException("xaddr is required");
        return onvifService.probeDevice(xaddr, user, pass);
    }
}
