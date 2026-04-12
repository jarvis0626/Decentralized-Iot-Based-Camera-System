package com.dics.dics_backend.Repo;

import com.dics.dics_backend.Model.VideoHashLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VideoHashLogRepository extends JpaRepository<VideoHashLog, Long> {

    /**
     * Find the latest hash log for a specific camera and segment time range.
     */
    @Query("SELECT v FROM VideoHashLog v WHERE v.cameraId = :cameraId " +
           "AND v.segmentStart = :segmentStart AND v.segmentEnd = :segmentEnd " +
           "ORDER BY v.createdAt DESC")
    Optional<VideoHashLog> findLatestByCameraAndSegment(
            @Param("cameraId") String cameraId,
            @Param("segmentStart") LocalDateTime segmentStart,
            @Param("segmentEnd") LocalDateTime segmentEnd
    );

    /**
     * Find all hash logs for a camera within a date range.
     */
    @Query("SELECT v FROM VideoHashLog v WHERE v.cameraId = :cameraId " +
           "AND v.segmentStart >= :startDate AND v.segmentEnd <= :endDate " +
           "ORDER BY v.segmentStart ASC")
    List<VideoHashLog> findByCameraIdAndDateRange(
            @Param("cameraId") String cameraId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    /**
     * Find all logs that have been submitted to blockchain.
     */
    @Query("SELECT v FROM VideoHashLog v WHERE v.blockchainTxId IS NOT NULL " +
           "ORDER BY v.blockchainSubmittedAt DESC")
    List<VideoHashLog> findAllSubmittedToBlockchain();

    /**
     * Find logs that haven't been submitted to blockchain yet.
     */
    @Query("SELECT v FROM VideoHashLog v WHERE v.blockchainTxId IS NULL " +
           "ORDER BY v.createdAt ASC")
    List<VideoHashLog> findPendingBlockchainSubmission();

    /**
     * Find all hash logs for a camera by camera ID.
     */
    List<VideoHashLog> findByCameraId(String cameraId);
}

