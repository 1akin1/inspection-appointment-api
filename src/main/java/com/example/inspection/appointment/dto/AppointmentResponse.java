package com.example.inspection.appointment.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.example.inspection.appointment.AppointmentStatus;
import com.example.inspection.appointment.AppointmentType;
import com.example.inspection.inspection.InspectionResult;
import com.example.inspection.payment.PaymentStatus;

public record AppointmentResponse(
        Long id,
        AppointmentStatus status,
        AppointmentType type,
        BigDecimal fee,
        PaymentStatus paymentStatus,
        Long vehicleId,
        String plate,
        Long stationId,
        String stationName,
        String city,
        Long slotId,
        OffsetDateTime startTime,
        OffsetDateTime endTime,
        InspectionResult result,
        List<String> warnings) {
}
