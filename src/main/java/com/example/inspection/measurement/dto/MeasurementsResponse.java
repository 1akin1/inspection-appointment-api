package com.example.inspection.measurement.dto;

import java.util.List;

/** Everything measured for one appointment, oldest first. */
public record MeasurementsResponse(List<BrakeTestResponse> brakeTests, List<DamageCheckResponse> damageChecks) {
}
