package com.example.inspection.vehicle.dto;

import java.time.LocalDate;

import com.example.inspection.vehicle.InspectionStatus;

public record VehicleResponse(
        Long id,
        String plate,
        String brand,
        String model,
        Integer modelYear,
        LocalDate inspectionExpiryDate,
        InspectionStatus inspectionStatus,
        String warning) {
}
