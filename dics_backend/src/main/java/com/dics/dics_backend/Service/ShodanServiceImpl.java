//package com.dics.dics_backend.Service;
//
//import com.dics.dics_backend.Model.Device;
//import com.fasterxml.jackson.databind.JsonNode;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Service;
//import org.springframework.web.client.RestTemplate;
//
//import java.util.*;
//
//@Service
//public class ShodanServiceImpl implements ShodanService {
//
//    private final ObjectMapper mapper = new ObjectMapper();
//    private final RestTemplate rest = new RestTemplate();
//    private final Random rnd = new Random();
//    private final HashServiceImpl hashService; // 🔗 link to blockchain hashing
//
//    @Value("${dics.shodan.api-key:''}")
//    private String apiKey;
//
//    @Value("${dics.shodan.query:product:camera}")
//    private String query;
//
//    // Constructor injection
//    public ShodanServiceImpl(HashServiceImpl hashService) {
//        this.hashService = hashService;
//    }
//
//    @Override
//    public List<Device> discoverDevices() {
//        List<Device> devices;
//
//        // ✅ Step 1: Discover devices (real or mock)
//        if (apiKey == null || apiKey.isBlank()) {
//            devices = mockDevices();
//        } else {
//            devices = fetchFromShodan();
//        }
//
//        // ✅ Step 2: For each device, create blockchain block automatically
//        for (Device device : devices) {
//            try {
//                Map<String, Object> deviceMap = new HashMap<>();
//                deviceMap.put("vendor", device.getVendor());
//                deviceMap.put("model", device.getModel());
//                deviceMap.put("firmwareAgeDays", device.getFirmwareAgeDays());
//                deviceMap.put("cveCount", device.getCveCount());
//                deviceMap.put("riskScore", device.getRiskScore());
//                deviceMap.put("riskLevel", device.getRiskLevel());
//                // Hash the IP instead of storing raw (privacy-safe)
//                deviceMap.put("ipHash", hashService.sha256Hex(device.getIp()));
//
//                Map<String, Object> block = hashService.createBlock(deviceMap, "Garuda_Team");
//
//                System.out.println("✅ Block created for device: " + device.getModel() +
//                        " | Hash: " + block.get("blockHash"));
//
//            } catch (Exception e) {
//                System.err.println("❌ Blockchain error for device: " + device.getModel());
//                e.printStackTrace();
//            }
//        }
//
//        return devices;
//    }
//
//    // ---------------------------- Helper methods ----------------------------
//
//    private List<Device> fetchFromShodan() {
//        List<Device> devices = new ArrayList<>();
//        String url = "https://api.shodan.io/shodan/host/search?key=" + apiKey + "&query=" + query;
//
//        try {
//            String responseBody = rest.getForObject(url, String.class);
//            JsonNode root = mapper.readTree(responseBody);
//            JsonNode matches = root.path("matches");
//
//            for (JsonNode m : matches) {
//                Device device = new Device();
//                device.setIp(m.path("ip_str").asText(""));
//                device.setVendor(m.path("org").asText("Unknown"));
//                device.setModel(m.path("product").asText("Unknown"));
//
//                int firmwareAge = rnd.nextInt(700);
//                device.setFirmwareAgeDays(firmwareAge);
//
//                int cveCount = rnd.nextInt(10);
//                device.setCveCount(cveCount);
//
//                double risk = 30 + rnd.nextDouble() * 70;
//                device.setRiskScore(risk);
//                device.setRiskLevel(getRiskLevel(risk));
//
//                devices.add(device);
//            }
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//
//        return devices;
//    }
//
//    private String getRiskLevel(double score) {
//        if (score >= 75) return "High";
//        if (score >= 45) return "Medium";
//        return "Low";
//    }
//
//    private List<Device> mockDevices() {
//        List<Device> list = new ArrayList<>();
//
//        Device d1 = new Device();
//        d1.setIp("103.45.22.11");
//        d1.setVendor("Hikvision");
//        d1.setModel("DS-2CD2042WD-I");
//        d1.setFirmwareAgeDays(400);
//        d1.setCveCount(5);
//        d1.setRiskScore(82.4);
//        d1.setRiskLevel("High");
//        list.add(d1);
//
//        Device d2 = new Device();
//        d2.setIp("185.72.43.99");
//        d2.setVendor("Dahua");
//        d2.setModel("IPC-HFW4431R-Z");
//        d2.setFirmwareAgeDays(120);
//        d2.setCveCount(3);
//        d2.setRiskScore(63.8);
//        d2.setRiskLevel("Medium");
//        list.add(d2);
//
//        Device d3 = new Device();
//        d3.setIp("45.122.7.201");
//        d3.setVendor("Axis Communications");
//        d3.setModel("Q3505-VE Mk II");
//        d3.setFirmwareAgeDays(60);
//        d3.setCveCount(0);
//        d3.setRiskScore(28.6);
//        d3.setRiskLevel("Low");
//        list.add(d3);
//
//        return list;
//    }
//}
