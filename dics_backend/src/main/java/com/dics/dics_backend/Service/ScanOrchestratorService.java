package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Cve;
import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Util.RiskCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * ScanOrchestratorService - Orchestrates full network scans combining Masscan + Nmap + ONVIF + CVE mapping.
 */
@Service
public class ScanOrchestratorService {

    private static final Logger logger = LoggerFactory.getLogger(ScanOrchestratorService.class);

    private final MasscanService masscanService;
    private final NmapService nmapService;
    private final OnvifService onvifService;
    private final CveService cveService;
    private final DeviceRepo deviceRepo;
    private final CctvVulnerabilityScannerService vulnerabilityScannerService;
    private final VulnerabilityAssessmentService vulnerabilityAssessmentService;

    public ScanOrchestratorService(
            MasscanService masscanService,
            NmapService nmapService,
            OnvifService onvifService,
            CveService cveService,
            DeviceRepo deviceRepo,
            CctvVulnerabilityScannerService vulnerabilityScannerService,
            VulnerabilityAssessmentService vulnerabilityAssessmentService
    ) {
        this.masscanService = masscanService;
        this.nmapService = nmapService;
        this.onvifService = onvifService;
        this.cveService = cveService;
        this.deviceRepo = deviceRepo;
        this.vulnerabilityScannerService = vulnerabilityScannerService;
        this.vulnerabilityAssessmentService = vulnerabilityAssessmentService;
    }

    /**
     * Full scan: Masscan (fast discovery) → Nmap (deep scan) → ONVIF probe → CVE mapping → Risk scoring.
     */
    public List<Device> fullScanCidr(String cidr) throws Exception {
        logger.info("Starting full scan for CIDR: {}", cidr);
        
        List<Device> result = new ArrayList<>();
        
        try {
            // 1) Fast discovery with Masscan
            logger.info("Step 1/5: Running Masscan for fast host discovery...");
            List<String> hosts = masscanService.findHosts(cidr, "80,554,443,8000-9000", "2000");
            logger.info("Masscan discovered {} hosts", hosts.size());
            
            if (hosts.isEmpty()) {
                logger.warn("No hosts discovered by Masscan. Trying Nmap directly...");
                // Fallback: try Nmap directly on the CIDR
                List<Device> nmapDevices = nmapService.scanTarget(cidr);
                for (Device d : nmapDevices) {
                    result.add(processDevice(d));
                }
                return result;
            }

            // 2) Nmap deep scan for each discovered host
            logger.info("Step 2/5: Running Nmap deep scan on {} hosts...", hosts.size());
            int processed = 0;
            for (String host : hosts) {
                try {
                    processed++;
                    if (processed % 10 == 0) {
                        logger.info("Processed {}/{} hosts", processed, hosts.size());
                    }
                    
                    List<Device> scanned = nmapService.scanTarget(host);
                    for (Device d : scanned) {
                        result.add(processDevice(d));
                    }
                } catch (Exception e) {
                    logger.warn("Failed to scan host {}: {}", host, e.getMessage());
                    // Continue with next host
                }
            }

            logger.info("Full scan completed. Total devices: {}", result.size());
            return result;

        } catch (Exception e) {
            logger.error("Full scan failed: {}", e.getMessage(), e);
            throw new Exception("Full scan failed: " + e.getMessage(), e);
        }
    }

