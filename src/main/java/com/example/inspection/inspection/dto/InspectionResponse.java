package com.example.inspection.inspection.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.example.inspection.inspection.InspectionResult;

public record InspectionResponse(Long id, Long appointmentId, Long vehicleId, String plate,
        InspectionResult result, String notes, LocalDate reinspectionDeadline,
        LocalDate newInspectionExpiryDate, Instant inspectedAt) {
}
