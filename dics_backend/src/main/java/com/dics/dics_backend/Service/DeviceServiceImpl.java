package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Model.Device.PortInfo;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Util.NetworkUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * DeviceServiceImpl - wired to NmapService.scanTarget(...) and OnvifService.discoverCameras()
 *
 * Notes:
 * - Merges ONVIF-discovered Device objects into existing DB rows (match by IP).
 * - Keeps existing fields like 'approved' and 'snapshots' when merging.
 * - Uses a conservative merge: only overwrite DB fields when discovered value is non-null/non-blank.
 */
@Service
public class DeviceServiceImpl implements DeviceService {

    private static final Logger logger = LoggerFactory.getLogger(DeviceServiceImpl.class);

    private final DeviceRepo repo;
    private final NmapService nmapService;
    private final OnvifService onvifService;
    private final CveService cveService;

    @Value("${dics.discovery.default-target:}")
    private String defaultTarget;

    public DeviceServiceImpl(
            DeviceRepo repo,
            NmapService nmapService,
            OnvifService onvifService,
            CveService cveService
    ) {
        this.repo = repo;
        this.nmapService = nmapService;
        this.onvifService = onvifService;
        this.cveService = cveService;
    }

    @Override
    public List<Device> discoverAndSaveDevices() {
        String cidr = NetworkUtils.detectLocalCidr();
        if (cidr == null || cidr.isBlank()) {
            cidr = (defaultTarget != null && !defaultTarget.isBlank())
                    ? defaultTarget : "192.168.1.0/24";
        }
        logger.info("Auto-discovery: Detected CIDR: {}", cidr);
        return discoverCctvDevices(cidr, true);
    }

    @Override
    public List<Device> discoverManual(String target) {
        if (target == null || target.isBlank())
            throw new IllegalArgumentException("Target cannot be empty");
        logger.info("Manual discovery: Target: {}", target);
        return discoverCctvDevices(target, false);
    }

    // ----------------------------------------------------------
    //             CCTV-ONLY DISCOVERY PIPELINE
    // ----------------------------------------------------------
    @Transactional
    protected List<Device> discoverCctvDevices(String cidr, boolean useNmapFallback) {
        try {
            logger.info("🎯 Starting CCTV discovery for CIDR: {}", cidr);

            List<Device> discoveredCctv = new ArrayList<>();
            Set<String> discoveredIps = new HashSet<>();

            // 1) ONVIF discovery (primary method)
            List<Device> onvifDevices = Collections.emptyList();
            try {
                logger.info("🔎 Running ONVIF WS-Discovery...");
                onvifDevices = Optional.ofNullable(onvifService.discoverCameras())
                        .orElse(Collections.emptyList());
                logger.info("ONVIF discovered {} devices", onvifDevices.size());
            } catch (Exception e) {
                logger.warn("ONVIF discovery failed: {}", e.getMessage());
            }

            // Filter ONVIF devices to CCTV-only
            for (Device d : onvifDevices) {
                if (isCctvDevice(d) && d.getIp() != null && !d.getIp().isBlank()) {
                    discoveredCctv.add(d);
                    discoveredIps.add(d.getIp());
                }
            }

            logger.info("🎥 CCTV devices from ONVIF: {}", discoveredCctv.size());

            // 2) Nmap fallback if ONVIF found nothing (or if explicitly requested)
            if ((discoveredCctv.isEmpty() && useNmapFallback) || !useNmapFallback) {
                try {
                    logger.info("🔍 Running Nmap scan as {}...", useNmapFallback ? "fallback" : "primary method");
                    List<Device> nmapDevices = nmapService.scanTarget(cidr);
                    
                    for (Device d : nmapDevices) {
                        if (d.getIp() != null && !d.getIp().isBlank()) {
                            // Only add if not already discovered by ONVIF
                            if (!discoveredIps.contains(d.getIp())) {
                                // Check if it's a CCTV device
                                if (isCctvDevice(d)) {
                                    discoveredCctv.add(d);
                                    discoveredIps.add(d.getIp());
                                }
                            }
                        }
                    }
                    logger.info("Nmap discovered {} additional CCTV devices", nmapDevices.size());
                } catch (Exception e) {
                    logger.error("Nmap scan failed: {}", e.getMessage(), e);
                }
            }

            logger.info("🎥 Total CCTV devices discovered: {}", discoveredCctv.size());

            // 3) Merge discovered devices into DB entries, enrich and persist
            List<Device> toSave = new ArrayList<>();
            List<Device> allDbDevices = repo.findAll();

            for (Device discovered : discoveredCctv) {
                try {
                    String ip = discovered.getIp();
                    if (ip == null || ip.isBlank()) {
                        continue;
                    }

                    // Find existing by IP
                    Optional<Device> existingOpt = allDbDevices.stream()
                            .filter(db -> ip.equals(db.getIp()))
                            .findFirst();

                    Device target;
                    if (existingOpt.isPresent()) {
                        target = existingOpt.get();
                        mergeDiscoveredIntoExisting(target, discovered);
                    } else {
                        target = discovered;
                        if (target.getFirstSeen() == null) target.setFirstSeen(LocalDateTime.now());
                        target.setLastSeen(LocalDateTime.now());
                    }

                    // Enrich ports/vendor/model using nmap if not already enriched
                    if (target.getPorts() == null || target.getPorts().isEmpty()) {
                        try {
                            enrichWithPortsIfAvailable(target);
                        } catch (Exception e) {
                            logger.warn("Port enrichment failed for {}: {}", target.getIp(), e.getMessage());
                        }
                    }

                    // CVE fetch and persist
                    try {
                        cveService.fetchAndSaveCvesForDevice(target);
                    } catch (Exception ce) {
                        logger.warn("CVE fetch failed for {}: {}", target.getIp(), ce.getMessage());
                    }

                    toSave.add(target);

                } catch (Exception e) {
                    logger.error("Failed processing discovered device: {}", e.getMessage(), e);
                }
            }

            // 4) Save all merged/enriched devices
            List<Device> saved = repo.saveAll(toSave);
            logger.info("💾 Saved {} CCTV devices to database", saved.size());

            return saved;

        } catch (Exception e) {
            logger.error("CCTV discovery failed: {}", e.getMessage(), e);
            throw new RuntimeException("CCTV discovery failed: " + e.getMessage(), e);
        }
    }

