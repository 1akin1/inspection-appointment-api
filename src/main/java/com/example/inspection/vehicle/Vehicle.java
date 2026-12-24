package com.example.inspection.vehicle;

import java.time.Instant;
import java.time.LocalDate;

import com.example.inspection.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "vehicle")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Many vehicles -> one owner. This side holds the foreign key (owner_id).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, unique = true, length = 16)
    private String plate;

    @Column(length = 60)
    private String brand;

    @Column(length = 60)
    private String model;

    @Column(name = "model_year")
    private Integer modelYear;

    @Column(name = "inspection_expiry_date", nullable = false)
    private LocalDate inspectionExpiryDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Vehicle() {
    }

    public Vehicle(User owner, String plate, String brand, String model, Integer modelYear,
            LocalDate inspectionExpiryDate) {
        this.owner = owner;
        this.plate = plate;
        this.brand = brand;
        this.model = model;
        this.modelYear = modelYear;
        this.inspectionExpiryDate = inspectionExpiryDate;
    }

    /** Business rule kept on the entity: it only needs the entity's own data. */
    public InspectionStatus inspectionStatus(LocalDate today, int warningDays) {
        if (inspectionExpiryDate.isBefore(today)) {
            return InspectionStatus.EXPIRED;
        }
        if (!inspectionExpiryDate.isAfter(today.plusDays(warningDays))) {
            return InspectionStatus.EXPIRING_SOON;
        }
        return InspectionStatus.VALID;
    }

    public boolean isOwnedBy(Long userId) {
        return owner.getId().equals(userId);
    }

    public void update(String plate, String brand, String model, Integer modelYear, LocalDate inspectionExpiryDate) {
        this.plate = plate;
        this.brand = brand;
        this.model = model;
        this.modelYear = modelYear;
        this.inspectionExpiryDate = inspectionExpiryDate;
    }

    public void renewInspection(LocalDate newExpiryDate) {
        this.inspectionExpiryDate = newExpiryDate;
    }

    public Long getId() {
        return id;
    }

    public User getOwner() {
        return owner;
    }

    public String getPlate() {
        return plate;
    }

    public String getBrand() {
        return brand;
    }

    public String getModel() {
        return model;
    }

    public Integer getModelYear() {
        return modelYear;
    }

    public LocalDate getInspectionExpiryDate() {
        return inspectionExpiryDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
