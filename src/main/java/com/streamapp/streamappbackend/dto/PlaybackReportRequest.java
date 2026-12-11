package com.streamapp.streamappbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record PlaybackReportRequest(
        @NotBlank String reportToken,
        @NotBlank String event,
        @PositiveOrZero long positionSeconds
) {
}
