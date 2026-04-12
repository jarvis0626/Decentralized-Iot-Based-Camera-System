package com.dics.dics_backend.Controller;

import com.dics.dics_backend.shodan.model.ScanJob;
import com.dics.dics_backend.shodan.service.ShodanService;
import com.dics.dics_backend.shodan.service.ShodanService.JobStatusResponse;
import com.dics.dics_backend.shodan.service.ShodanService.RangeRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/scan")
public class ShodanRangeController {

    private static final Logger log = LoggerFactory.getLogger(ShodanRangeController.class);

    private final ShodanService shodanService;

    @Value("${ADMIN_API_KEY:}")
    private String adminApiKey;

    public ShodanRangeController(ShodanService shodanService) {
        this.shodanService = shodanService;
    }

    @PostMapping("/shodan-range")
    public ResponseEntity<?> startShodanRange(@RequestBody RangeRequest request,
                                              @RequestHeader(value = "X-API-KEY", required = false) String apiKey,
                                              @RequestHeader(value = "Authorization", required = false) String auth,
                                              @RequestHeader(value = "X-Forwarded-For", required = false) String actorIp,
                                              @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        try {
            requireAdmin(apiKey, auth);
            if (request.getMax_results() != null && request.getMax_results() > 10_000) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "max_results exceeds hard cap of 10000"));
            }

            boolean demo = Boolean.TRUE.equals(request.getDemo());
            String jobId = shodanService.enqueueRangeJob(
                    request.getCidr(),
                    request.getQuery(),
                    request.getMax_results(),
                    Boolean.TRUE.equals(request.getMerge_with_global()),
                    demo,
                    "api",
                    actorIp,
                    userAgent
            );
            return ResponseEntity.accepted().body(Map.of(
                    "job_id", jobId,
                    "queued", true
            ));
        } catch (IllegalStateException e) {
            String msg = e.getMessage();
            if (msg != null && msg.contains("SHODAN_API_KEY")) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "SHODAN_API_KEY not set"));
            }
            if (msg != null && msg.contains("disabled")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", msg));
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", msg));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to start shodan-range scan: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<?> getJob(@PathVariable("jobId") String jobId) {
        return shodanService.getJob(jobId)
                .<ResponseEntity<?>>map(job -> ResponseEntity.ok(toResponse(job)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "job not found")));
    }

    @PostMapping("/jobs/{jobId}/retry")
    public ResponseEntity<?> retryJob(@PathVariable("jobId") String jobId,
                                      @RequestParam(value = "merge_with_global", defaultValue = "false") boolean mergeWithGlobal,
                                      @RequestHeader(value = "X-API-KEY", required = false) String apiKey,
                                      @RequestHeader(value = "Authorization", required = false) String auth) {
        try {
            requireAdmin(apiKey, auth);
            shodanService.retryJob(jobId, mergeWithGlobal);
            return ResponseEntity.ok(Map.of("job_id", jobId, "retry", "started"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    private JobStatusResponse toResponse(ScanJob job) {
        return JobStatusResponse.builder()
                .job_id(job.getJobId())
                .status(job.getStatus())
                .total_found(job.getTotalFound())
                .processed(job.getProcessedCount())
                .cidr(job.getCidr())
                .query(job.getQuery())
                .merge_with_global(job.getMergeWithGlobal())
                .max_results(job.getMaxResults())
                .last_error(job.getLastError())
                .build();
    }

    private void requireAdmin(String headerKey, String authHeader) {
        if (!org.springframework.util.StringUtils.hasText(adminApiKey)) {
            return; // no admin key configured, allow for demo
        }
        String bearer = authHeader != null && authHeader.startsWith("Bearer ") ? authHeader.substring(7) : null;
        if (!adminApiKey.equals(headerKey) && !adminApiKey.equals(bearer)) {
            throw new IllegalStateException("admin authentication failed");
        }
    }
}

