package com.dics.dics_backend.Service;


import com.dics.dics_backend.Model.Alert;
import java.util.List;


public interface AlertService {
    Alert createAlert(Alert alert);
    List<Alert> getAll();
    List<Alert> getByDevice(Long deviceId);
    void acknowledge(Long id);
}