package com.example.inspection.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** cardToken: what a real payment form would return. The fake gateway declines tokens starting with "fail". */
public record BookAppointmentRequest(@NotNull Long vehicleId, @NotNull Long slotId, @NotBlank String cardToken) {
}
