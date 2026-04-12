package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.EdgeAgentSubmitRequestDto;
import com.dics.dics_backend.Dto.EdgeAgentSubmitResponseDto;

/**
 * Service for processing Edge Agent submissions.
 * Handles signature verification and hash validation.
 */
public interface EdgeAgentService {
    
    /**
     * Process edge agent submission.
     * Verifies signature, recomputes hash, and submits to blockchain.
     * 
     * @param request Edge agent submission request
     * @return Submission response with tx_id
     * @throws Exception if processing fails
     */
    EdgeAgentSubmitResponseDto processSubmission(EdgeAgentSubmitRequestDto request) throws Exception;
}

