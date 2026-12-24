package com.example.inspection.measurement;

import java.time.Instant;
import java.util.List;

import com.example.inspection.appointment.Appointment;
import com.example.inspection.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One axle measurement. Never updated: a repeated test is a new row. */
@Entity
@Table(name = "brake_test")
public class BrakeTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "measured_by_id", nullable = false)
    private User measuredBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Axle axle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BrakeVerdict verdict;

    @Column(name = "left_force_n", nullable = false)
    private double leftForceN;

    @Column(name = "right_force_n", nullable = false)
    private double rightForceN;

    @Column(name = "imbalance_pct", nullable = false)
    private double imbalancePct;

    /** Reasons from the firmware, comma separated as in its protocol; empty if there are none. */
    @Column(nullable = false, length = 200)
    private String flags;

    @Column(nullable = false, length = 40)
    private String scenario;

    @Column(name = "curve_step_ms")
    private Integer curveStepMs;

    @Column(name = "left_curve_n")
    private double[] leftCurveN;

    @Column(name = "right_curve_n")
    private double[] rightCurveN;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    protected BrakeTest() {
    }

    public BrakeTest(Appointment appointment, User measuredBy, Axle axle, BrakeBench.Reading reading,
            Instant measuredAt) {
        this.appointment = appointment;
        this.measuredBy = measuredBy;
        this.axle = axle;
        this.verdict = reading.verdict();
        this.leftForceN = reading.leftForceN();
        this.rightForceN = reading.rightForceN();
        this.imbalancePct = reading.imbalancePct();
        this.flags = String.join(",", reading.flags());
        this.scenario = reading.scenario();
        if (reading.curve() != null) {
            this.curveStepMs = reading.curve().stepMs();
            this.leftCurveN = reading.curve().leftN();
            this.rightCurveN = reading.curve().rightN();
        }
        this.measuredAt = measuredAt;
    }

    public Long getId() {
        return id;
    }

    public Axle getAxle() {
        return axle;
    }

    public BrakeVerdict getVerdict() {
        return verdict;
    }

    public double getLeftForceN() {
        return leftForceN;
    }

    public double getRightForceN() {
        return rightForceN;
    }

    public double getImbalancePct() {
        return imbalancePct;
    }

    public List<String> getFlags() {
        return flags.isEmpty() ? List.of() : List.of(flags.split(","));
    }

    public String getScenario() {
        return scenario;
    }

    /** Null if the test was stored without one. */
    public BrakeBench.Curve getCurve() {
        return curveStepMs == null ? null : new BrakeBench.Curve(curveStepMs, leftCurveN, rightCurveN);
    }

    public Instant getMeasuredAt() {
        return measuredAt;
    }
}
