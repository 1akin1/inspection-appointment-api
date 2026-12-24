package com.example.inspection.measurement;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DamageCheckRepository extends JpaRepository<DamageCheck, Long> {

    @EntityGraph(attributePaths = "findings")
    List<DamageCheck> findByAppointmentIdOrderById(Long appointmentId);

    boolean existsByIdAndAppointmentId(Long id, Long appointmentId);
}
