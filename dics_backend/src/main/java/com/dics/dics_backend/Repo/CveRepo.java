package com.dics.dics_backend.Repo;

import com.dics.dics_backend.Model.Cve;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CveRepo extends JpaRepository<Cve,Long> {

    List<Cve> findByDeviceId(Long deviceId);

    Optional<Cve> findByCveId(String cveId);

    // helpful for preventing near-duplicates by vendor/product
    Optional<Cve> findByCveIdAndVendorAndProduct(String cveId, String vendor, String product);

    // Optional helper: link device and cve via native query into a join table if you later add one.
    // (You can remove this if you don't use a separate join table.)
    @Modifying
    @Query(value = "INSERT INTO device_cve(device_id, cve_id) VALUES (:deviceId, (SELECT id FROM cve WHERE cve_id = :cveId)) ON CONFLICT DO NOTHING", nativeQuery = true)
    void linkDeviceCve(@Param("deviceId") Long deviceId, @Param("cveId") String cveId);
}
