package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.VideoMetadataDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test vectors for canonical JSON + SHA-256 hashing.
 */
public class CanonicalHashServiceImplTest {

    private CanonicalHashServiceImpl canonicalHashService;

    @BeforeEach
    void setUp() {
        canonicalHashService = new CanonicalHashServiceImpl();
    }

    @Test
    void canonicalJson_deterministicOrdering() throws Exception {
        VideoMetadataDto metadata = baseMetadataBuilder()
                .cameraId("CAM-001")
                .videoChecksum("abcd")
                .build();

        String canonicalJson = canonicalHashService.toCanonicalJson(metadata);

        assertThat(canonicalJson).isEqualTo("{\"camera_id\":\"CAM-001\",\"dvr_id\":\"DVR-9\",\"duration_seconds\":600,\"file_size_bytes\":1200000,\"firmware_version\":\"1.0.0\",\"metadata_version\":\"1.0\",\"segment_end\":\"2025-01-01T12:10:00Z\",\"segment_start\":\"2025-01-01T12:00:00Z\",\"video_checksum\":\"abcd\"}");
    }

    @Test
    void canonicalHash_vector1() throws Exception {
        VideoMetadataDto metadata = baseMetadataBuilder().cameraId("CAM-001").build();
        String expectedCanonical = "{\"camera_id\":\"CAM-001\",\"dvr_id\":\"DVR-9\",\"duration_seconds\":600,\"file_size_bytes\":1200000,\"firmware_version\":\"1.0.0\",\"metadata_version\":\"1.0\",\"segment_end\":\"2025-01-01T12:10:00Z\",\"segment_start\":\"2025-01-01T12:00:00Z\",\"video_checksum\":\"deadbeefcafebabe\"}";

        assertCanonicalAndHash(metadata, expectedCanonical);
    }

    @Test
    void canonicalHash_vector2_changesCameraId() throws Exception {
        VideoMetadataDto metadata = baseMetadataBuilder().cameraId("CAM-002").build();
        String expectedCanonical = "{\"camera_id\":\"CAM-002\",\"dvr_id\":\"DVR-9\",\"duration_seconds\":600,\"file_size_bytes\":1200000,\"firmware_version\":\"1.0.0\",\"metadata_version\":\"1.0\",\"segment_end\":\"2025-01-01T12:10:00Z\",\"segment_start\":\"2025-01-01T12:00:00Z\",\"video_checksum\":\"deadbeefcafebabe\"}";

        assertCanonicalAndHash(metadata, expectedCanonical);
    }

    @Test
    void canonicalHash_vector3_changesChecksum() throws Exception {
        VideoMetadataDto metadata = baseMetadataBuilder().videoChecksum("1111222233334444").build();
        String expectedCanonical = "{\"camera_id\":\"CAM-BASE\",\"dvr_id\":\"DVR-9\",\"duration_seconds\":600,\"file_size_bytes\":1200000,\"firmware_version\":\"1.0.0\",\"metadata_version\":\"1.0\",\"segment_end\":\"2025-01-01T12:10:00Z\",\"segment_start\":\"2025-01-01T12:00:00Z\",\"video_checksum\":\"1111222233334444\"}";

        assertCanonicalAndHash(metadata, expectedCanonical);
    }

    @Test
    void canonicalHash_vector4_nullOptionalFields() throws Exception {
        VideoMetadataDto metadata = baseMetadataBuilder()
                .firmwareVersion(null)
                .dvrId(null)
                .build();
        String expectedCanonical = "{\"camera_id\":\"CAM-BASE\",\"dvr_id\":\"\",\"duration_seconds\":600,\"file_size_bytes\":1200000,\"firmware_version\":\"\",\"metadata_version\":\"1.0\",\"segment_end\":\"2025-01-01T12:10:00Z\",\"segment_start\":\"2025-01-01T12:00:00Z\",\"video_checksum\":\"deadbeefcafebabe\"}";

        assertCanonicalAndHash(metadata, expectedCanonical);
    }

    @Test
    void canonicalHash_vector5_differentTimes() throws Exception {
        VideoMetadataDto metadata = baseMetadataBuilder()
                .segmentStart(LocalDateTime.of(2025, 1, 1, 0, 0))
                .segmentEnd(LocalDateTime.of(2025, 1, 1, 0, 30))
                .build();
        String expectedCanonical = "{\"camera_id\":\"CAM-BASE\",\"dvr_id\":\"DVR-9\",\"duration_seconds\":600,\"file_size_bytes\":1200000,\"firmware_version\":\"1.0.0\",\"metadata_version\":\"1.0\",\"segment_end\":\"2025-01-01T00:30:00Z\",\"segment_start\":\"2025-01-01T00:00:00Z\",\"video_checksum\":\"deadbeefcafebabe\"}";

        assertCanonicalAndHash(metadata, expectedCanonical);
    }

    private VideoMetadataDto.VideoMetadataDtoBuilder baseMetadataBuilder() {
        return VideoMetadataDto.builder()
                .cameraId("CAM-BASE")
                .dvrId("DVR-9")
                .segmentStart(LocalDateTime.of(2025, 1, 1, 12, 0))
                .segmentEnd(LocalDateTime.of(2025, 1, 1, 12, 10))
                .durationSeconds(600L)
                .fileSizeBytes(1_200_000L)
                .videoChecksum("deadbeefcafebabe")
                .firmwareVersion("1.0.0")
                .metadataVersion("1.0");
    }

    private void assertCanonicalAndHash(VideoMetadataDto metadata, String expectedCanonical) throws Exception {
        String canonical = canonicalHashService.toCanonicalJson(metadata);
        assertThat(canonical).isEqualTo(expectedCanonical);

        String actualHash = canonicalHashService.computeCanonicalHash(metadata);
        String expectedHash = sha256(expectedCanonical);

        assertThat(actualHash).isEqualTo(expectedHash);
    }

    private String sha256(String value) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}

