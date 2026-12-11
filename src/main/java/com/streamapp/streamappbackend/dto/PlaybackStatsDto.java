package com.streamapp.streamappbackend.dto;

public record PlaybackStatsDto(
        String path,
        long browserPlayCount,
        long vlcPlayCount,
        long browserPositionSeconds,
        long vlcPositionSeconds
) {
}
