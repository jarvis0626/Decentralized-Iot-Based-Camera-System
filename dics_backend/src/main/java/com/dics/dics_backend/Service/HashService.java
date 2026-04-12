package com.dics.dics_backend.Service;

import java.util.Map;

public interface HashService {
    String toCanonicalJson(Map<String, Object> data) throws Exception;
    String sha256Hex(String input);
}
