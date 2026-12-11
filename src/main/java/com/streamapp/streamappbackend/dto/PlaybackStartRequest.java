package com.streamapp.streamappbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record PlaybackStartRequest(@NotBlank String path, boolean resume) {
}
