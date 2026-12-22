package com.example.inspection.vehicle.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Turkish plate: province code 01-81, 1-3 letters, 2-4 digits, e.g. "06 ABC 123".
 * Spaces and lower case are accepted here and normalized by the service.
 */
public record VehicleRequest(
        @NotBlank
        @Pattern(regexp = "^\\s*(0[1-9]|[1-7][0-9]|8[01])\\s*[A-Za-z]{1,3}\\s*[0-9]{2,4}\\s*$",
                message = "must be a valid Turkish plate, e.g. 06 ABC 123")
        String plate,
        @Size(max = 60) String brand,
        @Size(max = 60) String model,
        @Min(1950) @Max(2100) Integer modelYear,
        @NotNull LocalDate inspectionExpiryDate) {
}