    /**
     * Merge non-null/non-blank fields from discovered -> existing DB device.
     * Preserves fields like 'approved', snapshots, and created timestamps.
     */
    private void mergeDiscoveredIntoExisting(Device existing, Device discovered) {
        if (notBlank(discovered.getVendor())) existing.setVendor(discovered.getVendor());
        if (notBlank(discovered.getManufacturer())) existing.setManufacturer(discovered.getManufacturer());
        if (notBlank(discovered.getModel())) existing.setModel(discovered.getModel());
        if (notBlank(discovered.getFirmwareVersion())) existing.setFirmwareVersion(discovered.getFirmwareVersion());
        if (notBlank(discovered.getSerialNumber())) existing.setSerialNumber(discovered.getSerialNumber());
        if (notBlank(discovered.getMacAddress())) existing.setMacAddress(discovered.getMacAddress());

        // RTSP: prefer discovered if existing empty
        if (notBlank(discovered.getRtspUrl()) && (existing.getRtspUrl() == null || existing.getRtspUrl().isBlank())) {
            existing.setRtspUrl(discovered.getRtspUrl());
        }

        // Merge ports: add any new ports discovered (avoid duplicates)
        if (discovered.getPorts() != null && !discovered.getPorts().isEmpty()) {
            if (existing.getPorts() == null) existing.setPorts(new ArrayList<>());
            Set<String> seen = new HashSet<>();
            for (PortInfo p : existing.getPorts()) {
                seen.add(keyForPort(p));
            }
            for (PortInfo p : discovered.getPorts()) {
                if (p == null) continue;
                String k = keyForPort(p);
                if (!seen.contains(k)) {
                    existing.getPorts().add(p);
                    seen.add(k);
                }
            }
        }

        // Merge CVE IDs (append unique)
        if (discovered.getCveIds() != null && !discovered.getCveIds().isEmpty()) {
            if (existing.getCveIds() == null) existing.setCveIds(new ArrayList<>());
            Set<String> cset = new HashSet<>(existing.getCveIds());
            for (String cve : discovered.getCveIds()) {
                if (cve != null && !cve.isBlank() && !cset.contains(cve)) {
                    existing.getCveIds().add(cve);
                    cset.add(cve);
                }
            }
            existing.setCveCount(existing.getCveIds().size());
        }

        // Keep timestamps: firstSeen should remain earliest
        if (existing.getFirstSeen() == null && discovered.getFirstSeen() != null) {
            existing.setFirstSeen(discovered.getFirstSeen());
        }
        existing.setLastSeen(LocalDateTime.now());
    }

