package com.dics.dics_backend.Dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * DTO for Edge Agent hash submission request.
 * Edge agents submit pre-computed metadata hash with signature verification.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EdgeAgentSubmitRequestDto {

    @JsonProperty("metadata")
    @NotNull(message = "metadata is required")
    private Map<String, Object> metadata;

    @JsonProperty("metadata_hash")
    @NotBlank(message = "metadata_hash is required")
    private String metadataHash;

    @JsonProperty("signature")
    @NotBlank(message = "signature is required")
    private String signature; // Base64 encoded signature

    @JsonProperty("edge_id")
    @NotBlank(message = "edge_id is required")
    private String edgeId;

    @JsonProperty("public_key_id")
    @NotBlank(message = "public_key_id is required")
    private String publicKeyId;
}

