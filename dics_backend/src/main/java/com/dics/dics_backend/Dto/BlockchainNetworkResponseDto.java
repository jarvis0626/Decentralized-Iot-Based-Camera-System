package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for blockchain network status response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainNetworkResponseDto {

    @JsonProperty("peers")
    private List<PeerDto> peers;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PeerDto {
        @JsonProperty("peer")
        private String peer;

        @JsonProperty("head")
        private String head; // Latest block hash

        @JsonProperty("block_count")
        private Long blockCount;

        @JsonProperty("latest_index")
        private Long latestIndex;
    }
}

