package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Model.Device.PortInfo;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Util.RiskCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Service for CIDR IP Intelligence & Exposure Analysis.
 * Processes CIDR ranges, samples IPs, performs intelligence gathering.
 */
@Service
public class CidrIntelligenceService {

    private static final Logger logger = LoggerFactory.getLogger(CidrIntelligenceService.class);

    private final IpIntelligenceService ipIntelligenceService;
    private final NmapService nmapService;
    private final CveService cveService;
    private final DeviceRepo deviceRepo;
    private final ExecutorService executorService;

    @Value("${dics.cidr-intelligence.max-ips-per-range:50}")
    private int maxIpsPerRange;

    @Value("${dics.cidr-intelligence.scan-delay-ms:1000}")
    private long scanDelayMs;

    // Country risk weights - loaded from config or defaults
    private final Map<String, Double> countryRiskWeights = new HashMap<>();
    
    @Value("${dics.cidr-intelligence.country-risk-weights.CN:1.2}")
    private Double countryRiskCN;
    @Value("${dics.cidr-intelligence.country-risk-weights.RU:1.2}")
    private Double countryRiskRU;
    @Value("${dics.cidr-intelligence.country-risk-weights.KP:1.5}")
    private Double countryRiskKP;

    public CidrIntelligenceService(
            IpIntelligenceService ipIntelligenceService,
            NmapService nmapService,
            CveService cveService,
            DeviceRepo deviceRepo
    ) {
        this.ipIntelligenceService = ipIntelligenceService;
        this.nmapService = nmapService;
        this.cveService = cveService;
        this.deviceRepo = deviceRepo;
        this.executorService = Executors.newFixedThreadPool(5); // Limit concurrent scans
        
        // Initialize country risk weights
        if (countryRiskCN != null) countryRiskWeights.put("CN", countryRiskCN);
        if (countryRiskRU != null) countryRiskWeights.put("RU", countryRiskRU);
        if (countryRiskKP != null) countryRiskWeights.put("KP", countryRiskKP);
    }

    /**
     * Analyze CIDR ranges and return intelligence data.
     */
    public CidrIntelligenceResult analyzeCidrRanges(List<String> cidrRanges, String ports) {
        logger.info("Starting CIDR intelligence analysis for {} ranges", cidrRanges.size());

        List<IpExposureData> allResults = new ArrayList<>();
        int totalIpsAnalyzed = 0;

        for (String cidr : cidrRanges) {
            try {
                List<String> sampledIps = sampleIpsFromCidr(cidr, maxIpsPerRange);
                logger.info("Sampled {} IPs from CIDR {}", sampledIps.size(), cidr);

                for (String ip : sampledIps) {
                    try {
                        // Check if already scanned recently
                        Optional<Device> existing = deviceRepo.findFirstByIp(ip);
                        if (existing.isPresent()) {
                            Device device = existing.get();
                            // Use existing data if recent (within 24 hours)
                            if (device.getLastSeen() != null && 
                                device.getLastSeen().isAfter(java.time.LocalDateTime.now().minusHours(24))) {
                                logger.debug("Using cached data for IP: {}", ip);
                                allResults.add(convertDeviceToExposureData(device));
                                totalIpsAnalyzed++;
                                continue;
                            }
                        }

                        // Analyze IP
                        IpExposureData exposureData = analyzeIp(ip, ports);
                        if (exposureData != null) {
                            allResults.add(exposureData);
                            totalIpsAnalyzed++;
                        }

                        // Rate limiting delay
                        Thread.sleep(scanDelayMs);

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        logger.warn("Scan interrupted for IP: {}", ip);
                        break;
                    } catch (Exception e) {
                        logger.warn("Failed to analyze IP {}: {}", ip, e.getMessage());
                    }
                }

            } catch (Exception e) {
                logger.error("Failed to process CIDR {}: {}", cidr, e.getMessage());
            }
        }

        logger.info("CIDR intelligence analysis completed: {} IPs analyzed", totalIpsAnalyzed);

        CidrIntelligenceResult result = new CidrIntelligenceResult();
        result.setTotalIpsAnalyzed(totalIpsAnalyzed);
        result.setResults(allResults);
        return result;
    }

