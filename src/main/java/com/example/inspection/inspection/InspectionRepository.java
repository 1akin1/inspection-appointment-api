package com.example.inspection.inspection;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    Optional<Inspection> findFirstByAppointmentVehicleIdOrderByInspectedAtDesc(Long vehicleId);

    boolean existsByAppointmentId(Long appointmentId);
}
