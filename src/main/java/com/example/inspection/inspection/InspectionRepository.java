package com.example.inspection.inspection;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    Optional<Inspection> findFirstByAppointmentVehicleIdOrderByInspectedAtDesc(Long vehicleId);

    @EntityGraph(attributePaths = "inspector")
    Optional<Inspection> findByAppointmentId(Long appointmentId);

    List<Inspection> findByAppointmentIdIn(Collection<Long> appointmentIds);

    boolean existsByAppointmentId(Long appointmentId);
}
