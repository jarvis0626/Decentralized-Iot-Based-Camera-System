package com.dics.dics_backend.shodan.service;

import com.dics.dics_backend.Model.AuditLog;
import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.AuditLogRepo;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.shodan.model.ScanFailure;
import com.dics.dics_backend.shodan.model.ScanJob;
import com.dics.dics_backend.shodan.model.ShodanDevice;
import com.dics.dics_backend.shodan.repo.ScanFailureRepository;
import com.dics.dics_backend.shodan.repo.ScanJobRepository;
import com.dics.dics_backend.shodan.repo.ShodanDeviceRepository;
import com.dics.dics_backend.ws.ScanWebSocket;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.net.InetAddress;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ShodanService {

    private static final Logger log = LoggerFactory.getLogger(ShodanService.class);
    private static final String SHODAN_SEARCH_URL = "https://api.shodan.io/shodan/host/search";
    private static final Pattern CIDR_PATTERN = Pattern.compile("^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)/(\\d|[12]\\d|3[0-2])$");
    private static final int PAGE_SIZE = 100;
    private static final int MAX_RETRIES = 3;

    private final ObjectMapper mapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    private final ScanJobRepository scanJobRepository;
    private final ShodanDeviceRepository shodanDeviceRepository;
    private final ScanFailureRepository scanFailureRepository;
    private final ThreatEngine threatEngine;
    private final DeviceRepo deviceRepo;
    private final AuditLogRepo auditLogRepo;
    private final ScanWebSocket scanWebSocket;

    @Value("${SHODAN_API_KEY:}")
    private String shodanApiKey;

    @Value("${SCANNING_ENABLED:false}")
    private String scanningEnabled;

    @Value("${BLACKLISTED_CIDRS:10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,127.0.0.0/8}")
    private String blacklistedCidrs;

    @Value("${MAX_SHODAN_RESULTS:1000}")
    private Integer defaultMaxResults;

    @Value("${DEMO_MODE:false}")
    private String demoMode;

    public ShodanService(ScanJobRepository scanJobRepository,
                         ShodanDeviceRepository shodanDeviceRepository,
                         ScanFailureRepository scanFailureRepository,
                         ThreatEngine threatEngine,
                         DeviceRepo deviceRepo,
                         AuditLogRepo auditLogRepo,
                         ScanWebSocket scanWebSocket) {
        this.scanJobRepository = scanJobRepository;
        this.shodanDeviceRepository = shodanDeviceRepository;
        this.scanFailureRepository = scanFailureRepository;
        this.threatEngine = threatEngine;
        this.deviceRepo = deviceRepo;
        this.auditLogRepo = auditLogRepo;
        this.scanWebSocket = scanWebSocket;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    public String enqueueRangeJob(String cidr,
                                  String query,
                                  Integer maxResults,
                                  boolean mergeWithGlobal,
                                  boolean demo,
                                  String actor,
                                  String actorIp,
                                  String userAgent) {

        validateCidr(cidr);
        enforceBlacklist(cidr);

        int cappedMax = Math.min(maxResults == null ? defaultMaxResults : maxResults, 10_000);

        if (!demo && !isScanningEnabled()) {
            throw new IllegalStateException("Scanning disabled. Set SCANNING_ENABLED=true to enable.");
        }

        if (!demo && !StringUtils.hasText(shodanApiKey)) {
            throw new IllegalStateException("SHODAN_API_KEY not set");
        }

        String jobId = "shodan-" + UUID.randomUUID();
        ScanJob job = ScanJob.builder()
                .jobId(jobId)
                .type("shodan-range")
                .cidr(cidr)
                .query(query)
                .status("queued")
                .maxResults(cappedMax)
                .mergeWithGlobal(mergeWithGlobal)
                .build();
        scanJobRepository.save(job);

        auditLog(actor, actorIp, userAgent, "START_SHODAN_RANGE", jobId);
        scanWebSocket.broadcastJobStarted(job);

        CompletableFuture.runAsync(() -> runJob(job, mergeWithGlobal, demo), executor)
                .exceptionally(ex -> {
                    log.error("Job {} failed to start: {}", jobId, ex.getMessage());
                    recordFailure(jobId, ex);
                    return null;
                });

        return jobId;
    }

    public Optional<ScanJob> getJob(String jobId) {
        return scanJobRepository.findById(jobId);
    }

    public void retryJob(String jobId, boolean mergeWithGlobal) {
        ScanJob job = scanJobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found"));
        job.setStatus("queued");
        job.setLastError(null);
        job.setProcessedCount(0);
        job.setTotalFound(0);
        scanJobRepository.save(job);
        CompletableFuture.runAsync(() -> runJob(job, mergeWithGlobal, false), executor)
                .exceptionally(ex -> {
                    recordFailure(jobId, ex);
                    return null;
                });
    }

    private void runJob(ScanJob job, boolean mergeWithGlobal, boolean demo) {
        job.setStatus("running");
        scanJobRepository.save(job);
        scanWebSocket.broadcastJobProgress(job.getJobId(), 0, job.getTotalFound(), 0);

        try {
            List<JsonNode> matches = demo || Boolean.parseBoolean(demoMode)
                    ? loadSampleMatches()
                    : fetchFromShodan(job);

            job.setTotalFound(matches.size());
            scanJobRepository.save(job);

            int processed = 0;
            for (JsonNode match : matches) {
                ShodanDevice device = toDevice(match);
                ThreatEngine.ThreatResult threat = threatEngine.assess(device);
                device.setThreatScore(threat.getThreatScore());
                device.setCveList(threat.getCves());
                device.setRawShodan(mapper.convertValue(match, Map.class));
                device.setMerged(Boolean.FALSE);
                device.setLastSeen(OffsetDateTime.now());
                device.setFirstSeen(device.getFirstSeen() == null ? OffsetDateTime.now() : device.getFirstSeen());

                ShodanDevice saved = shodanDeviceRepository.findFirstByIpAndSource(device.getIp(), "shodan")
                        .map(existing -> mergeDevices(existing, device))
                        .orElse(device);

                saved = shodanDeviceRepository.save(saved);

                if (mergeWithGlobal) {
                    mergeIntoGlobalDevice(saved);
                    saved.setMerged(true);
                }

                scanWebSocket.broadcastDevice(job.getJobId(), saved);

                processed++;
                job.setProcessedCount(processed);
                scanJobRepository.save(job);
                if (processed % 5 == 0 || processed == matches.size()) {
                    scanWebSocket.broadcastJobProgress(job.getJobId(), processed, matches.size(), processed);
                }
            }

            job.setStatus("finished");
            scanJobRepository.save(job);
            scanWebSocket.broadcastJobFinished(job.getJobId(), job.getTotalFound(), job.getProcessedCount());

        } catch (Exception ex) {
            log.error("Job {} failed: {}", job.getJobId(), ex.getMessage(), ex);
            job.setStatus("failed");
            job.setLastError(ex.getMessage());
            scanJobRepository.save(job);
            recordFailure(job.getJobId(), ex);
            scanWebSocket.broadcastJobFinished(job.getJobId(), job.getTotalFound(), job.getProcessedCount());
        }
    }

    private List<JsonNode> fetchFromShodan(ScanJob job) throws Exception {
        List<JsonNode> all = new ArrayList<>();
        int page = 1;
        int fetched = 0;
        String query = buildQuery(job.getCidr(), job.getQuery());

        while (fetched < job.getMaxResults()) {
            try {
                String url = SHODAN_SEARCH_URL + "?key=" + shodanApiKey +
                        "&query=" + java.net.URLEncoder.encode(query, java.nio.charset.StandardCharsets.UTF_8) +
                        "&page=" + page;
                String response = restTemplate.getForObject(url, String.class);
                if (!StringUtils.hasText(response)) break;
                JsonNode root = mapper.readTree(response);
                JsonNode matches = root.path("matches");
                if (!matches.isArray() || matches.isEmpty()) break;
                for (JsonNode m : matches) {
                    all.add(m);
                    fetched++;
                    if (fetched >= job.getMaxResults()) break;
                }
                int total = root.path("total").asInt(fetched);
                job.setTotalFound(total);
                scanJobRepository.save(job);
                page++;
            } catch (HttpClientErrorException.TooManyRequests e) {
                handleRateLimit(page, e);
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                    throw new IllegalStateException("SHODAN_API_KEY not set");
                }
                throw e;
            }
        }
        return all;
    }

    protected void handleRateLimit(int page, HttpClientErrorException.TooManyRequests e) throws InterruptedException {
        log.warn("Shodan rate limit on page {}: {}", page, e.getMessage());
        long delay = 1000;
        for (int i = 0; i < MAX_RETRIES; i++) {
            Thread.sleep(delay);
            delay *= 2;
        }
    }

    private List<JsonNode> loadSampleMatches() throws Exception {
        try (InputStream in = new ClassPathResource("sample-data/shodan_sample.json").getInputStream()) {
            JsonNode root = mapper.readTree(in);
            if (root.isArray()) {
                List<JsonNode> list = new ArrayList<>();
                root.forEach(list::add);
                return list;
            }
            JsonNode matches = root.path("matches");
            List<JsonNode> list = new ArrayList<>();
            if (matches.isArray()) {
                matches.forEach(list::add);
            }
            return list;
        }
    }

    private String buildQuery(String cidr, String extra) {
        String base = "net:" + cidr;
        if (StringUtils.hasText(extra)) {
            return base + " " + extra.trim();
        }
        return base;
    }

    private ShodanDevice toDevice(JsonNode match) {
        ShodanDevice.ShodanDeviceBuilder builder = ShodanDevice.builder();
        builder.ip(match.path("ip_str").asText(match.path("ip").asText("unknown")));
        builder.source("shodan");
        builder.product(match.path("product").asText(null));
        builder.vendor(match.path("org").asText(null));
        builder.model(match.path("devicetype").asText(match.path("product").asText(null)));
        builder.cpe(extractCpe(match));
        builder.asn(match.path("asn").asText(null));
        builder.isp(match.path("isp").asText(null));
        builder.country(match.path("location").path("country_name").asText(match.path("location").path("country_code").asText(null)));
        builder.city(match.path("location").path("city").asText(null));
        builder.lat(match.path("location").path("latitude").isNumber() ? match.path("location").path("latitude").asDouble() : null);
        builder.lon(match.path("location").path("longitude").isNumber() ? match.path("location").path("longitude").asDouble() : null);
        builder.firstSeen(OffsetDateTime.now());
        builder.lastSeen(OffsetDateTime.now());

        Map<String, String> banners = new HashMap<>();
        List<Integer> ports = new ArrayList<>();
        if (match.path("port").isInt()) {
            ports.add(match.path("port").asInt());
            banners.put(String.valueOf(match.path("port").asInt()), match.path("data").asText(""));
        }
        if (match.path("ports").isArray()) {
            match.path("ports").forEach(p -> {
                if (p.isInt()) ports.add(p.asInt());
            });
        }
        builder.ports(ports);
        builder.banners(banners);

        return builder.build();
    }

    private String extractCpe(JsonNode match) {
        JsonNode cpeNode = match.path("cpe");
        if (cpeNode.isArray() && cpeNode.size() > 0) {
            return cpeNode.get(0).asText();
        }
        return null;
    }

    private ShodanDevice mergeDevices(ShodanDevice existing, ShodanDevice incoming) {
        existing.setLastSeen(OffsetDateTime.now());
        if (incoming.getVendor() != null) existing.setVendor(incoming.getVendor());
        if (incoming.getProduct() != null) existing.setProduct(incoming.getProduct());
        if (incoming.getModel() != null) existing.setModel(incoming.getModel());
        if (incoming.getThreatScore() != null) existing.setThreatScore(Math.max(
                Optional.ofNullable(existing.getThreatScore()).orElse(0.0),
                incoming.getThreatScore()));
        if (incoming.getCveList() != null) {
            Set<String> merged = new LinkedHashSet<>();
            if (existing.getCveList() != null) merged.addAll(existing.getCveList());
            merged.addAll(incoming.getCveList());
            existing.setCveList(new ArrayList<>(merged));
        }
        if (incoming.getPorts() != null) {
            Set<Integer> mergedPorts = new LinkedHashSet<>();
            if (existing.getPorts() != null) mergedPorts.addAll(existing.getPorts());
            mergedPorts.addAll(incoming.getPorts());
            existing.setPorts(new ArrayList<>(mergedPorts));
        }
        if (incoming.getBanners() != null) {
            Map<String, String> banners = existing.getBanners() == null ? new HashMap<>() : new HashMap<>(existing.getBanners());
            banners.putAll(incoming.getBanners());
            existing.setBanners(banners);
        }
        existing.setRawShodan(incoming.getRawShodan());
        existing.setLat(incoming.getLat() != null ? incoming.getLat() : existing.getLat());
        existing.setLon(incoming.getLon() != null ? incoming.getLon() : existing.getLon());
        existing.setCountry(incoming.getCountry() != null ? incoming.getCountry() : existing.getCountry());
        existing.setCity(incoming.getCity() != null ? incoming.getCity() : existing.getCity());
        return existing;
    }

    private void mergeIntoGlobalDevice(ShodanDevice shodanDevice) {
        try {
            deviceRepo.findFirstByIp(shodanDevice.getIp()).ifPresent(existing -> {
                existing.setSource("shodan");
                existing.setGeoLat(shodanDevice.getLat());
                existing.setGeoLon(shodanDevice.getLon());
                existing.setVendor(shodanDevice.getVendor());
                existing.setModel(shodanDevice.getModel());
                existing.setRiskScore(Math.max(
                        Optional.ofNullable(existing.getRiskScore()).orElse(0.0),
                        Optional.ofNullable(shodanDevice.getThreatScore()).orElse(0.0) * 100));
                if (existing.getCveIds() != null && shodanDevice.getCveList() != null) {
                    Set<String> merged = new LinkedHashSet<>(existing.getCveIds());
                    merged.addAll(shodanDevice.getCveList());
                    existing.setCveIds(new ArrayList<>(merged));
                }
                deviceRepo.save(existing);
            });
        } catch (Exception e) {
            log.warn("Failed to merge Shodan device {} into global inventory: {}", shodanDevice.getIp(), e.getMessage());
        }
    }

    private void recordFailure(String jobId, Throwable ex) {
        scanFailureRepository.save(ScanFailure.builder()
                .jobId(jobId)
                .errorMessage(ex.getMessage())
                .stacktrace(Arrays.stream(ex.getStackTrace())
                        .map(StackTraceElement::toString)
                        .collect(Collectors.joining("\n")))
                .build());
    }

    private void auditLog(String actor, String actorIp, String userAgent, String action, String resource) {
        try {
            AuditLog entry = AuditLog.builder()
                    .actor(actor)
                    .actorIp(actorIp)
                    .userAgent(userAgent)
                    .action(action)
                    .resource(resource)
                    .createdAt(OffsetDateTime.now())
                    .detailsJson("{}")
                    .build();
            auditLogRepo.save(entry);
        } catch (Exception e) {
            log.debug("Audit log failed: {}", e.getMessage());
        }
    }

    protected void validateCidr(String cidr) {
        if (!StringUtils.hasText(cidr) || !CIDR_PATTERN.matcher(cidr.trim()).matches()) {
            throw new IllegalArgumentException("Invalid CIDR format");
        }
    }

    private void enforceBlacklist(String cidr) {
        String[] blocked = blacklistedCidrs.split(",");
        for (String b : blocked) {
            if (!StringUtils.hasText(b)) continue;
            if (rangesOverlap(cidr.trim(), b.trim())) {
                throw new IllegalStateException("CIDR intersects with blacklisted range: " + b.trim());
            }
        }
    }

    private boolean rangesOverlap(String a, String b) {
        try {
            long[] rangeA = rangeFromCidr(a);
            long[] rangeB = rangeFromCidr(b);
            return rangeA[0] <= rangeB[1] && rangeB[0] <= rangeA[1];
        } catch (Exception e) {
            return false;
        }
    }

    private long[] rangeFromCidr(String cidr) throws Exception {
        String[] parts = cidr.split("/");
        int prefix = Integer.parseInt(parts[1]);
        byte[] addr = InetAddress.getByName(parts[0]).getAddress();
        long ip = 0;
        for (byte b : addr) {
            ip = (ip << 8) | (b & 0xFF);
        }
        long mask = prefix == 0 ? 0 : (~0L << (32 - prefix));
        return new long[]{ip & mask, (ip & mask) | (~mask & 0xFFFFFFFFL)};
    }

    private boolean isScanningEnabled() {
        return Boolean.parseBoolean(scanningEnabled);
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RangeRequest {
        private String cidr;
        private String query;
        @com.fasterxml.jackson.annotation.JsonProperty("max_results")
        private Integer max_results;
        @com.fasterxml.jackson.annotation.JsonProperty("merge_with_global")
        private Boolean merge_with_global;
        private Boolean demo;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class JobStatusResponse {
        private String job_id;
        private String status;
        private Integer total_found;
        private Integer processed;
        private String cidr;
        private String query;
        private Boolean merge_with_global;
        private Integer max_results;
        private String last_error;
    }
}

