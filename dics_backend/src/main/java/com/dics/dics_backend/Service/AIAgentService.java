package com.dics.dics_backend.Service;

import java.util.Map;

/**
 * Service interface for AI Agent integration.
 * Provides access to threat reports, status, and configuration.
 */
public interface AIAgentService {
    
    /**
     * Get AI Agent status and statistics.
     * 
     * @return Agent status including uptime, alerts processed, etc.
     */
    Map<String, Object> getAgentStatus();
    
    /**
     * List threat reports with optional filters.
     * 
     * @param limit Maximum number of reports to return
     * @param offset Offset for pagination
     * @param severity Filter by severity (critical, high, medium, low, info)
     * @param action Filter by triage action (auto_mitigate, escalate, monitor, ignore)
     * @param attackType Filter by attack type
     * @return List of threat reports
     */
    Map<String, Object> getThreatReports(Integer limit, Integer offset, String severity, 
                                         String action, String attackType);
    
    /**
     * Get a specific threat report by ID.
     * 
     * @param reportId Report ID
     * @return Threat report details
     */
    Map<String, Object> getThreatReportById(String reportId);
    
    /**
     * Get threat report by event ID.
     * 
     * @param eventId Event ID from ML Engine
     * @return Threat report details
     */
    Map<String, Object> getThreatReportByEventId(String eventId);
    
    /**
     * Get AI Agent statistics.
     * 
     * @return Statistics including report counts, actions taken, etc.
     */
    Map<String, Object> getStatistics();
    
    /**
     * Get current AI Agent configuration.
     * 
     * @return Configuration including thresholds, attack weights, etc.
     */
    Map<String, Object> getConfiguration();
    
    /**
     * Check if AI Agent is healthy/available.
     * 
     * @return True if agent is reachable
     */
    boolean isHealthy();
}

