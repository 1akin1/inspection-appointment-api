package com.example.inspection.slot.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Admin: create slots for one day, e.g. 09:00-17:00 every 30 minutes. */
public record GenerateSlotsRequest(
        @NotNull LocalDate date,
        @NotNull LocalTime openingTime,
        @NotNull LocalTime closingTime,
        @NotNull @Min(10) @Max(240) Integer slotMinutes) {
}
