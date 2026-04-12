package com.dics.dics_backend.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.OffsetDateTime;

@Entity
@Table(name = "audit_log")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "actor", length = 128)
    private String actor;

    @Column(name = "actor_ip")
    private String actorIp;

    @Column(name = "action", nullable = false, length = 128)
    private String action;

    @Column(name = "resource", length = 256)
    private String resource;

    @Column(name = "details", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;
}

