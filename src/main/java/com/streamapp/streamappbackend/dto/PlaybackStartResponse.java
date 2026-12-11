package com.streamapp.streamappbackend.dto;

public record PlaybackStartResponse(
        String sessionId,
        long resumePositionSeconds,
        String reportToken
) {
}