    /**
     * Sample IPs from a CIDR range (random sampling to limit scan size).
     */
    private List<String> sampleIpsFromCidr(String cidr, int maxSamples) {
        List<String> ips = new ArrayList<>();
        
        try {
            String[] parts = cidr.split("/");
            if (parts.length != 2) {
                logger.warn("Invalid CIDR format: {}", cidr);
                return ips;
            }

            String ipStr = parts[0];
            int prefixLength = Integer.parseInt(parts[1]);

            InetAddress baseAddress = InetAddress.getByName(ipStr);
            byte[] addressBytes = baseAddress.getAddress();
            
            int hostBits = 32 - prefixLength;
            long totalHosts = (long) Math.pow(2, hostBits);
            
            // For /24 and smaller, we can enumerate
            if (prefixLength >= 24) {
                int samples = (int) Math.min(totalHosts, maxSamples);
                Random random = new Random();
                Set<String> sampled = new HashSet<>();
                
                while (sampled.size() < samples) {
                    int hostPart = random.nextInt((int) totalHosts);
                    byte[] newBytes = addressBytes.clone();
                    
                    if (addressBytes.length == 4) { // IPv4
                        int hostByte = prefixLength / 8;
                        int hostOffset = prefixLength % 8;
                        int hostValue = hostPart;
                        
                        if (hostByte < 4) {
                            newBytes[hostByte] = (byte) (newBytes[hostByte] | (hostValue & 0xFF));
                            if (hostByte + 1 < 4 && hostOffset > 0) {
                                newBytes[hostByte + 1] = (byte) ((hostValue >> 8) & 0xFF);
                            }
                        }
                    }
                    
                    InetAddress sampledAddress = InetAddress.getByAddress(newBytes);
                    String ip = sampledAddress.getHostAddress();
                    
                    // Skip network and broadcast addresses
                    if (!ip.equals(getNetworkAddress(cidr)) && !ip.equals(getBroadcastAddress(cidr))) {
                        sampled.add(ip);
                    }
                }
                
                ips.addAll(sampled);
            } else {
                // For larger ranges, just sample randomly
                Random random = new Random();
                Set<String> sampled = new HashSet<>();
                int attempts = 0;
                int maxAttempts = maxSamples * 10;
                
                while (sampled.size() < maxSamples && attempts < maxAttempts) {
                    attempts++;
                    // Generate random IP in range (simplified)
                    String randomIp = generateRandomIpInRange(ipStr, prefixLength);
                    if (randomIp != null && !randomIp.equals(getNetworkAddress(cidr)) && 
                        !randomIp.equals(getBroadcastAddress(cidr))) {
                        sampled.add(randomIp);
                    }
                }
                
                ips.addAll(sampled);
            }

        } catch (Exception e) {
            logger.error("Error sampling IPs from CIDR {}: {}", cidr, e.getMessage());
        }

        return ips;
    }

    private String generateRandomIpInRange(String baseIp, int prefixLength) {
        try {
            Random random = new Random();
            InetAddress base = InetAddress.getByName(baseIp);
            byte[] bytes = base.getAddress();
            
            int hostBits = 32 - prefixLength;
            int hostValue = random.nextInt((int) Math.pow(2, Math.min(hostBits, 24)));
            
            // Apply host value to appropriate bytes
            int hostByte = prefixLength / 8;
            if (hostByte < 4) {
                bytes[hostByte] = (byte) (bytes[hostByte] | (hostValue & 0xFF));
            }
            
            return InetAddress.getByAddress(bytes).getHostAddress();
        } catch (Exception e) {
            return null;
        }
    }

    private String getNetworkAddress(String cidr) {
        try {
            String[] parts = cidr.split("/");
            return parts[0]; // Simplified - network is base IP
        } catch (Exception e) {
            return null;
        }
    }

    private String getBroadcastAddress(String cidr) {
        // Simplified - would need proper calculation
        return null;
    }

