package com.example.inspection.measurement;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BrakeTestRepository extends JpaRepository<BrakeTest, Long> {

    List<BrakeTest> findByAppointmentIdOrderById(Long appointmentId);

    Optional<BrakeTest> findFirstByAppointmentIdAndAxleOrderByIdDesc(Long appointmentId, Axle axle);
}
