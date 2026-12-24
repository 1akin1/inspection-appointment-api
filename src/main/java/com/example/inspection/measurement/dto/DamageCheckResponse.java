package com.example.inspection.measurement.dto;

import java.time.Instant;
import java.util.List;

import com.example.inspection.measurement.DamageCheck;
import com.example.inspection.measurement.DamageFinding;

public record DamageCheckResponse(Long id, List<DamageFinding> findings, Instant checkedAt) {

    public static DamageCheckResponse from(DamageCheck c) {
        return new DamageCheckResponse(c.getId(), List.copyOf(c.getFindings()), c.getCheckedAt());
    }
}
