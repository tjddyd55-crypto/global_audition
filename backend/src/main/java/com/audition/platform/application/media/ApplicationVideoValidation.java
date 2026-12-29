package com.audition.platform.application.media;

import com.audition.platform.domain.audition.ApplicationVideo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApplicationVideoValidation {

    private final VideoMetadataService metadata;
    private final VideoMetadataWriter writer;

    public ApplicationVideoValidation(VideoMetadataService metadata, VideoMetadataWriter writer) {
        this.metadata = metadata;
        this.writer = writer;
    }

    public VideoMetadataSnapshot inspectOrReject(String url) {
        VideoMetadataSnapshot snapshot = metadata.validate(url);
        if (snapshot.status() == VideoValidationStatus.UNSUPPORTED) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_URL_UNSUPPORTED");
        }
        if (snapshot.status() == VideoValidationStatus.UNAVAILABLE) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_UNAVAILABLE");
        }
        return snapshot;
    }

    public void persist(ApplicationVideo video, String url) {
        writer.apply(video, inspectOrReject(url));
    }
}
