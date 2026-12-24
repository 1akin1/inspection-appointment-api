package com.example.inspection.measurement.dto;

import com.example.inspection.measurement.Axle;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** scenario selects what the simulated sensors produce; a real bench would not need it. */
public record BrakeTestRequest(@NotNull Axle axle, @NotNull @Min(0) Integer scenario) {
}
