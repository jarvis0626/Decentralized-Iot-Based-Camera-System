package com.dics.dics_backend.shodan.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Entity
@Table(name = "scan_jobs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanJob {

    @Id
    @Column(name = "job_id", length = 64)
    private String jobId;

    @Column(name = "type", nullable = false, length = 64)
    private String type;

    @Column(name = "cidr", nullable = false, length = 64)
    private String cidr;

    @Column(name = "query")
    private String query;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "total_found")
    private Integer totalFound;

    @Column(name = "processed_count")
    private Integer processedCount;

    @Column(name = "max_results")
    private Integer maxResults;

    @Column(name = "merge_with_global")
    private Boolean mergeWithGlobal;

    @Column(name = "last_error")
    private String lastError;

    @PrePersist
    public void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (processedCount == null) processedCount = 0;
        if (totalFound == null) totalFound = 0;
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }
}

