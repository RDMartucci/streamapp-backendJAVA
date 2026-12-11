package com.streamapp.streamappbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record PlaybackProgressRequest(
        @NotBlank String sessionId,
        @PositiveOrZero long positionSeconds
) {
}
