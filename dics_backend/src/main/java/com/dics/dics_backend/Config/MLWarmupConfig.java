package com.dics.dics_backend.Config;

import org.springframework.context.annotation.Configuration;

/**
 * Configuration for ML model warmup on application startup.
 * NOTE: TensorFlow Serving warmup has been removed.
 * FastAPI ML Engine (PCAP analysis) does not require warmup.
 */
@Configuration
public class MLWarmupConfig {

    // TensorFlow Serving warmup removed - not needed for PCAP analysis
    // FastAPI ML Engine is started separately and doesn't require warmup
}

