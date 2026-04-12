package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Model.Device.PortInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * NmapServiceImpl - Deep network scanning using Nmap.
 */
@Service
public class NmapServiceImpl implements NmapService {

    private static final Logger logger = LoggerFactory.getLogger(NmapServiceImpl.class);

    // Ports commonly used by CCTV/IP cameras
    private static final String PORTS = "80,443,554,8000,8080,8888,23,22,161,37777,8999";

    @Value("${dics.nmap.path:}")
    private String nmapPath;

    @Value("${dics.nmap.timeout-sec:600}")
    private long nmapTimeoutSec;

    @Override
    public List<Device> scanTarget(String target) throws Exception {
        logger.info("Starting Nmap scan for target: {}", target);
        
        List<Device> devices = new ArrayList<>();

        // Determine scan type depending on OS
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean isWindows = os.contains("win");
        String scanType = isWindows ? "-sT" : "-sS";

        // Use provided nmap path or fallback to PATH
        String nmapCommand = (nmapPath != null && !nmapPath.isBlank()) ? nmapPath : "nmap";
        
        // Validate nmap is available
        if (nmapPath != null && !nmapPath.isBlank()) {
            File nmapFile = new File(nmapPath);
            if (!nmapFile.exists()) {
                logger.error("Nmap executable not found at: {}", nmapPath);
                throw new IllegalStateException("Nmap executable not found at: " + nmapPath);
            }
        }

        List<String> cmd = new ArrayList<>();
        cmd.add(nmapCommand);
        cmd.add(scanType);
        cmd.add("-sV");           // Service version detection
        cmd.add("--open");        // Only show open ports
        cmd.add("-p");
        cmd.add(PORTS);
        cmd.add("-oX");
        cmd.add("-");             // Output to stdout
        cmd.add(target);

        logger.debug("Nmap command: {}", String.join(" ", cmd));

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);

        String xml;
        try {
            Process p = pb.start();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (InputStream is = p.getInputStream()) {
                byte[] buffer = new byte[4096];
                int r;
                long start = System.currentTimeMillis();
                while (true) {
                    if (is.available() > 0) {
                        r = is.read(buffer);
                        if (r == -1) break;
                        baos.write(buffer, 0, r);
                    } else {
                        if (!p.isAlive()) {
                            while (is.available() > 0) {
                                r = is.read(buffer);
                                if (r == -1) break;
                                baos.write(buffer, 0, r);
                            }
                            break;
                        }
                        if (System.currentTimeMillis() - start > TimeUnit.SECONDS.toMillis(nmapTimeoutSec)) {
                            logger.warn("Nmap scan timeout after {} seconds", nmapTimeoutSec);
                            p.destroyForcibly();
                            throw new RuntimeException("nmap timed out after " + nmapTimeoutSec + " seconds");
                        }
                        Thread.sleep(100);
                    }
                }
            }

            boolean exited = p.waitFor(Math.max(5, nmapTimeoutSec), TimeUnit.SECONDS);
            if (!exited) {
                logger.warn("Nmap did not exit cleanly, terminating process");
                p.destroyForcibly();
                throw new RuntimeException("nmap did not exit cleanly and was terminated");
            }

            xml = baos.toString(StandardCharsets.UTF_8);

        } catch (IOException ioe) {
            logger.error("Failed to start nmap command: {}", ioe.getMessage(), ioe);
            throw new RuntimeException(
                    "Failed to start nmap command. Ensure nmap is installed and path is correct. Detail: " + ioe.getMessage(), ioe);
        }

        if (xml == null || xml.isEmpty()) {
            logger.warn("Nmap returned no XML output for target: {}", target);
            return devices;
        }

        // Parse XML output
        try {
            devices = parseNmapXml(xml);
            logger.info("Nmap scan completed. Found {} devices", devices.size());
        } catch (Exception e) {
            logger.error("Failed to parse nmap XML: {}", e.getMessage(), e);
            throw new RuntimeException("Error parsing Nmap XML: " + e.getMessage(), e);
        }

