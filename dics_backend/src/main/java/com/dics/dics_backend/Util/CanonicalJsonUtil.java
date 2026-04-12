package com.dics.dics_backend.Util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Utility for producing deterministic canonical JSON strings.
 * <p>
 * Rules (aligned with RFC-8785 style canonicalization):
 * - Objects: keys sorted lexicographically, values canonicalized recursively.
 * - Arrays: order preserved, each element canonicalized.
 * - Primitives: JSON semantics preserved (numbers stay numbers, booleans stay booleans, strings unchanged).
 * - Output contains no extraneous whitespace.
 */
public final class CanonicalJsonUtil {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private CanonicalJsonUtil() {
    }

    /**
     * Convert any POJO or JsonNode into deterministic canonical JSON.
     *
     * @param value source object
     * @return canonical JSON string
     */
    public static String toCanonicalJson(Object value) {
        if (value == null) {
            return "null";
        }
        JsonNode node = OBJECT_MAPPER.valueToTree(value);
        JsonNode canonicalNode = canonicalize(node);
        try {
            return OBJECT_MAPPER.writeValueAsString(canonicalNode);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize canonical JSON", e);
        }
    }

    private static JsonNode canonicalize(JsonNode node) {
        if (node == null || node.isNull()) {
            return JsonNodeFactory.instance.nullNode();
        }

        if (node.isObject()) {
            ObjectNode sorted = JsonNodeFactory.instance.objectNode();
            List<String> fieldNames = new ArrayList<>();
            node.fieldNames().forEachRemaining(fieldNames::add);
            Collections.sort(fieldNames);
            for (String field : fieldNames) {
                sorted.set(field, canonicalize(node.get(field)));
            }
            return sorted;
        }

        if (node.isArray()) {
            ArrayNode arrayNode = JsonNodeFactory.instance.arrayNode();
            for (JsonNode element : node) {
                arrayNode.add(canonicalize(element));
            }
            return arrayNode;
        }

        // For primitives (text/number/boolean/binary) Jackson already provides canonical representation.
        return node;
    }
}

