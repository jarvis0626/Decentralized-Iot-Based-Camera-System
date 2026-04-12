package com.dics.dics_backend.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * WhoisService - Performs WHOIS lookups for IP addresses.
 * Queries appropriate WHOIS servers based on IP address ranges.
 */
@Service
public class WhoisService {

    private static final Logger logger = LoggerFactory.getLogger(WhoisService.class);
    private static final int WHOIS_TIMEOUT_MS = 5000;
    private static final int WHOIS_PORT = 43;
    
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Perform WHOIS lookup for an IP address.
     * 
     * @param ipAddress IP address to lookup
     * @return Map containing parsed WHOIS information, or null if lookup fails
     */
    public Map<String, Object> lookup(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return null;
        }

        try {
            // Determine appropriate WHOIS server based on IP
            String whoisServer = getWhoisServer(ipAddress);
            if (whoisServer == null) {
                logger.warn("Could not determine WHOIS server for IP: {}", ipAddress);
                return null;
            }

            logger.debug("Performing WHOIS lookup for {} using server {}", ipAddress, whoisServer);
            
            // Query WHOIS server
            String rawWhois = queryWhoisServer(whoisServer, ipAddress);
            if (rawWhois == null || rawWhois.isBlank()) {
                return null;
            }

            // Parse WHOIS response
            Map<String, Object> whoisData = parseWhoisResponse(rawWhois, ipAddress);
            
            logger.debug("WHOIS lookup completed for {}: found org={}, country={}", 
                    ipAddress, 
                    whoisData.get("org"), 
                    whoisData.get("country"));

            return whoisData;

        } catch (Exception e) {
            logger.warn("WHOIS lookup failed for {}: {}", ipAddress, e.getMessage());
            return null;
        }
    }

    /**
     * Determine the appropriate WHOIS server for an IP address.
     */
    private String getWhoisServer(String ipAddress) {
        // Parse IP address
        String[] parts = ipAddress.split("\\.");
        if (parts.length != 4) {
            return null;
        }

        try {
            int firstOctet = Integer.parseInt(parts[0]);
            int secondOctet = Integer.parseInt(parts[1]);

            // ARIN (North America) - 0.0.0.0 to 63.255.255.255, 64.0.0.0 to 127.255.255.255
            if (firstOctet < 128) {
                return "whois.arin.net";
            }
            
            // RIPE (Europe, Middle East, Central Asia) - 128.0.0.0 to 191.255.255.255
            if (firstOctet < 192) {
                return "whois.ripe.net";
            }
            
            // APNIC (Asia Pacific) - 192.0.0.0 to 223.255.255.255
            if (firstOctet < 224) {
                // Some ranges in 192.x.x.x might be ARIN
                if (firstOctet == 192 && secondOctet < 128) {
                    return "whois.arin.net";
                }
                return "whois.apnic.net";
            }

            // Default to ARIN for other ranges
            return "whois.arin.net";

        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Query WHOIS server for IP address information.
     */
    private String queryWhoisServer(String server, String query) {
        try (Socket socket = new Socket()) {
            socket.connect(new java.net.InetSocketAddress(server, WHOIS_PORT), WHOIS_TIMEOUT_MS);
            socket.setSoTimeout(WHOIS_TIMEOUT_MS);

            try (PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                 BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

                // Send query
                out.println(query);
                out.flush();

                // Read response
                StringBuilder response = new StringBuilder();
                String line;
                long startTime = System.currentTimeMillis();
                
                while ((line = in.readLine()) != null) {
                    // Timeout check
                    if (System.currentTimeMillis() - startTime > WHOIS_TIMEOUT_MS) {
                        logger.warn("WHOIS query timeout for {} on {}", query, server);
                        break;
                    }
                    
                    response.append(line).append("\n");
                    
                    // Stop if we see common termination markers
                    if (line.contains(">>>") || line.contains("ReferralServer") || 
                        line.contains("source:") || line.startsWith("%")) {
                        break;
                    }
                }

                return response.toString();

            }
        } catch (java.net.SocketTimeoutException e) {
            logger.warn("WHOIS query timeout for {} on {}", query, server);
            return null;
        } catch (Exception e) {
            logger.debug("WHOIS query failed for {} on {}: {}", query, server, e.getMessage());
            return null;
        }
    }

    /**
     * Parse WHOIS response and extract relevant information.
     */
    private Map<String, Object> parseWhoisResponse(String rawWhois, String ipAddress) {
        Map<String, Object> whoisData = new HashMap<>();
        whoisData.put("ip", ipAddress);
        whoisData.put("raw", rawWhois);

        String[] lines = rawWhois.split("\n");
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("%")) {
                continue;
            }

            // Parse common WHOIS fields
            if (line.toLowerCase().startsWith("orgname:") || line.toLowerCase().startsWith("org-name:")) {
                String org = extractValue(line);
                if (org != null && !whoisData.containsKey("org")) {
                    whoisData.put("org", org);
                }
            } else if (line.toLowerCase().startsWith("country:") || line.toLowerCase().startsWith("countrycode:")) {
                String country = extractValue(line);
                if (country != null && !whoisData.containsKey("country")) {
                    whoisData.put("country", country.toUpperCase());
                }
            } else if (line.toLowerCase().startsWith("netname:") || line.toLowerCase().startsWith("net-name:")) {
                String netname = extractValue(line);
                if (netname != null && !whoisData.containsKey("netname")) {
                    whoisData.put("netname", netname);
                }
            } else if (line.toLowerCase().startsWith("descr:") || line.toLowerCase().startsWith("description:")) {
                String desc = extractValue(line);
                if (desc != null) {
                    whoisData.put("description", desc);
                }
            } else if (line.toLowerCase().startsWith("inetnum:") || line.toLowerCase().startsWith("netrange:")) {
                String range = extractValue(line);
                if (range != null && !whoisData.containsKey("inetnum")) {
                    whoisData.put("inetnum", range);
                }
            } else if (line.toLowerCase().startsWith("asn:") || line.toLowerCase().startsWith("origin:")) {
                String asn = extractValue(line);
                if (asn != null && !whoisData.containsKey("asn")) {
                    whoisData.put("asn", asn);
                }
            } else if (line.toLowerCase().startsWith("org:") && !line.toLowerCase().startsWith("orgname:")) {
                String org = extractValue(line);
                if (org != null && !whoisData.containsKey("org")) {
                    whoisData.put("org", org);
                }
            }
        }

        return whoisData;
    }

    /**
     * Extract value from WHOIS line (format: "Key: Value").
     */
    private String extractValue(String line) {
        int colonIndex = line.indexOf(':');
        if (colonIndex >= 0 && colonIndex < line.length() - 1) {
            String value = line.substring(colonIndex + 1).trim();
            return value.isEmpty() ? null : value;
        }
        return null;
    }

    /**
     * Get WHOIS metadata as JSON string for storage in database.
     */
    public String getWhoisMetadataAsJson(String ipAddress) {
        Map<String, Object> whoisData = lookup(ipAddress);
        if (whoisData == null || whoisData.isEmpty()) {
            return null;
        }

        try {
            // Remove raw data to save space, keep only parsed fields
            Map<String, Object> metadata = new HashMap<>(whoisData);
            metadata.remove("raw");
            
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception e) {
            logger.warn("Failed to serialize WHOIS metadata: {}", e.getMessage());
            return null;
        }
    }
}

