package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;

import java.util.List;

public interface ArpScanService {
    /**
     * Returns a list of Devices discovered via ARP on the local network.
     * Implementations should set ip, macAddress (if possible) and vendor (if resolvable).
     */
    List<Device> scanArp(String cidr);
}
