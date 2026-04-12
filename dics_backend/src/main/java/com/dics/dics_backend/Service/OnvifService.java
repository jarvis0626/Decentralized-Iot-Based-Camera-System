package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import java.util.List;

public interface OnvifService {

    // Discover cameras using WS-Discovery
    List<Device> discoverCameras() throws Exception;

    // Probe camera without authentication
    Device probeDevice(String xaddr) throws Exception;

    // Probe camera with optional authentication
    Device probeDevice(String xaddr, String username, String password) throws Exception;
}
