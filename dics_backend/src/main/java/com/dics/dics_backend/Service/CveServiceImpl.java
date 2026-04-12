package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Cve;
import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.CveRepo;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Service.CveService;
import com.dics.dics_backend.Util.RiskCalculator; // <-- Added import

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class CveServiceImpl implements CveService {

    private final CveRepo cveRepo;
    private final DeviceRepo deviceRepo;
    private final RestTemplate rest = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${dics.nvd.base-url:}")
    private String nvdBaseUrl;

    private static final String FALLBACK_CVE_RESOURCE = "cve_data.json";

    public CveServiceImpl(CveRepo cveRepo, DeviceRepo deviceRepo) {
        this.cveRepo = cveRepo;
        this.deviceRepo = deviceRepo;
    }

    @Override
    @Transactional
    public List<Cve> fetchAndSaveCvesForDevice(Device device) throws Exception {

        if (device == null) return Collections.emptyList();

        if (device.getId() == null) {
            device = deviceRepo.save(device);
        }

        StringBuilder kw = new StringBuilder();
        if (device.getVendor() != null && !device.getVendor().isBlank()) kw.append(device.getVendor());
        if (device.getModel() != null && !device.getModel().isBlank()) {
            if (kw.length() > 0) kw.append(" ");
            kw.append(device.getModel());
        }
        if (device.getFirmwareVersion() != null && !device.getFirmwareVersion().isBlank()) {
            if (kw.length() > 0) kw.append(" ");
            kw.append(device.getFirmwareVersion());
        }

        if (kw.length() == 0) {
            if (device.getModel() == null || device.getModel().isBlank()) return Collections.emptyList();
            kw.append(device.getModel());
        }

        List<Cve> found = new ArrayList<>();

        // ------------------- NVD LIVE FETCH -------------------
        if (nvdBaseUrl != null && !nvdBaseUrl.isBlank()) {
            try {
                String keyword = URLEncoder.encode(kw.toString(), StandardCharsets.UTF_8);
                String url = nvdBaseUrl.replace("{keyword}", keyword);
                String resp = rest.getForObject(url, String.class);
                if (resp != null && !resp.isBlank()) {
                    JsonNode root = mapper.readTree(resp);
                    JsonNode vulns = root.path("vulnerabilities");
                    if (vulns.isArray() && vulns.size() > 0) {
                        for (int i = 0; i < vulns.size(); i++) {
                            JsonNode entry = vulns.get(i);
                            try {
                                JsonNode cveNode = entry.path("cve");
                                String cveId = cveNode.path("id").asText(null);
                                if (cveId == null || cveId.isBlank()) continue;
                                Cve cve = upsertCveFromJson(cveId, cveNode, entry, device);
                                if (cve != null) found.add(cve);
                            } catch (Exception e) {
                                System.err.println("Skipping CVE entry parse error: " + e.getMessage());
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                System.err.println("NVD fetch failed (" + ex.getMessage() + "), using fallback.");
            }
        }

        // ------------------- LOCAL FALLBACK -------------------
        if (found.isEmpty()) {
            try (InputStream in = new ClassPathResource(FALLBACK_CVE_RESOURCE).getInputStream()) {
                List<Map<String, Object>> idx = mapper.readValue(in, new TypeReference<List<Map<String, Object>>>() {});
                String model = device.getModel() == null ? "" : device.getModel().toLowerCase();
                String vendor = device.getVendor() == null ? "" : device.getVendor().toLowerCase();

                for (Map<String, Object> m : idx) {
                    try {
                        Object modelsObj = m.get("models");
                        if (modelsObj instanceof List) {
                            List<String> patterns = (List<String>) modelsObj;
                            boolean match = false;
                            for (String pat : patterns) {
                                String regex = pat.replace("*", ".*").toLowerCase();
                                if (model.matches("(?i)" + regex) || vendor.matches("(?i)" + regex)) {
                                    match = true;
                                    break;
                                }
                            }
                            if (!match) continue;
                        }

                        String cveId = (String) m.get("cve_id");
                        if (cveId == null || cveId.isBlank()) continue;

                        String summary = (String) m.getOrDefault("summary", "");

                        Optional<Cve> existing = cveRepo.findByCveId(cveId);
                        Cve cve = existing.orElseGet(() -> {
                            Cve c = new Cve();
                            c.setCveId(cveId);
                            c.setDescription(summary);
                            return c;
                        });

                        cve.setVendor(device.getVendor());
                        cve.setProduct(device.getModel());
                        cve.setDevice(device);

                        cveRepo.save(cve);
                        found.add(cve);

                    } catch (Exception ignored) {}
                }
            } catch (Exception ex) {
                System.err.println("Fallback CVE index failed: " + ex.getMessage());
            }
        }

        // ------------------- UPDATE DEVICE RISK -------------------
        try {
            List<Cve> byDevice = cveRepo.findByDeviceId(device.getId());
            int cveCount = (byDevice == null) ? 0 : byDevice.size();

            Double maxCvss = byDevice.stream()
                    .map(Cve::getScore)
                    .filter(Objects::nonNull)
                    .max(Double::compareTo)
                    .orElse(null);

            int openPorts = (device.getPorts() == null) ? 0 : device.getPorts().size();

            double risk = RiskCalculator.computeRisk(openPorts, cveCount, maxCvss);

            device.setCveCount(cveCount);
            device.setRiskScore(risk);
            device.setRiskLevel(RiskCalculator.level(risk));

            deviceRepo.save(device);

        } catch (Exception ex) {
            System.err.println("Failed risk update: " + ex.getMessage());
        }

        return found;
    }

    private Cve upsertCveFromJson(String cveId, JsonNode cveNode, JsonNode fullEntry, Device device) {
        try {
            Optional<Cve> existing = cveRepo.findByCveId(cveId);
            Cve cve = existing.orElseGet(Cve::new);

            cve.setCveId(cveId);

            String description;
            JsonNode descArray = cveNode.path("descriptions");
            if (descArray.isArray() && descArray.size() > 0) {
                description = descArray.get(0).path("value").asText("");
            } else description = cveNode.path("description").asText("");

            cve.setDescription(description);

            String published = fullEntry.path("published").asText("");
            if (published == null || published.isBlank())
                published = cveNode.path("published").asText("");

            cve.setPublishedDate(published);

            String severity = "UNKNOWN";
            try {
                JsonNode metrics = fullEntry.path("metrics");
                if (metrics.has("cvssMetricV31"))
                    severity = metrics.path("cvssMetricV31").get(0).path("cvssData").path("baseSeverity").asText("UNKNOWN");
            } catch (Exception ignored) {}

            cve.setSeverity(severity);
            cve.setVendor(device.getVendor());
            cve.setProduct(device.getModel());
            cve.setDevice(device);

            return cveRepo.save(cve);

        } catch (Exception e) {
            System.err.println("upsertCve failed: " + e.getMessage());
            return null;
        }
    }

    @Override
    public List<Cve> getCvesForDevice(Long deviceId) {
        return cveRepo.findByDeviceId(deviceId);
    }
}
