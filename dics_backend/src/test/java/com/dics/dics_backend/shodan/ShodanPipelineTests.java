package com.dics.dics_backend.shodan;

import com.dics.dics_backend.shodan.model.ScanJob;
import com.dics.dics_backend.shodan.model.ShodanDevice;
import com.dics.dics_backend.shodan.repo.ScanFailureRepository;
import com.dics.dics_backend.shodan.repo.ScanJobRepository;
import com.dics.dics_backend.shodan.repo.ShodanDeviceRepository;
import com.dics.dics_backend.shodan.service.ShodanService;
import com.dics.dics_backend.shodan.service.ThreatEngine;
import com.dics.dics_backend.ws.ScanWebSocket;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public class ShodanPipelineTests {

    private ShodanService buildService(RestTemplate restTemplate) {
        ShodanService service = new ShodanService(
                Mockito.mock(ScanJobRepository.class),
                Mockito.mock(ShodanDeviceRepository.class),
                Mockito.mock(ScanFailureRepository.class),
                Mockito.mock(ThreatEngine.class),
                Mockito.mock(com.dics.dics_backend.Repo.DeviceRepo.class),
                Mockito.mock(com.dics.dics_backend.Repo.AuditLogRepo.class),
                Mockito.mock(ScanWebSocket.class)
        );
        ReflectionTestUtils.setField(service, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(service, "shodanApiKey", "test-key");
        ReflectionTestUtils.setField(service, "scanningEnabled", "true");
        return service;
    }

    @Test
    void cidrValidationFails() {
        ShodanService service = buildService(new RestTemplate());
        assertThrows(IllegalArgumentException.class, () ->
                service.enqueueRangeJob("bad-cidr", "port:80", 10, false, true, "tester", "127.0.0.1", "JUnit"));
    }

    @Test
    void shodanPagingHandlesRateLimitThenSucceeds() {
        RestTemplate mockRest = Mockito.mock(RestTemplate.class);
        // First call -> 429, second call -> one match
        when(mockRest.getForObject(any(String.class), Mockito.eq(String.class)))
                .thenThrow(new HttpClientErrorException(HttpStatus.TOO_MANY_REQUESTS))
                .thenReturn("{\"matches\":[{\"ip_str\":\"1.1.1.1\",\"port\":80}],\"total\":1}");

        ShodanService service = new ShodanService(
                Mockito.mock(ScanJobRepository.class),
                Mockito.mock(ShodanDeviceRepository.class),
                Mockito.mock(ScanFailureRepository.class),
                new ThreatEngine(),
                Mockito.mock(com.dics.dics_backend.Repo.DeviceRepo.class),
                Mockito.mock(com.dics.dics_backend.Repo.AuditLogRepo.class),
                Mockito.mock(ScanWebSocket.class)
        ) {
            @Override
            protected void handleRateLimit(int page, HttpClientErrorException.TooManyRequests e) {
                // skip sleep in tests
            }
        };
        ReflectionTestUtils.setField(service, "restTemplate", mockRest);
        ReflectionTestUtils.setField(service, "shodanApiKey", "test-key");
        ReflectionTestUtils.setField(service, "scanningEnabled", "true");

        ScanJob job = ScanJob.builder()
                .jobId("job1")
                .cidr("1.1.1.0/24")
                .maxResults(1)
                .build();

        List<?> results = (List<?>) ReflectionTestUtils.invokeMethod(service, "fetchFromShodan", job);
        assertNotNull(results);
        assertEquals(1, results.size());
    }

    @Test
    void threatEngineScoringMatchesVector() {
        ThreatEngine engine = new ThreatEngine();
        ReflectionTestUtils.setField(engine, "mlEndpoint", "");

        ShodanDevice device = ShodanDevice.builder()
                .ip("8.8.8.8")
                .ports(List.of(80, 554, 8080, 443))
                .banners(Map.of("554", "RTSP/1.0 200 OK", "80", "default password warning"))
                .cveList(List.of("CVE-2023-0001"))
                .lastSeen(java.time.OffsetDateTime.now())
                .build();

        ThreatEngine.ThreatResult result = engine.assess(device);
        assertTrue(result.getThreatScore() > 0.55 && result.getThreatScore() < 0.7, "Threat score within expected vector");
        assertEquals(1, result.getCves().size());
        assertTrue(result.isRiskyBanner());
    }
}

