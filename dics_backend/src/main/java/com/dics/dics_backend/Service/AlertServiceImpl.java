package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Alert;
import com.dics.dics_backend.Repo.AlertRepo;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AlertServiceImpl implements AlertService {
    private final AlertRepo alertRepo;


    public AlertServiceImpl(AlertRepo alertRepo) {
        this.alertRepo = alertRepo;
    }


    public Alert createAlert(Alert alert) { return alertRepo.save(alert); }
    public List<Alert> getAll() { return alertRepo.findAll(); }
    public List<Alert> getByDevice(Long deviceId) { return alertRepo.findByDeviceId(deviceId); }
    public void acknowledge(Long id) {
        alertRepo.findById(id).ifPresent(a -> { a.setAcknowledged(true); alertRepo.save(a); });
    }
}
