package com.example.inspection.measurement.dto;

import java.time.Instant;
import java.util.List;

import com.example.inspection.measurement.Axle;
import com.example.inspection.measurement.BrakeBench;
import com.example.inspection.measurement.BrakeTest;
import com.example.inspection.measurement.BrakeVerdict;

public record BrakeTestResponse(Long id, Axle axle, BrakeVerdict verdict, double leftForceN, double rightForceN,
        double imbalancePct, List<String> flags, String scenario, BrakeBench.Curve curve,
        Instant measuredAt) {

    public static BrakeTestResponse from(BrakeTest t) {
        return new BrakeTestResponse(t.getId(), t.getAxle(), t.getVerdict(), t.getLeftForceN(),
                t.getRightForceN(), t.getImbalancePct(), t.getFlags(), t.getScenario(), t.getCurve(),
                t.getMeasuredAt());
    }
}
