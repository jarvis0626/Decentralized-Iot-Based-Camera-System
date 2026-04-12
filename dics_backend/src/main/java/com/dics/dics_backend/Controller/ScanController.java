package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Service.CveService;
import com.dics.dics_backend.Service.MasscanService;
import com.dics.dics_backend.Service.NmapService;
import com.dics.dics_backend.Service.OnvifService;
import com.dics.dics_backend.Service.ScanOrchestratorService;
import com.dics.dics_backend.Service.ShodanScanService;
import com.dics.dics_backend.Service.WhoisService;
import org.hibernate.Hibernate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * ScanController - Handles all network scanning operations.
 */
@RestController
@RequestMapping("/api/scan")
public class ScanController {
    
    private static final Logger logger = LoggerFactory.getLogger(ScanController.class);
    
    private final MasscanService masscanService;
    private final ScanOrchestratorService orchestrator;
    private final NmapService nmapService;
    private final ShodanScanService shodanScanService;
    private final OnvifService onvifService;
    private final CveService cveService;
    private final DeviceRepo deviceRepo;
    private final WhoisService whoisService;

    public ScanController(
            MasscanService masscanService, 
            ScanOrchestratorService orchestrator, 
            NmapService nmapService,
            ShodanScanService shodanScanService,
            OnvifService onvifService,
            CveService cveService,
            DeviceRepo deviceRepo,
            WhoisService whoisService
    ) {
        this.masscanService = masscanService;
        this.orchestrator = orchestrator;
        this.nmapService = nmapService;
        this.shodanScanService = shodanScanService;
        this.onvifService = onvifService;
        this.cveService = cveService;
        this.deviceRepo = deviceRepo;
        this.whoisService = whoisService;
    }

    /**
     * Nmap Deep Scan - Scans target with Nmap and returns discovered devices.
     * GET /api/scan/nmap?target=192.168.1.0/24
     */
    @GetMapping("/nmap")
    public ResponseEntity<?> nmapScan(@RequestParam String target) {
        try {
            logger.info("Nmap scan requested for target: {}", target);
            
            if (target == null || target.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("Target parameter is required"));
            }
            
            List<Device> devices = nmapService.scanTarget(target);
            logger.info("Nmap scan completed. Found {} devices", devices.size());
            
            return ResponseEntity.ok(devices);
            
        } catch (Exception e) {
            logger.error("Nmap scan failed for target {}: {}", target, e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(createErrorResponse("Nmap scan failed: " + e.getMessage()));
        }
    }

    /**
     * Masscan Fast Host Discovery - Quickly discovers hosts on network.
     * GET /api/scan/masscan/hosts?cidr=192.168.1.0/24&ports=80,554,443&rate=1000
     */
    @GetMapping("/masscan/hosts")
    public ResponseEntity<?> fastHosts(
            @RequestParam String cidr,
            @RequestParam(defaultValue = "80,443,554,8000-9000") String ports,
            @RequestParam(defaultValue = "1000") String rate
    ) {
        try {
            logger.info("Masscan scan requested for CIDR: {}, ports: {}, rate: {}", cidr, ports, rate);
            
            if (cidr == null || cidr.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("CIDR parameter is required"));
            }
            
            List<String> hosts = masscanService.findHosts(cidr, ports, rate);
            logger.info("Masscan scan completed. Found {} hosts", hosts.size());
            
            // Convert IPs to basic Device objects for frontend
            List<Device> devices = new ArrayList<>();
            for (String ip : hosts) {
                Device d = new Device();
                d.setIp(ip);
                d.setVendor("Unknown");
                d.setModel("Discovered by Masscan");
                devices.add(d);
            }
            
            return ResponseEntity.ok(devices);
            
        } catch (Exception e) {
            logger.error("Masscan scan failed for CIDR {}: {}", cidr, e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(createErrorResponse("Masscan scan failed: " + e.getMessage()));
        }
    }

    /**
     * Full Scan - Combines Masscan (fast discovery) + Nmap (deep scan) + ONVIF + CVE mapping.
     * POST /api/scan/full?cidr=192.168.1.0/24
     */
    @PostMapping("/full")
    public ResponseEntity<?> fullScan(@RequestParam String cidr) {
        try {
            logger.info("Full scan requested for CIDR: {}", cidr);
            
            if (cidr == null || cidr.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("CIDR parameter is required"));
            }
            
            List<Device> devices = orchestrator.fullScanCidr(cidr);
            logger.info("Full scan completed. Found {} devices", devices.size());
            
            return ResponseEntity.ok(devices);
            
        } catch (Exception e) {
            logger.error("Full scan failed for CIDR {}: {}", cidr, e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(createErrorResponse("Full scan failed: " + e.getMessage()));
        }
    }

