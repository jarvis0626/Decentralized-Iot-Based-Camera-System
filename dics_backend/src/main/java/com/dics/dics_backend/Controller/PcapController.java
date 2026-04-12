package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Service.PcapAnalysisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * REST Controller for PCAP file analysis.
 */
@RestController
@RequestMapping("/api/pcap")
public class PcapController {
    
    private static final Logger logger = LoggerFactory.getLogger(PcapController.class);
    
    private final PcapAnalysisService pcapAnalysisService;
    
    public PcapController(PcapAnalysisService pcapAnalysisService) {
        this.pcapAnalysisService = pcapAnalysisService;
    }
    
    /**
     * Analyze a PCAP file using the twin pipeline (Zeek + ML + Suricata).
     * 
     * POST /api/pcap/analyze
     * 
     * @param file PCAP file to analyze
     * @param detail Whether to return detailed results (default: false)
     * @return Analysis results
     */
    @PostMapping("/analyze")
    public ResponseEntity<?> analyzePcap(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "detail", defaultValue = "false") boolean detail
    ) {
        try {
            logger.info("Received PCAP analysis request for file: {} (detail: {})", 
                    file.getOriginalFilename(), detail);
            
            if (file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "success", false,
                                "error", "File is empty",
                                "message", "Please upload a valid PCAP file"
                        ));
            }
            
            Map<String, Object> result = pcapAnalysisService.analyzePcap(file, detail);
            
            logger.info("PCAP analysis completed successfully");
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            logger.error("PCAP analysis failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "success", false,
                            "error", "Analysis failed",
                            "message", e.getMessage()
                    ));
        }
    }
    
    /**
     * Get only threats from PCAP analysis (non-benign flows).
     * 
     * POST /api/pcap/threats
     * 
     * @param file PCAP file to analyze
     * @return Threats-only results
     */
    @PostMapping("/threats")
    public ResponseEntity<?> getThreatsOnly(@RequestParam("file") MultipartFile file) {
        try {
            logger.info("Received threats-only request for file: {}", file.getOriginalFilename());
            
            if (file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "success", false,
                                "error", "File is empty",
                                "message", "Please upload a valid PCAP file"
                        ));
            }
            
            Map<String, Object> result = pcapAnalysisService.getThreatsOnly(file);
            
            logger.info("Threats extraction completed successfully");
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            logger.error("Threats extraction failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "success", false,
                            "error", "Threats extraction failed",
                            "message", e.getMessage()
                    ));
        }
    }
    
    /**
     * Get the status of the ML engine pipeline components.
     * 
     * GET /api/pcap/status
     * 
     * @return Pipeline status
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getPipelineStatus() {
        try {
            Map<String, Object> status = pcapAnalysisService.getPipelineStatus();
            return ResponseEntity.ok(status);
        } catch (Exception e) {
            logger.error("Failed to get pipeline status", e);
            Map<String, Object> errorStatus = new HashMap<>();
            errorStatus.put("error", true);
            errorStatus.put("message", "Failed to get pipeline status: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorStatus);
        }
    }
    
    /**
     * Legacy upload endpoint (backward compatibility).
     * 
     * POST /api/pcap/upload
     * 
     * @param file PCAP file to upload
     * @return Analysis results
     */
    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) {
        // Redirect to analyze endpoint
        return analyzePcap(file, false);
    }
}
