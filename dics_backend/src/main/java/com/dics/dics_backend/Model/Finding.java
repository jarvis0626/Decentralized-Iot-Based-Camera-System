package com.dics.dics_backend.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "finding")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Finding {

    @Id
    @Column(name = "id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private Device device;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private PentestJob job;

    @Column(name = "category")
    private String category;

    @Column(name = "title", length = 256)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "severity")
    private String severity;

    @Column(name = "cvss_base")
    private Double cvssBase;

    @Column(name = "cve_id")
    private String cveId;

    @Column(name = "exploit_prob")
    private Double exploitProb;

    @Column(name = "remediation", columnDefinition = "TEXT")
    private String remediation;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence", columnDefinition = "jsonb")
    private Object evidence;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @PrePersist
    public void onCreate() {
        this.id = this.id == null ? UUID.randomUUID() : this.id;
        this.createdAt = this.createdAt == null ? OffsetDateTime.now() : this.createdAt;
    }
}

