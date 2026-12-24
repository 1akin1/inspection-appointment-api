package com.example.inspection.measurement;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.example.inspection.appointment.Appointment;
import com.example.inspection.user.User;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

/** One analysed photo with what the model found on it. The image itself is a {@link DamagePhoto}. */
@Entity
@Table(name = "damage_check")
public class DamageCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "checked_by_id", nullable = false)
    private User checkedBy;

    @ElementCollection
    @CollectionTable(name = "damage_finding", joinColumns = @JoinColumn(name = "damage_check_id"))
    @OrderColumn(name = "position")
    private List<DamageFinding> findings = new ArrayList<>();

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    protected DamageCheck() {
    }

    public DamageCheck(Appointment appointment, User checkedBy, List<DamageFinding> findings, Instant checkedAt) {
        this.appointment = appointment;
        this.checkedBy = checkedBy;
        this.findings.addAll(findings);
        this.checkedAt = checkedAt;
    }

    public Long getId() {
        return id;
    }

    public List<DamageFinding> getFindings() {
        return findings;
    }

    public Instant getCheckedAt() {
        return checkedAt;
    }
}
