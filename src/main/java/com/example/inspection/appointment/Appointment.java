package com.example.inspection.appointment;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.inspection.slot.Slot;
import com.example.inspection.vehicle.Vehicle;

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

@Entity
@Table(name = "appointment")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private Slot slot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentType type;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fee;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected Appointment() {
    }

    public Appointment(Vehicle vehicle, Slot slot, AppointmentType type, BigDecimal fee, Instant createdAt) {
        this.vehicle = vehicle;
        this.slot = slot;
        this.type = type;
        this.fee = fee;
        this.createdAt = createdAt;
        this.status = AppointmentStatus.BOOKED;
    }

    public boolean isBooked() {
        return status == AppointmentStatus.BOOKED;
    }

    public void cancel(Instant when) {
        this.status = AppointmentStatus.CANCELLED;
        this.cancelledAt = when;
    }

    public void moveTo(Slot newSlot) {
        this.slot = newSlot;
    }

    public void complete() {
        this.status = AppointmentStatus.COMPLETED;
    }

    public Long getId() {
        return id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Slot getSlot() {
        return slot;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public AppointmentType getType() {
        return type;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }
}
