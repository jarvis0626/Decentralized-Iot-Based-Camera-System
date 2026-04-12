package com.dics.dics_backend.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MasscanService - Fast network scanning using Masscan.
 */
@Service
public class MasscanService {

    private static final Logger logger = LoggerFactory.getLogger(MasscanService.class);

    @Value("${dics.masscan.path}")
    private String masscanPath;

    @Value("${dics.masscan.rate:10000}")
    private int rate;

    @Value("${dics.masscan.ports:80,443,554}")
    private String ports;

    /**
     * Run masscan and return raw output.
     */
    public String scanRaw(String cidr) {
        try {
            String command = String.format("\"%s\" %s -p%s --rate %d", masscanPath, cidr, ports, rate);
            Process process = Runtime.getRuntime().exec(command);
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            process.waitFor();
            return output.toString();
        } catch (Exception e) {
            logger.error("Masscan scanRaw failed: {}", e.getMessage(), e);
            throw new RuntimeException("Masscan failed: " + e.getMessage(), e);
        }
    }

    /**
     * Run masscan and return a deduplicated list of discovered host IPs.
     * Improved error handling and multiple regex patterns for different output formats.
     */
    public List<String> findHosts(String cidr, String ports, String rate) {
        try {
            logger.info("Starting Masscan scan: CIDR={}, ports={}, rate={}", cidr, ports, rate);
            
            // Validate masscan path
            if (masscanPath == null || masscanPath.isBlank()) {
                logger.error("Masscan path not configured. Please set dics.masscan.path in application.yml");
                throw new IllegalStateException("Masscan path not configured. Please set dics.masscan.path in application.yml");
            }
            
            // Check if Masscan executable exists
            java.io.File masscanFile = new java.io.File(masscanPath);
            if (!masscanFile.exists()) {
                logger.error("Masscan executable not found at path: {}", masscanPath);
                throw new IllegalStateException("Masscan executable not found at: " + masscanPath + 
                    ". Please install Masscan or update the path in application.yml");
            }
            
            List<String> cmd = new ArrayList<>();
            cmd.add(masscanPath);
            cmd.add("-p" + ports);
            cmd.add(cidr);
            cmd.add("--rate=" + rate);
            // Remove --interactive flag as it can cause issues
            // Add --wait 0 to finish immediately after scan
            cmd.add("--wait");
            cmd.add("0");

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);

            Process p;
            try {
                p = pb.start();
            } catch (java.io.IOException e) {
                if (e.getMessage() != null && e.getMessage().contains("Cannot run program")) {
                    logger.error("Cannot execute Masscan at {}: {}", masscanPath, e.getMessage());
                    throw new IllegalStateException("Cannot execute Masscan. File not found or not executable: " + masscanPath + 
                        ". Please verify Masscan is installed and the path is correct.", e);
                }
                throw e;
            }
            
            // Read output with timeout
            StringBuilder rawOutput = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                long startTime = System.currentTimeMillis();
                long timeout = 120000; // 2 minutes timeout
                
                while ((line = br.readLine()) != null) {
                    rawOutput.append(line).append("\n");
                    // Check timeout
                    if (System.currentTimeMillis() - startTime > timeout) {
                        logger.warn("Masscan timeout reached");
                        p.destroyForcibly();
                        break;
                    }
                }
            }

            int exitCode = p.waitFor();
            String raw = rawOutput.toString();
            
            if (exitCode != 0 && raw.isEmpty()) {
                logger.warn("Masscan exited with code {} and no output", exitCode);
                return Collections.emptyList();
            }

            // Multiple regex patterns to match different Masscan output formats
            Set<String> uniqueHosts = new LinkedHashSet<>();
            
            // Pattern 1: "Discovered open port 80/tcp on 192.168.1.100"
            Pattern pattern1 = Pattern.compile("Discovered open port .*? on ((?:\\d{1,3}\\.){3}\\d{1,3})");
            Matcher matcher1 = pattern1.matcher(raw);
            while (matcher1.find()) {
                uniqueHosts.add(matcher1.group(1));
            }
            
            // Pattern 2: "open tcp 80 192.168.1.100"
            Pattern pattern2 = Pattern.compile("open tcp \\d+ ((?:\\d{1,3}\\.){3}\\d{1,3})");
            Matcher matcher2 = pattern2.matcher(raw);
            while (matcher2.find()) {
                uniqueHosts.add(matcher2.group(1));
            }
            
            // Pattern 3: Just IP addresses (fallback)
            Pattern pattern3 = Pattern.compile("\\b((?:\\d{1,3}\\.){3}\\d{1,3})\\b");
            Matcher matcher3 = pattern3.matcher(raw);
            while (matcher3.find()) {
                String ip = matcher3.group(1);
                // Validate it's not a broadcast/multicast address
                if (!ip.startsWith("255.") && !ip.startsWith("224.") && !ip.startsWith("239.")) {
                    uniqueHosts.add(ip);
                }
            }

            List<String> hosts = new ArrayList<>(uniqueHosts);
            logger.info("Masscan scan completed. Found {} unique hosts", hosts.size());
            
            return hosts;

        } catch (IllegalStateException e) {
            logger.error("Masscan configuration error: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("Masscan scan error: {}", e.getMessage(), e);
            // Return empty list instead of throwing to allow graceful degradation
            return Collections.emptyList();
        }
    }
}
