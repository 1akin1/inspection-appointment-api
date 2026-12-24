package com.example.inspection.measurement;

import java.util.List;

/**
 * The brake test bench. An interface, like PaymentGateway: tests use a fake, and the simulated
 * bench could be replaced by a real serial connection without touching the service.
 */
public interface BrakeBench {

    /** SIMULATION ONLY: the bench has synthetic sensors, so the operator chooses what they "see". */
    List<Scenario> scenarios();

    Reading run(int scenario);

    record Scenario(int id, String name, String description) {
    }

    record Reading(String scenario, BrakeVerdict verdict, double leftForceN, double rightForceN,
            double imbalancePct, List<String> flags, Curve curve) {
    }

    /** Force over time, one value every stepMs. For display only: the verdict is the firmware's. */
    record Curve(int stepMs, double[] leftN, double[] rightN) {
    }
}
