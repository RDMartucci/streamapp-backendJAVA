package com.streamapp.streamappbackend.dto;

import java.time.Instant;

public record ExplorerRootStatsDto(
        String rootPath,
        long discoveredFolderCount,
        long visitedFolderCount,
        Instant lastScannedAt
) {
}
