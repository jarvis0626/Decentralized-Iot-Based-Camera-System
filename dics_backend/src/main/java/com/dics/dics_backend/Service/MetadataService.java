package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.MetadataSubmitRequest;
import com.dics.dics_backend.Model.VideoHashLog;

/**
 * Service for managing video metadata.
 */
public interface MetadataService {
    
    /**
     * Process and store metadata submission.
     */
    VideoHashLog processMetadataSubmission(MetadataSubmitRequest request);
}

