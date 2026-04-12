package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import java.util.List;

public interface NmapService {
    List<Device> scanTarget(String target) throws Exception; // target can be "192.168.1.0/24" or "203.0.113.45"
}