    /**
     * Analyze a single IP address.
     */
    private IpExposureData analyzeIp(String ip, String ports) {
        try {
            logger.debug("Analyzing IP: {}", ip);

            // 1. Get IP intelligence (geolocation, ISP)
            IpIntelligenceService.IpIntelligenceData ipData = ipIntelligenceService.getIpIntelligence(ip);
            
            // 2. Scan ports using Nmap
            List<Device> devices = nmapService.scanTarget(ip);
            if (devices.isEmpty()) {
                logger.debug("No devices found for IP: {}", ip);
                return null;
            }

            Device device = devices.get(0); // Take first device
            if (device.getIp() == null) {
                device.setIp(ip);
            }

            // 3. Enrich with geolocation
            if (ipData != null) {
                if (ipData.getLatitude() != null) {
                    device.setGeoLat(ipData.getLatitude());
                }
                if (ipData.getLongitude() != null) {
                    device.setGeoLon(ipData.getLongitude());
                }
            }

            // 4. Get CVEs
            List<com.dics.dics_backend.Model.Cve> cves = cveService.fetchAndSaveCvesForDevice(device);

            // 5. Calculate risk score
            double riskScore = calculateRiskScore(device, cves, ipData);
            String riskLevel = RiskCalculator.level(riskScore);
            device.setRiskScore(riskScore);
            device.setRiskLevel(riskLevel);

            // 6. Save device
            device.setSource("cidr-intelligence");
            device.setFirstSeen(device.getFirstSeen() != null ? device.getFirstSeen() : java.time.LocalDateTime.now());
            device.setLastSeen(java.time.LocalDateTime.now());
            device = deviceRepo.save(device);

            // 7. Convert to exposure data
            return convertDeviceToExposureData(device, ipData, cves);

        } catch (Exception e) {
            logger.error("Error analyzing IP {}: {}", ip, e.getMessage(), e);
            return null;
        }
    }

    private double calculateRiskScore(Device device, List<com.dics.dics_backend.Model.Cve> cves, 
                                     IpIntelligenceService.IpIntelligenceData ipData) {
        double score = 0.0;

        // Port-based risk
        if (device.getPorts() != null) {
            for (PortInfo port : device.getPorts()) {
                int portNum = port.getPort();
                if (portNum == 23) score += 20; // Telnet - high risk
                else if (portNum == 21) score += 15; // FTP
                else if (portNum == 22) score += 10; // SSH
                else if (portNum == 3389) score += 15; // RDP
                else if (portNum == 554) score += 5; // RTSP
                else if (portNum == 80 || portNum == 443) score += 5; // Web
            }
        }

        // CVE-based risk
        double maxScore = 0.0;
        for (com.dics.dics_backend.Model.Cve cve : cves) {
            Double s = cve.getScore();
            if (s != null && s > maxScore) {
                maxScore = s;
            }
            // Add points based on severity
            if (cve.getSeverity() != null) {
                switch (cve.getSeverity().toUpperCase()) {
                    case "CRITICAL": score += 30; break;
                    case "HIGH": score += 20; break;
                    case "MEDIUM": score += 10; break;
                    case "LOW": score += 5; break;
                }
            }
        }

        // Country risk multiplier
        if (ipData != null && ipData.getCountryCode() != null && countryRiskWeights != null) {
            Double countryWeight = countryRiskWeights.get(ipData.getCountryCode());
            if (countryWeight != null) {
                score *= countryWeight;
            }
        }

        // Use existing RiskCalculator for base calculation
        int openPorts = device.getPorts() != null ? device.getPorts().size() : 0;
        int cveCount = cves.size();
        double baseScore = RiskCalculator.computeRisk(openPorts, cveCount, maxScore > 0 ? maxScore : null);
        
        // Combine with additional factors
        score = (score + baseScore) / 2.0; // Average of both approaches

        return Math.min(100.0, score);
    }

    private IpExposureData convertDeviceToExposureData(Device device) {
        return convertDeviceToExposureData(device, null, null);
    }