    /**
     * Shodan Scan - Scans Shodan API and returns discovered devices.
     * POST /api/scan/shodan
     * Body: { "query": "port:554 country:IN", "max_results": 100 }
     * 
     * Query can be:
     * - Shodan query string: "port:554 country:IN"
     * - IP address: "1.2.3.4"
     * - CIDR notation: "1.2.3.0/24"
     * - Combined: "1.2.3.0/24 port:554" or "net:1.2.3.0/24 port:554"
     */
    @PostMapping("/shodan")
    public ResponseEntity<?> shodanScan(@RequestBody Map<String, Object> body) {
        try {
            String query = (String) body.getOrDefault("query", "port:554 product:camera");
            int maxResults = ((Number) body.getOrDefault("max_results", 100)).intValue();

            if (query == null || query.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("Query parameter is required"));
            }

            logger.info("Shodan scan requested: query={}, maxResults={}", query, maxResults);

            try {
                // Run scan synchronously and return devices
                List<Device> devices = shodanScanService.scan(query, maxResults);
                
                logger.info("Shodan scan completed: {} devices found", devices.size());
                
                // Initialize lazy collections before serialization
                for (Device device : devices) {
                    if (device != null) {
                        try {
                            Hibernate.initialize(device.getPorts());
                            Hibernate.initialize(device.getCveIds());
                        } catch (Exception e) {
                            logger.debug("Failed to initialize collections for device {}: {}", device.getIp(), e.getMessage());
                        }
                    }
                }
                
                return ResponseEntity.ok(devices);

            } catch (IllegalStateException e) {
                // Handle API key and authentication errors
                String message = e.getMessage();
                if (message != null && message.contains("SHODAN_API_KEY")) {
                    logger.error("SHODAN_API_KEY not set. Please set the environment variable.");
                    return ResponseEntity.status(503)
                            .body(createErrorResponse("SHODAN_API_KEY not configured. Please set the environment variable."));
                } else if (message != null && (message.contains("authentication") || message.contains("API key"))) {
                    logger.error("Shodan API authentication error: {}", message);
                    return ResponseEntity.status(401)
                            .body(createErrorResponse(message));
                }
                throw e;
            } catch (RuntimeException e) {
                // Handle network and API errors with better messages
                String message = e.getMessage();
                if (message != null && message.contains("Network error")) {
                    logger.error("Network error during Shodan scan: {}", message);
                    return ResponseEntity.status(503)
                            .body(createErrorResponse(message));
                } else if (message != null && message.contains("rate limit")) {
                    logger.error("Shodan API rate limit: {}", message);
                    return ResponseEntity.status(429)
                            .body(createErrorResponse(message));
                }
                throw e;
            }

        } catch (Exception e) {
            logger.error("Shodan scan failed: {}", e.getMessage(), e);
            // Extract the root cause message for better user feedback
            String errorMessage = e.getMessage();
            if (errorMessage == null || errorMessage.isBlank()) {
                errorMessage = "An unexpected error occurred during the Shodan scan.";
            }
            return ResponseEntity.status(500)
                    .body(createErrorResponse("Shodan scan failed: " + errorMessage));
        }
    }

    /**
     * Global Scan - Scans global IP ranges (or random ranges if none provided).
     * POST /api/scan/global
     * Body: { "targets": ["1.2.3.0/24", "4.5.6.0/24"], "ports": "80,443,554", "rate": 1000 }
     * If targets is empty, generates random global IP ranges for internet-wide scanning.
     */
    @PostMapping("/global")
    public ResponseEntity<?> globalScan(@RequestBody Map<String, Object> body) {
        try {
            // Parse request body with better error handling
            List<String> targets;
            try {
                @SuppressWarnings("unchecked")
                List<String> parsedTargets = (List<String>) body.getOrDefault("targets", Collections.emptyList());
                targets = parsedTargets;
            } catch (ClassCastException e) {
                logger.error("Invalid targets format in request body: {}", body.get("targets"));
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("Invalid targets format. Expected array of strings."));
            }

            String ports = (String) body.getOrDefault("ports", "80,443,554,8000-9000");
            int rate = ((Number) body.getOrDefault("rate", 1000)).intValue();

            logger.info("Global scan requested: targets={}, ports={}, rate={}", targets, ports, rate);

            // If no targets provided, generate random global IP ranges (like Shodan)
            if (targets == null || targets.isEmpty()) {
                logger.info("No targets provided - generating random global IP ranges for internet-wide scan");
                targets = generateRandomGlobalRanges(50); // Default to 50 random /24 ranges
                logger.info("Generated {} random global IP ranges for scanning", targets.size());
            }

            List<Device> allDevices = new ArrayList<>();
            Set<String> processedIps = new HashSet<>();
            int masscanErrors = 0;

            // Step 1: Fast discovery with Masscan
            List<String> discoveredHosts = new ArrayList<>();
            String masscanError = null;
            
            for (String target : targets) {
                if (target == null || target.isBlank()) {
                    logger.warn("Skipping empty target");
                    continue;
                }
                try {
                    logger.info("Running Masscan on target: {} with ports: {} at rate: {}", target, ports, rate);
                    List<String> hosts = masscanService.findHosts(target, ports, String.valueOf(rate));
                    logger.info("Masscan discovered {} hosts in {}", hosts.size(), target);
                    for (String host : hosts) {
                        if (host != null && !host.isBlank() && !processedIps.contains(host)) {
                            discoveredHosts.add(host);
                            processedIps.add(host);
                        }
                    }
                } catch (IllegalStateException e) {
                    // Masscan configuration error - return error immediately
                    masscanError = e.getMessage();
                    logger.error("Masscan configuration error: {}", masscanError);
                    break; // Stop trying other targets
                } catch (Exception e) {
                    masscanErrors++;
                    logger.error("Masscan failed for target {}: {}", target, e.getMessage(), e);
                    // Continue with other targets for other types of errors
                }
            }

            // If Masscan is not configured or not found, return error
            if (masscanError != null) {
                String errorMsg = "Masscan is not available: " + masscanError + 
                    ". Global scan requires Masscan to be installed. " +
                    "Please install Masscan and update the path in application.yml (dics.masscan.path), " +
                    "or use Shodan Scan instead which doesn't require local tools.";
                logger.error(errorMsg);
                return ResponseEntity.status(503)
                        .body(createErrorResponse(errorMsg));
            }

            logger.info("Masscan scan completed. Discovered {} unique hosts from {} targets ({} errors)", 
                    discoveredHosts.size(), targets.size(), masscanErrors);

            if (discoveredHosts.isEmpty()) {
                logger.warn("No hosts discovered by Masscan. This could mean:");
                logger.warn("  1. No devices are active on the specified ports in the target ranges");
                logger.warn("  2. Firewalls are blocking the scan");
                logger.warn("  3. The target ranges don't contain active devices");
                if (masscanErrors > 0) {
                    return ResponseEntity.status(500)
                            .body(createErrorResponse("Masscan scan failed for all targets. Please check Masscan configuration and network connectivity."));
                }
                return ResponseEntity.ok(Collections.emptyList());
            }

            logger.info("Total unique hosts discovered: {}", discoveredHosts.size());

            // Step 2: Nmap deep scan for each discovered host
            int processed = 0;
            int nmapErrors = 0;
            int enrichmentErrors = 0;
            
            for (String host : discoveredHosts) {
                try {
                    processed++;
                    if (processed % 10 == 0 || processed == 1) {
                        logger.info("Processing host {}/{}: {}", processed, discoveredHosts.size(), host);
                    }

                    List<Device> scanned = nmapService.scanTarget(host);
                    logger.debug("Nmap scan of {} found {} devices", host, scanned.size());
                    
                    for (Device device : scanned) {
                        if (device == null || device.getIp() == null) {
                            logger.warn("Skipping invalid device from host {}", host);
                            continue;
                        }
                        try {
                            // Enrich device
                            Device enriched = enrichAndSaveDevice(device);
                            if (enriched != null) {
                                allDevices.add(enriched);
                                Hibernate.initialize(enriched.getPorts());
                                Hibernate.initialize(enriched.getCveIds());
                                logger.debug("Successfully enriched and saved device: {}", enriched.getIp());
                            }
                        } catch (Exception e) {
                            enrichmentErrors++;
                            logger.warn("Failed to enrich device {}: {}", device.getIp(), e.getMessage(), e);
                        }
                    }
                } catch (Exception e) {
                    nmapErrors++;
                    logger.warn("Failed to scan host {}: {}", host, e.getMessage(), e);
                }
            }

            logger.info("Global scan completed: {} devices found from {} hosts scanned (Nmap errors: {}, Enrichment errors: {})", 
                    allDevices.size(), discoveredHosts.size(), nmapErrors, enrichmentErrors);
            
            if (allDevices.isEmpty() && discoveredHosts.size() > 0) {
                logger.warn("Hosts were discovered but no devices were created. This might indicate:");
                logger.warn("  1. Nmap couldn't identify device details");
                logger.warn("  2. Devices don't match expected patterns");
            }
            
            return ResponseEntity.ok(allDevices);

        } catch (Exception e) {
            logger.error("Global scan failed: {}", e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(createErrorResponse("Global scan failed: " + e.getMessage()));
        }
    }

    /**
     * Generate random global IP ranges for internet-wide scanning (like Shodan).
     * Excludes private IP ranges (RFC 1918) and reserved ranges.
     */
    private List<String> generateRandomGlobalRanges(int count) {
        List<String> ranges = new ArrayList<>();
        Random random = new Random();

        for (int i = 0; i < count; i++) {
            int octet1, octet2, octet3;

            do {
                octet1 = random.nextInt(256);
                octet2 = random.nextInt(256);
                octet3 = random.nextInt(256);
            } while (isPrivateRange(octet1, octet2, octet3));

            String cidr = String.format("%d.%d.%d.0/24", octet1, octet2, octet3);
            ranges.add(cidr);
        }

        return ranges;
    }

    /**
     * Check if IP range is private (RFC 1918) or reserved.
     */
    private boolean isPrivateRange(int octet1, int octet2, int octet3) {
        // 10.0.0.0/8
        if (octet1 == 10) return true;
        // 172.16.0.0/12
        if (octet1 == 172 && octet2 >= 16 && octet2 <= 31) return true;
        // 192.168.0.0/16
        if (octet1 == 192 && octet2 == 168) return true;
        // 127.0.0.0/8 (loopback)
        if (octet1 == 127) return true;
        // 0.0.0.0/8 (reserved)
        if (octet1 == 0) return true;
        // 169.254.0.0/16 (link-local)
        if (octet1 == 169 && octet2 == 254) return true;
        // 224.0.0.0/4 (multicast)
        if (octet1 >= 224 && octet1 <= 239) return true;
        // 240.0.0.0/4 (reserved)
        if (octet1 >= 240) return true;
        return false;
    }

    /**
     * Enrich device with ONVIF, CVEs, and save to database.
     */
    private Device enrichAndSaveDevice(Device device) {
        try {
            // Check if device already exists
            Optional<Device> existing = deviceRepo.findFirstByIp(device.getIp());
            if (existing.isPresent()) {
                Device existingDevice = existing.get();
                Hibernate.initialize(existingDevice.getPorts());
                Hibernate.initialize(existingDevice.getCveIds());
                // Merge new data
                if (device.getModel() != null && !device.getModel().isBlank()) {
                    existingDevice.setModel(device.getModel());
                }
                if (device.getVendor() != null && !device.getVendor().isBlank()) {
                    existingDevice.setVendor(device.getVendor());
                }
                device = existingDevice;
            } else {
                device.setFirstSeen(java.time.LocalDateTime.now());
            }

            device.setLastSeen(java.time.LocalDateTime.now());
            device.setSource("global");
            device.setScanTime(java.time.LocalDateTime.now());

            // ONVIF probe if applicable
            boolean hasOnvifPort = device.getPorts() != null && device.getPorts().stream()
                    .anyMatch(p -> p != null && (p.getPort() == 80 || p.getPort() == 554 || p.getPort() == 8999));
            if (hasOnvifPort) {
                try {
                    Device onvif = onvifService.probeDevice("http://" + device.getIp() + "/onvif/device_service");
                    if (onvif.getModel() != null) device.setModel(onvif.getModel());
                    if (onvif.getVendor() != null) device.setVendor(onvif.getVendor());
                } catch (Exception e) {
                    logger.debug("ONVIF probe failed for {}: {}", device.getIp(), e.getMessage());
                }
            }

            // CVE mapping
            try {
                List<com.dics.dics_backend.Model.Cve> cves = cveService.fetchAndSaveCvesForDevice(device);
                device.setCveCount(cves.size());
            } catch (Exception e) {
                logger.debug("CVE mapping failed for {}: {}", device.getIp(), e.getMessage());
            }

            // WHOIS lookup (non-blocking, don't fail if it times out)
            try {
                // Use a quick timeout to avoid blocking the scan
                String whoisMetadata = whoisService.getWhoisMetadataAsJson(device.getIp());
                if (whoisMetadata != null && !whoisMetadata.isBlank()) {
                    device.setWhoisMetadata(whoisMetadata);
                    logger.debug("WHOIS lookup completed for {}", device.getIp());
                }
            } catch (Exception e) {
                // WHOIS failures should not block device processing
                logger.debug("WHOIS lookup skipped for {}: {}", device.getIp(), e.getMessage());
            }

            // Save device
            device = deviceRepo.save(device);
            return device;

        } catch (Exception e) {
            logger.error("Failed to enrich device {}: {}", device.getIp(), e.getMessage(), e);
            return device;
        }
    }

    private Map<String, String> createErrorResponse(String message) {
        Map<String, String> error = new HashMap<>();
        error.put("error", message);
        error.put("status", "error");
        return error;
    }
}