        return devices;
    }

    /**
     * Parse Nmap XML output and extract device information.
     */
    private List<Device> parseNmapXml(String xml) throws Exception {
        List<Device> devices = new ArrayList<>();
        
        // XML Parser configuration (safe)
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        try {
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", false);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            dbf.setExpandEntityReferences(false);
        } catch (Exception e) {
            logger.warn("XML parser feature not supported: {}", e.getMessage());
        }

        DocumentBuilder db = dbf.newDocumentBuilder();

        try (InputStream xmlIn = new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))) {
            Document doc = db.parse(xmlIn);
            NodeList hostNodes = doc.getElementsByTagName("host");

            for (int i = 0; i < hostNodes.getLength(); i++) {
                Element host = (Element) hostNodes.item(i);

                // Extract IP address
                String ip = null;
                NodeList addrs = host.getElementsByTagName("address");
                for (int j = 0; j < addrs.getLength(); j++) {
                    Element a = (Element) addrs.item(j);
                    String addrType = a.getAttribute("addrtype");
                    if ("ipv4".equals(addrType) || "ipv6".equals(addrType)) {
                        ip = a.getAttribute("addr");
                        break;
                    }
                }
                if (ip == null || ip.isBlank()) {
                    continue;
                }

                // Gather open ports and service banners
                NodeList portNodes = host.getElementsByTagName("port");
                Set<Integer> openPorts = new HashSet<>();
                List<PortInfo> portInfos = new ArrayList<>();
                String guessedVendor = "Unknown";
                String guessedModel = "Unknown";
                String hostname = null;

                // Extract hostname if present
                NodeList hostnames = host.getElementsByTagName("hostname");
                if (hostnames.getLength() > 0) {
                    Element hn = (Element) hostnames.item(0);
                    hostname = hn.getAttribute("name");
                }

                for (int k = 0; k < portNodes.getLength(); k++) {
                    Element port = (Element) portNodes.item(k);
                    String state = port.getAttribute("state");
                    
                    // Only process open ports
                    if (!"open".equals(state)) continue;
                    
                    String portid = port.getAttribute("portid");
                    int portNum = -1;
                    try {
                        portNum = Integer.parseInt(portid);
                        openPorts.add(portNum);
                    } catch (NumberFormatException ignored) {}

                    String protocol = port.getAttribute("protocol");
                    NodeList svcList = port.getElementsByTagName("service");
                    String serviceName = null;
                    String banner = null;
                    if (svcList.getLength() > 0) {
                        Element svc = (Element) svcList.item(0);
                        serviceName = svc.getAttribute("name");
                        String product = svc.getAttribute("product");
                        if (product != null && !product.isBlank()) banner = product;
                        else banner = svc.getAttribute("version");
                        if ((banner == null || banner.isBlank()) && serviceName != null) banner = serviceName;
                    }

                    // Guess vendor/model from banner/service
                    if (banner != null) {
                        String lower = banner.toLowerCase(Locale.ROOT);
                        if (lower.contains("hik") || lower.contains("hikvision")) guessedVendor = "Hikvision";
                        else if (lower.contains("dahua")) guessedVendor = "Dahua";
                        else if (lower.contains("axis")) guessedVendor = "Axis Communications";
                        else if (lower.contains("uniview")) guessedVendor = "Uniview";
                        else if (lower.contains("bosch")) guessedVendor = "Bosch";
                        else if (lower.contains("honeywell")) guessedVendor = "Honeywell";
                        if (!banner.isEmpty() && "Unknown".equals(guessedModel)) guessedModel = banner;
                    }

                    PortInfo pinfo = new PortInfo();
                    pinfo.setPort(portNum == -1 ? null : portNum);
                    pinfo.setProtocol(protocol != null ? protocol : "tcp");
                    pinfo.setService(serviceName != null ? serviceName : "");
                    pinfo.setBanner(banner != null ? banner : "");
                    portInfos.add(pinfo);
                }

                // Create and populate Device
                Device d = new Device();
                d.setIp(ip);
                d.setVendor(guessedVendor);
                d.setModel(guessedModel);
                d.setFirmwareAgeDays(0);
                d.setCveCount(0);
                d.setPorts(portInfos);
                
                if (hostname != null && !hostname.isBlank()) {
                    try {
                        d.getClass().getDeclaredField("hostname");
                        try {
                            java.lang.reflect.Method setter = d.getClass().getMethod("setHostname", String.class);
                            setter.invoke(d, hostname);
                        } catch (NoSuchMethodException ignored) {
                        } catch (Exception ignored) {}
                    } catch (NoSuchFieldException ignored) {
                    }
                }

                // Calculate risk score
                double riskScore = 20.0 + (openPorts.size() * 15.0);
                if (riskScore > 100) riskScore = 100;
                d.setRiskScore(riskScore);
                d.setRiskLevel(com.dics.dics_backend.Util.RiskCalculator.level(riskScore));

                devices.add(d);
            }
        }

        return devices;
    }
}