    private IpExposureData convertDeviceToExposureData(Device device, 
                                                       IpIntelligenceService.IpIntelligenceData ipData,
                                                       List<com.dics.dics_backend.Model.Cve> cves) {
        IpExposureData data = new IpExposureData();
        data.setIp(device.getIp());

        // Geolocation data
        if (ipData != null) {
            data.setCountry(ipData.getCountry());
            data.setCity(ipData.getCity());
            data.setRegion(ipData.getRegion());
            data.setIsp(ipData.getIsp());
            data.setAsn(ipData.getAsn());
            data.setOrganization(ipData.getOrganization());
        } else {
            // Try to get from device's geo fields
            if (device.getGeoLat() != null && device.getGeoLon() != null) {
                data.setCoordinates(Map.of("lat", device.getGeoLat(), "lon", device.getGeoLon()));
            }
        }

        // Port and service data
        List<Integer> openPorts = new ArrayList<>();
        List<ServiceInfo> services = new ArrayList<>();
        if (device.getPorts() != null) {
            for (PortInfo port : device.getPorts()) {
                openPorts.add(port.getPort());
                ServiceInfo service = new ServiceInfo();
                service.setPort(port.getPort());
                service.setService(port.getService());
                service.setVersion(port.getBanner());
                services.add(service);
            }
        }
        data.setOpenPorts(openPorts);
        data.setServices(services);

        // CVE data
        if (cves == null && device.getCveIds() != null && !device.getCveIds().isEmpty()) {
            // Load CVEs from device
            cves = cveService.getCvesForDevice(device.getId());
        }
        List<CveInfo> cveInfos = new ArrayList<>();
        if (cves != null) {
            for (com.dics.dics_backend.Model.Cve cve : cves) {
                CveInfo cveInfo = new CveInfo();
                cveInfo.setCveId(cve.getCveId());
                cveInfo.setSeverity(cve.getSeverity());
                cveInfo.setDescription(cve.getDescription());
                cveInfos.add(cveInfo);
            }
        }
        data.setCves(cveInfos);

        // Risk data
        data.setRiskScore(device.getRiskScore() != null ? device.getRiskScore() : 0.0);
        data.setRiskLevel(device.getRiskLevel() != null ? device.getRiskLevel() : "LOW");

        // Coordinates
        if (device.getGeoLat() != null && device.getGeoLon() != null) {
            data.setCoordinates(Map.of("lat", device.getGeoLat(), "lon", device.getGeoLon()));
        }

        return data;
    }

    /**
     * Data classes for response
     */
    public static class CidrIntelligenceResult {
        private int totalIpsAnalyzed;
        private List<IpExposureData> results;

        public int getTotalIpsAnalyzed() { return totalIpsAnalyzed; }
        public void setTotalIpsAnalyzed(int totalIpsAnalyzed) { this.totalIpsAnalyzed = totalIpsAnalyzed; }

        public List<IpExposureData> getResults() { return results; }
        public void setResults(List<IpExposureData> results) { this.results = results; }
    }

    public static class IpExposureData {
        private String ip;
        private String country;
        private String city;
        private String region;
        private String isp;
        private String asn;
        private String organization;
        private List<Integer> openPorts;
        private List<ServiceInfo> services;
        private List<CveInfo> cves;
        private Double riskScore;
        private String riskLevel;
        private Map<String, Double> coordinates;

        // Getters and setters
        public String getIp() { return ip; }
        public void setIp(String ip) { this.ip = ip; }

        public String getCountry() { return country; }
        public void setCountry(String country) { this.country = country; }

        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }

        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }

        public String getIsp() { return isp; }
        public void setIsp(String isp) { this.isp = isp; }

        public String getAsn() { return asn; }
        public void setAsn(String asn) { this.asn = asn; }

        public String getOrganization() { return organization; }
        public void setOrganization(String organization) { this.organization = organization; }

        public List<Integer> getOpenPorts() { return openPorts; }
        public void setOpenPorts(List<Integer> openPorts) { this.openPorts = openPorts; }

        public List<ServiceInfo> getServices() { return services; }
        public void setServices(List<ServiceInfo> services) { this.services = services; }

        public List<CveInfo> getCves() { return cves; }
        public void setCves(List<CveInfo> cves) { this.cves = cves; }

        public Double getRiskScore() { return riskScore; }
        public void setRiskScore(Double riskScore) { this.riskScore = riskScore; }

        public String getRiskLevel() { return riskLevel; }
        public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

        public Map<String, Double> getCoordinates() { return coordinates; }
        public void setCoordinates(Map<String, Double> coordinates) { this.coordinates = coordinates; }
    }

    public static class ServiceInfo {
        private Integer port;
        private String service;
        private String version;

        public Integer getPort() { return port; }
        public void setPort(Integer port) { this.port = port; }

        public String getService() { return service; }
        public void setService(String service) { this.service = service; }

        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
    }

    public static class CveInfo {
        private String cveId;
        private String severity;
        private String description;

        public String getCveId() { return cveId; }
        public void setCveId(String cveId) { this.cveId = cveId; }

        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }
}

