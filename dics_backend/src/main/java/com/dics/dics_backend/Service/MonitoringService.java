package com.dics.dics_backend.Service;

import java.util.Map;

/**
 * Service for continuous RTSP stream monitoring.
 */
public interface MonitoringService {
    
    /**
     * Start continuous monitoring of an RTSP stream.
     * 
     * @param rtspUrl RTSP stream URL (e.g., rtsp://user:pass@ip:port/stream)
     * @param interfaceName Network interface to capture on (optional, auto-detect if null)
     * @return Monitoring start response with session ID
     * @throws Exception if monitoring start fails
     */
    Map<String, Object> startMonitoring(String rtspUrl, String interfaceName) throws Exception;
    
    /**
     * Stop continuous monitoring.
     * 
     * @return Stop response
     * @throws Exception if stop fails
     */
    Map<String, Object> stopMonitoring() throws Exception;
    
    /**
     * Get current monitoring status and threat counts.
     * 
     * @return Monitoring status with threat counts, alerts, and current stage
     */
    Map<String, Object> getMonitoringStatus();
}

