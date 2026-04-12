package com.dics.dics_backend.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Device entity — merged version.
 * Keeps existing fields and adds ports, cveIds, snapshots, timestamps and geo fields.
 * Uses @ElementCollection for embedded PortInfo to avoid needing a separate Port entity.
 */
@Entity
@Table(name = "device")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // --- existing fields (preserved names) ---
    @Column(unique = true)
    private String ip;
    private String vendor;
    private String manufacturer;    // ONVIF manufacturer (e.g., Hikvision)
    private String model;
    private String firmwareVersion; // ONVIF firmware
    private String serialNumber;    // ONVIF serial
    private String macAddress;
    private String rtspUrl;

    private Integer firmwareAgeDays;
    private Integer cveCount;
    private Double riskScore;
    private String riskLevel;
    private boolean approved = false;

    // --- added fields ---
    private Double geoLat;
    private Double geoLon;

    private LocalDateTime firstSeen;
    private LocalDateTime lastSeen;

    // --- scan source tracking ---
    @Column(name = "source", length = 32)
    private String source; // "shodan" | "global"

    @Column(name = "scan_time")
    private LocalDateTime scanTime;

    // --- Shodan metadata (stored as JSON string) ---
    @Column(name = "shodan_metadata", columnDefinition = "TEXT")
    private String shodanMetadata; // JSON string with Shodan-specific metadata

    // --- WHOIS metadata (stored as JSON string) ---
    @Column(name = "whois_metadata", columnDefinition = "TEXT")
    private String whoisMetadata; // JSON string with WHOIS information (org, country, ASN, etc.)

    /**
     * Ports discovered for this device. Using ElementCollection avoids requiring a separate Port entity.
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "device_ports", joinColumns = @JoinColumn(name = "device_id"))
    private List<PortInfo> ports = new ArrayList<>();

    /**
     * List of CVE IDs associated with this device (simple strings).
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "device_cves", joinColumns = @JoinColumn(name = "device_id"))
    @Column(name = "cve_id")
    private List<String> cveIds = new ArrayList<>();

    /**
     * Filenames of snapshots saved for this device (e.g. snapshots/...)
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "device_snapshots", joinColumns = @JoinColumn(name = "device_id"))
    @Column(name = "snapshot_file")
    private List<String> snapshots = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (firstSeen == null) firstSeen = LocalDateTime.now();
        lastSeen = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        lastSeen = LocalDateTime.now();
    }

    // ---- helpers ----
    public void addPort(PortInfo p) {
        if (ports == null) ports = new ArrayList<>();
        ports.add(p);
    }

    public void addSnapshot(String filename) {
        if (snapshots == null) snapshots = new ArrayList<>();
        snapshots.add(filename);
    }

    // ---- embeddable port info ----
    @Embeddable
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PortInfo {
        @Column(name = "port_num")
        private Integer port;
        private String protocol;
        private String service;
        @Column(length = 1000)
        private String banner;
    }

    @Override
    public String toString() {
        return "Device{" +
                "id=" + id +
                ", ip='" + ip + '\'' +
                ", vendor='" + vendor + '\'' +
                ", model='" + model + '\'' +
                ", firmwareAgeDays=" + firmwareAgeDays +
                ", cveCount=" + cveCount +
                ", riskScore=" + riskScore +
                ", riskLevel='" + riskLevel + '\'' +
                ", approved=" + approved +
                '}';
    }
}
