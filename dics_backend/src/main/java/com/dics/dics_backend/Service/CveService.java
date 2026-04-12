package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Cve;
import com.dics.dics_backend.Model.Device;

import java.util.List;

public interface CveService {
    List<Cve> fetchAndSaveCvesForDevice(Device device) throws Exception;
    List<Cve> getCvesForDevice(Long deviceId);
}
