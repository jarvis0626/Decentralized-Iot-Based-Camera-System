package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.AuditLog;
import com.dics.dics_backend.Repo.AuditLogRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Centralizes scanning safety controls:
 * - Global SCANNING_ENABLED env gate
 * - Runtime admin approval state
 * - CIDR blacklist checks (basic string/contains checks for demo)
 * - Audit logging for sensitive actions
 *
 * This service does NOT perform any real network I/O itself.
 */
@Service
public class ScanningSafetyService {

    private static final Logger logger = LoggerFactory.getLogger(ScanningSafetyService.class);

    @Value("${dics.scanning.enabled:false}")
    private boolean scanningEnabledEnv;

    @Value("${dics.scanning.demo-mode-default:true}")
    private boolean demoModeDefault;

    @Value("#{'${dics.scanning.blacklist-cidrs:10.0.0.0/8,192.168.0.0/16}'.split(',')}")
    private List<String> blacklistCidrs;

    private final AuditLogRepo auditLogRepo;

    // In-memory runtime flag that admin can toggle via API (still gated by env).
    private volatile boolean adminApproved = false;

    public ScanningSafetyService(AuditLogRepo auditLogRepo) {
        this.auditLogRepo = auditLogRepo;
    }

    public boolean isEnvEnabled() {
        return scanningEnabledEnv;
    }

    public boolean isAdminApproved() {
        return adminApproved;
    }

    public boolean isScanningAllowed() {
        // Both env and runtime approval must be true
        return scanningEnabledEnv && adminApproved;
    }

    public boolean isDemoModeDefault() {
        return demoModeDefault;
    }

    /**
     * Validate list of target CIDRs/IPs against blacklist; returns a set of
     * disallowed targets. For demo, we just check if target string starts with
     * private ranges or equals "0.0.0.0/0".
     */
    public Set<String> findDisallowedTargets(List<String> targets) {
        Set<String> blocked = new HashSet<>();
        if (targets == null) return blocked;

        for (String t : targets) {
            if (!StringUtils.hasText(t)) continue;
            String target = t.trim();
            if ("0.0.0.0/0".equals(target)) {
                blocked.add(target);
                continue;
            }
            if (target.startsWith("10.") || target.startsWith("192.168.") || target.startsWith("172.16.")
                    || target.startsWith("127.") || target.startsWith("0.")) {
                blocked.add(target);
            }
        }
        return blocked;
    }

    /**
     * Admin approval flow: requires SCANNING_ENABLED env to be true. If env is false,
     * this will not enable scanning but still records an audit log.
     */
    public boolean approveScanning(String actor, String justification, String clientIp, String userAgent) {
        AuditLog log = AuditLog.builder()
                .createdAt(OffsetDateTime.now())
                .actor(actor)
                .actorIp(clientIp)
                .action("ADMIN_ENABLE_SCANNING")
                .resource("global-scanner")
                .detailsJson("{\"justification\":\"" + (justification == null ? "" : justification.replace("\"", "'")) +
                        "\",\"envEnabled\":" + scanningEnabledEnv + "}")
                .userAgent(userAgent)
                .build();
        auditLogRepo.save(log);

        if (!scanningEnabledEnv) {
            logger.warn("Admin attempted to enable scanning but SCANNING_ENABLED env is false");
            this.adminApproved = false;
            return false;
        }

        this.adminApproved = true;
        logger.info("Admin approved live scanning with justification id={}", UUID.randomUUID());
        return true;
    }

    public void recordAudit(String actor, String action, String resource, String detailsJson, String clientIp, String userAgent) {
        AuditLog log = AuditLog.builder()
                .createdAt(OffsetDateTime.now())
                .actor(actor)
                .actorIp(clientIp)
                .action(action)
                .resource(resource)
                .detailsJson(detailsJson)
                .userAgent(userAgent)
                .build();
        auditLogRepo.save(log);
    }
}

