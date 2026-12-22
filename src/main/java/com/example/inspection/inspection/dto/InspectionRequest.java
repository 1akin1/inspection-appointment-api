package com.example.inspection.inspection.dto;

import java.time.LocalDate;

import com.example.inspection.inspection.InspectionResult;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** reinspectionDeadline is optional: when a FAILED result leaves it out, the configured window is used. */
public record InspectionRequest(@NotNull InspectionResult result, @Size(max = 1000) String notes,
        LocalDate reinspectionDeadline) {
}
