package com.dics.dics_backend.shodan.model;

import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "devices")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShodanDevice {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "ip", nullable = false, length = 64)
    private String ip;

    @Column(name = "source", nullable = false, length = 32)
    private String source;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_shodan", columnDefinition = "jsonb")
    private Map<String, Object> rawShodan;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "ports", columnDefinition = "integer[]")
    private List<Integer> ports;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "banners", columnDefinition = "jsonb")
    private Map<String, String> banners;

    @Column(name = "vendor", length = 128)
    private String vendor;

    @Column(name = "product", length = 128)
    private String product;

    @Column(name = "model", length = 128)
    private String model;

    @Column(name = "cpe", length = 256)
    private String cpe;

    @Column(name = "asn", length = 64)
    private String asn;

    @Column(name = "isp", length = 128)
    private String isp;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lon")
    private Double lon;

    @Column(name = "country", length = 64)
    private String country;

    @Column(name = "city", length = 128)
    private String city;

    @Column(name = "first_seen")
    private OffsetDateTime firstSeen;

    @Column(name = "last_seen")
    private OffsetDateTime lastSeen;

    @Column(name = "threat_score")
    private Double threatScore;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "cve_list", columnDefinition = "text[]")
    private List<String> cveList;

    @Column(name = "merged")
    private Boolean merged;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        if (firstSeen == null) firstSeen = now;
        if (lastSeen == null) lastSeen = now;
        if (source == null) source = "shodan";
        if (ports == null) ports = new ArrayList<>();
        if (cveList == null) cveList = new ArrayList<>();
        if (merged == null) merged = false;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = OffsetDateTime.now();
        if (lastSeen == null) {
            lastSeen = updatedAt;
        }
    }
}

