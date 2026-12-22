package com.example.inspection.station.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** What a client sends to create or update a station. Has no id: the database assigns it. */
public record StationRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 60) String city,
        @NotBlank @Size(max = 255) String address,
        @Positive int capacity) {
}
