package com.dics.dics_backend.Service;

import com.dics.dics_backend.Dto.MetadataSubmitRequest;
import com.dics.dics_backend.Model.VideoHashLog;
import com.dics.dics_backend.Repo.VideoHashLogRepository;
import org.springframework.stereotype.Service;

/**
 * Implementation of MetadataService.
 */
@Service
public class MetadataServiceImpl implements MetadataService {

    private final VideoHashLogRepository videoHashLogRepository;

    public MetadataServiceImpl(VideoHashLogRepository videoHashLogRepository) {
        this.videoHashLogRepository = videoHashLogRepository;
    }

    @Override
    public VideoHashLog processMetadataSubmission(MetadataSubmitRequest request) {
        // This is a placeholder - actual processing is done in MetadataController
        // to have direct access to blockchain and WebSocket services
        return null;
    }
}

