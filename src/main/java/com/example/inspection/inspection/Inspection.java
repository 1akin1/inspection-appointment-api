package com.example.inspection.inspection;

import java.time.Instant;
import java.time.LocalDate;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "inspection")
public class Inspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false, unique = true)
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_id", nullable = false)
    private User inspector;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionResult result;

    @Column(length = 1000)
    private String notes;

    @Column(name = "reinspection_deadline")
    private LocalDate reinspectionDeadline;

    @Column(name = "inspected_at", nullable = false)
    private Instant inspectedAt;

    protected Inspection() {
    }

    public Inspection(Appointment appointment, User inspector, InspectionResult result, String notes,
            LocalDate reinspectionDeadline, Instant inspectedAt) {
        this.appointment = appointment;
        this.inspector = inspector;
        this.result = result;
        this.notes = notes;
        this.reinspectionDeadline = reinspectionDeadline;
        this.inspectedAt = inspectedAt;
    }

    /** True if a re-inspection on {@code date} still qualifies for the reduced fee. */
    public boolean grantsReinspectionOn(LocalDate date) {
        return result == InspectionResult.FAILED && !date.isAfter(reinspectionDeadline);
    }

    public Long getId() {
        return id;
    }

    public Appointment getAppointment() {
        return appointment;
    }

    public User getInspector() {
        return inspector;
    }

    public InspectionResult getResult() {
        return result;
    }

    public String getNotes() {
        return notes;
    }

    public LocalDate getReinspectionDeadline() {
        return reinspectionDeadline;
    }

    public Instant getInspectedAt() {
        return inspectedAt;
    }
}
