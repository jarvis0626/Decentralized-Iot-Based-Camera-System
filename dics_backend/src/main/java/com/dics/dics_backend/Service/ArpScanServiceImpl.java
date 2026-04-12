package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Service.ArpScanService;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ArpScanServiceImpl implements ArpScanService {

    @Override
    public List<Device> scanArp(String cidr) {
        List<Device> out = new ArrayList<>();
        try {
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                // Windows: arp -a
                Process p = Runtime.getRuntime().exec(new String[] {"cmd.exe","/c","arp -a"});
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    Pattern pat = Pattern.compile("\\s*(\\d+\\.\\d+\\.\\d+\\.\\d+)\\s+([\\w-:]+)\\s+\\w+");
                    while ((line = br.readLine()) != null) {
                        Matcher m = pat.matcher(line);
                        if (m.find()) {
                            String ip = m.group(1).trim();
                            String mac = m.group(2).trim().replace('-', ':');
                            Device d = new Device();
                            d.setIp(ip);
                            d.setMacAddress(mac);
                            out.add(d);
                        }
                    }
                }
            } else {
                // Linux / macOS: ip neigh or arp -a fallback
                Process p = Runtime.getRuntime().exec(new String[] {"/bin/sh","-c","ip neigh || arp -a"});
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    Pattern ipNeigh = Pattern.compile("^(\\d+\\.\\d+\\.\\d+\\.\\d+)\\s+.*\\s+lladdr\\s+([0-9a-f:]{17})", Pattern.CASE_INSENSITIVE);
                    Pattern arpA = Pattern.compile("\\s*(\\d+\\.\\d+\\.\\d+\\.\\d+)\\s+.*\\s+([0-9a-f:]{17})", Pattern.CASE_INSENSITIVE);
                    while ((line = br.readLine()) != null) {
                        Matcher m = ipNeigh.matcher(line);
                        if (m.find()) {
                            Device d = new Device();
                            d.setIp(m.group(1).trim());
                            d.setMacAddress(m.group(2).trim());
                            out.add(d);
                            continue;
                        }
                        m = arpA.matcher(line);
                        if (m.find()) {
                            Device d = new Device();
                            d.setIp(m.group(1).trim());
                            d.setMacAddress(m.group(2).trim());
                            out.add(d);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("ARP scan failed: " + e.getMessage());
        }
        // dedupe
        Map<String, Device> map = new LinkedHashMap<>();
        for (Device d : out) {
            if (d.getIp() != null) map.putIfAbsent(d.getIp(), d);
        }
        return new ArrayList<>(map.values());
    }
}
