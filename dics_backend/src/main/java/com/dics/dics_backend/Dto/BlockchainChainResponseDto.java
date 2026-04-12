package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * DTO for blockchain chain visualization response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainChainResponseDto {

    @JsonProperty("peer")
    private String peer;

    @JsonProperty("blocks")
    private List<BlockDto> blocks;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BlockDto {
        @JsonProperty("index")
        private Long index;

        @JsonProperty("hash")
        private String hash;

        @JsonProperty("prev_hash")
        private String prevHash;

        @JsonProperty("timestamp")
        private String timestamp;

        @JsonProperty("dataSummary")
        private Map<String, Object> dataSummary;

        @JsonProperty("tampered")
        private Boolean tampered;

        @JsonProperty("tx_id")
        private String txId;

        @JsonProperty("camera_id")
        private String cameraId;
    }
}

