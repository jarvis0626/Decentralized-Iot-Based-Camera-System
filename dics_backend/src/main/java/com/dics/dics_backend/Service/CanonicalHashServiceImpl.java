package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;
import com.dics.dics_backend.Util.CanonicalJsonUtil;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Implementation of CanonicalHashService.
 * Handles canonicalization and hashing of video metadata.
 */
@Service
public class CanonicalHashServiceImpl implements CanonicalHashService {

    private static final DateTimeFormatter ISO_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneOffset.UTC);

    public CanonicalHashServiceImpl() {}

    @Override
    public String toCanonicalJson(VideoMetadataDto metadata) {
        Map<String, Object> canonicalMap = new LinkedHashMap<>();
        canonicalMap.put("camera_id", safeString(metadata.getCameraId()));
        canonicalMap.put("dvr_id", safeString(metadata.getDvrId()));
        canonicalMap.put("segment_start", formatUtc(metadata.getSegmentStart()));
        canonicalMap.put("segment_end", formatUtc(metadata.getSegmentEnd()));
        canonicalMap.put("duration_seconds", metadata.getDurationSeconds() != null ? metadata.getDurationSeconds() : 0L);
        canonicalMap.put("file_size_bytes", metadata.getFileSizeBytes() != null ? metadata.getFileSizeBytes() : 0L);
        canonicalMap.put("video_checksum", safeString(metadata.getVideoChecksum()));
        canonicalMap.put("firmware_version", safeString(metadata.getFirmwareVersion()));
        canonicalMap.put("metadata_version", safeString(metadata.getMetadataVersion()));

        return CanonicalJsonUtil.toCanonicalJson(canonicalMap);
    }

    @Override
    public String toCanonicalJson(Object data) throws Exception {
        // Use the utility class which handles recursive canonicalization
        return CanonicalJsonUtil.toCanonicalJson(data);
    }

    @Override
    public String computeCanonicalHash(VideoMetadataDto metadata) throws Exception {
        String canonicalJson = toCanonicalJson(metadata);
        return sha256Hex(canonicalJson);
    }

    @Override
    public String computeCanonicalHash(Object data) throws Exception {
        String canonicalJson = toCanonicalJson(data);
        return sha256Hex(canonicalJson);
    }

    @Override
    public String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Error computing SHA-256 hash", e);
        }
    }

    private String safeString(String value) {
        return value != null ? value : "";
    }

    private String formatUtc(LocalDateTime value) {
        if (value == null) {
            return "";
        }
        return ISO_UTC.format(value.atOffset(ZoneOffset.UTC).toInstant());
    }
}

