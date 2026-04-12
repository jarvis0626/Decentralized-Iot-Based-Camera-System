package com.dics.dics_backend.Service;

import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * Service for PCAP file analysis using the ML engine FastAPI.
 */
public interface PcapAnalysisService {
    
    /**
     * Analyze a PCAP file using the twin pipeline (Zeek + ML + Suricata).
     * 
     * @param file PCAP file to analyze
     * @param detail Whether to return detailed results
     * @return Analysis results with detections, summary, and metadata
     * @throws Exception if analysis fails
     */
    Map<String, Object> analyzePcap(MultipartFile file, boolean detail) throws Exception;
    
    /**
     * Get only threats from PCAP analysis (non-benign flows).
     * 
     * @param file PCAP file to analyze
     * @return Threats-only results
     * @throws Exception if analysis fails
     */
    Map<String, Object> getThreatsOnly(MultipartFile file) throws Exception;
    
    /**
     * Check the status of the ML engine pipeline components.
     * 
     * @return Status information for Zeek, ML, Suricata, and RTSP capture
     */
    Map<String, Object> getPipelineStatus();
}