    /**
     * Process a single device: persist, ONVIF probe, CVE mapping, risk scoring.
     */
    private Device processDevice(Device d) {
        try {
            // 3) Persist device
            Device saved = deviceRepo.save(d);

            // 4) If it looks like CCTV / ONVIF port, probe it
            boolean hasOnvifPort = saved.getPorts() != null && saved.getPorts().stream()
                    .anyMatch(p -> p != null && (p.getPort() == 80 || p.getPort() == 554 || p.getPort() == 8999));
            
            if (hasOnvifPort) {
                try {
                    logger.debug("Probing ONVIF for device: {}", saved.getIp());
                    Device onvif = onvifService.probeDevice("http://" + saved.getIp() + "/onvif/device_service");
                    // Merge ONVIF extras into saved
                    if (onvif.getModel() != null) saved.setModel(onvif.getModel());
                    if (onvif.getVendor() != null) saved.setVendor(onvif.getVendor());
                    if (onvif.getFirmwareVersion() != null) saved.setFirmwareVersion(onvif.getFirmwareVersion());
                    saved = deviceRepo.save(saved);
                } catch (Exception e) {
                    logger.debug("ONVIF probe failed for {}: {}", saved.getIp(), e.getMessage());
                }
            }

            // 5) CVE mapping + risk scoring
            try {
                logger.debug("Fetching CVEs for device: {}", saved.getIp());
                List<Cve> cves = cveService.fetchAndSaveCvesForDevice(saved);
                int cveCount = cves.size();
                Double maxCvss = cves.stream()
                        .map(Cve::getScore)
                        .filter(Objects::nonNull)
                        .max(Double::compareTo)
                        .orElse(null);

                int openPorts = saved.getPorts() != null ? saved.getPorts().size() : 0;
                double risk = RiskCalculator.computeRisk(openPorts, cveCount, maxCvss);
                saved.setRiskScore(risk);
                saved.setRiskLevel(RiskCalculator.level(risk));
                saved.setCveCount(cveCount);
                saved = deviceRepo.save(saved);
            } catch (Exception e) {
                logger.warn("CVE mapping failed for {}: {}", saved.getIp(), e.getMessage());
            }

            // 6) Comprehensive vulnerability assessment with ML model
            // Uses Masscan + Nmap data + ML model for false positive detection and risk analysis
            if (isCctvDevice(saved)) {
                try {
                    logger.info("Running comprehensive vulnerability assessment for CCTV device: {}", saved.getIp());
                    Map<String, Object> assessment = vulnerabilityAssessmentService.assessDevice(saved);
                    
                    // Update risk score based on ML analysis
                    if (assessment.containsKey("risk_analysis")) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> riskAnalysis = (Map<String, Object>) assessment.get("risk_analysis");
                        Integer finalRiskScore = ((Number) riskAnalysis.get("final_risk_score")).intValue();
                        String riskLevel = (String) riskAnalysis.get("risk_level");
                        
                        if (finalRiskScore > (saved.getRiskScore() != null ? saved.getRiskScore().intValue() : 0)) {
                            saved.setRiskScore((double) finalRiskScore);
                            saved.setRiskLevel(riskLevel);
                            
                            // Update CVE count from confirmed vulnerabilities
                            @SuppressWarnings("unchecked")
                            Map<String, Object> filteredResults = (Map<String, Object>) assessment.get("filtered_vulnerabilities");
                            @SuppressWarnings("unchecked")
                            List<Map<String, Object>> confirmedVulns = (List<Map<String, Object>>) filteredResults.get("confirmed_vulnerabilities");
                            saved.setCveCount(confirmedVulns.size());
                            
                            saved = deviceRepo.save(saved);
                            logger.info("Updated risk score to {} ({}), confirmed vulnerabilities: {}", 
                                finalRiskScore, riskLevel, confirmedVulns.size());
                        }
                    }
                } catch (Exception e) {
                    logger.warn("Vulnerability assessment failed for {}: {}", saved.getIp(), e.getMessage());
                }
            }

            return saved;
        } catch (Exception e) {
            logger.error("Failed to process device {}: {}", d.getIp(), e.getMessage(), e);
            return d; // Return original device if processing fails
        }
    }

    /**
     * Check if device is likely a CCTV camera.
     */
    private boolean isCctvDevice(Device device) {
        // Check if device has CCTV-related ports
        if (device.getPorts() != null) {
            boolean hasCctvPort = device.getPorts().stream()
                    .anyMatch(p -> p != null && p.getPort() != null && 
                            (p.getPort() == 554 || p.getPort() == 80 || p.getPort() == 8000 || p.getPort() == 8999));
            if (hasCctvPort) return true;
        }

        // Check vendor/manufacturer
        String vendor = device.getVendor() != null ? device.getVendor().toLowerCase() : "";
        String manufacturer = device.getManufacturer() != null ? device.getManufacturer().toLowerCase() : "";
        String model = device.getModel() != null ? device.getModel().toLowerCase() : "";
        
        return vendor.contains("hikvision") || vendor.contains("dahua") || vendor.contains("axis") ||
               manufacturer.contains("hikvision") || manufacturer.contains("dahua") || manufacturer.contains("axis") ||
               model.contains("camera") || model.contains("ipc") || model.contains("nvr") || model.contains("dvr");
    }
}
