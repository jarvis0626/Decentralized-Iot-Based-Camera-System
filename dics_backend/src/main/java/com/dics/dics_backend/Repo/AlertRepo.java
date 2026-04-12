package com.dics.dics_backend.Repo;


import com.dics.dics_backend.Model.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;


public interface AlertRepo extends JpaRepository<Alert, Long> {
    List<Alert> findByDeviceId(Long deviceId);
}