    private String keyForPort(PortInfo p) {
        String proto = p.getProtocol() == null ? "" : p.getProtocol().toLowerCase();
        String svc = p.getService() == null ? "" : p.getService().toLowerCase();
        String port = p.getPort() == null ? "0" : String.valueOf(p.getPort());
        return proto + "|" + svc + "|" + port;
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    /**
     * Attempt to enrich the provided device using nmapService.scanTarget(ip).
     */
    private void enrichWithPortsIfAvailable(Device d) {
        if (d == null || d.getIp() == null || d.getIp().isBlank()) return;

        // If ports are already present, skip
        if (d.getPorts() != null && !d.getPorts().isEmpty()) return;

        // Try calling nmapService.scanTarget for this single IP
        try {
            List<Device> results = nmapService.scanTarget(d.getIp());
            if (results != null && !results.isEmpty()) {
                Optional<Device> match = results.stream()
                        .filter(r -> r != null && d.getIp().equals(r.getIp()))
                        .findFirst();

                if (match.isPresent()) {
                    Device scanned = match.get();
                    // Copy ports if available
                    if (scanned.getPorts() != null && !scanned.getPorts().isEmpty()) {
                        if (d.getPorts() == null) d.setPorts(new ArrayList<>());
                        d.getPorts().clear();
                        d.getPorts().addAll(scanned.getPorts());
                    }
                    // Copy vendor/model if discovered by nmap
                    if (notBlank(scanned.getVendor()) && (d.getVendor() == null || d.getVendor().isBlank())) {
                        d.setVendor(scanned.getVendor());
                    }
                    if (notBlank(scanned.getModel()) && (d.getModel() == null || d.getModel().isBlank())) {
                        d.setModel(scanned.getModel());
                    }
                    return;
                }
            }
        } catch (Exception e) {
            logger.debug("Nmap enrichment failed for {}: {}", d.getIp(), e.getMessage());
        }

        // Demo fallback: add a default RTSP port for known camera vendors
        try {
            String vendor = Optional.ofNullable(d.getVendor()).orElse("").toLowerCase();
            boolean knownCameraBrand = vendor.contains("hik") || vendor.contains("dahua")
                    || vendor.contains("axis") || vendor.contains("uniview") || vendor.contains("bosch")
                    || vendor.contains("camera") || vendor.contains("honeywell");

            if (knownCameraBrand) {
                PortInfo rtsp = new PortInfo();
                rtsp.setPort(554);
                rtsp.setProtocol("tcp");
                rtsp.setService("rtsp");
                rtsp.setBanner("demo-rtsp");
                if (d.getPorts() == null) d.setPorts(new ArrayList<>());
                d.getPorts().add(rtsp);
            }
        } catch (Exception ex) {
            logger.debug("Fallback port enrichment failed for {}: {}", d.getIp(), ex.getMessage());
        }
    }

    // ----------------------------------------------------------
    //       CCTV IDENTIFICATION LOGIC
    // ----------------------------------------------------------
    private boolean isCctvDevice(Device d) {
        if (d == null) return false;

        boolean onvif = (d.getVendor() != null && !d.getVendor().isBlank())
                || (d.getModel() != null && !d.getModel().isBlank());

        boolean rtsp = false;
        if (d.getPorts() != null) {
            for (PortInfo p : d.getPorts()) {
                if (p != null && p.getService() != null && p.getService().toLowerCase().contains("rtsp")) {
                    rtsp = true;
                    break;
                }
                if (p != null && p.getBanner() != null &&
                        (p.getBanner().toLowerCase().contains("rtsp") || p.getBanner().toLowerCase().contains("camera"))) {
                    rtsp = true;
                    break;
                }
            }
        }

        String vendor = Optional.ofNullable(d.getVendor()).orElse("").toLowerCase();
        String model = Optional.ofNullable(d.getModel()).orElse("").toLowerCase();
        boolean brandMatch =
                vendor.contains("hik") ||
                        vendor.contains("dahua") ||
                        vendor.contains("axis") ||
                        vendor.contains("uniview") ||
                        vendor.contains("honeywell") ||
                        vendor.contains("bosch") ||
                        vendor.contains("camera") ||
                        model.contains("hik") ||
                        model.contains("dahua");

        return onvif || rtsp || brandMatch;
    }

    // ----------------------------------------------------------
    // CRUD
    // ----------------------------------------------------------
    @Override
    public List<Device> getAllDevices() {
        List<Device> devices = repo.findAll();
        // Ensure all devices have riskLevel calculated
        for (Device device : devices) {
            if (device.getRiskLevel() == null || device.getRiskLevel().isBlank()) {
                if (device.getRiskScore() != null) {
                    device.setRiskLevel(com.dics.dics_backend.Util.RiskCalculator.level(device.getRiskScore()));
                } else {
                    // Calculate risk if not set
                    int openPorts = device.getPorts() != null ? device.getPorts().size() : 0;
                    int cveCount = device.getCveCount() != null ? device.getCveCount() : 0;
                    double riskScore = com.dics.dics_backend.Util.RiskCalculator.computeRisk(openPorts, cveCount, null);
                    device.setRiskScore(riskScore);
                    device.setRiskLevel(com.dics.dics_backend.Util.RiskCalculator.level(riskScore));
                }
            }
        }
        return devices;
    }

    @Override
    public Device getDevice(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Device not found"));
    }

    @Override
    public Device save(Device device) {
        if (device.getFirstSeen() == null) device.setFirstSeen(LocalDateTime.now());
        device.setLastSeen(LocalDateTime.now());
        return repo.save(device);
    }

    @Override
    public List<Device> saveAll(List<Device> devices) {
        LocalDateTime now = LocalDateTime.now();
        for (Device d : devices) {
            if (d.getFirstSeen() == null) d.setFirstSeen(now);
            d.setLastSeen(now);
        }
        return repo.saveAll(devices);
    }

    @Override
    public void delete(Long id) {
        if (!repo.existsById(id)) throw new RuntimeException("Device not found");
        repo.deleteById(id);
    }
}
