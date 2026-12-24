package com.example.inspection.appointment;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // @EntityGraph loads slot, station and vehicle in the same query: without it, building the
    // response would run extra queries per appointment (the "N+1 problem").
    @EntityGraph(attributePaths = {"slot", "slot.station", "vehicle"})
    @Query("select a from Appointment a where a.vehicle.owner.id = :ownerId order by a.slot.startTime desc")
    List<Appointment> findByOwner(Long ownerId);

    @EntityGraph(attributePaths = {"slot", "slot.station", "vehicle"})
    @Query("""
            select a from Appointment a
            where a.slot.station.id = :stationId and a.slot.startTime >= :from and a.slot.startTime < :to
              and a.status <> com.example.inspection.appointment.AppointmentStatus.CANCELLED
            order by a.slot.startTime""")
    List<Appointment> findForStationBetween(Long stationId, Instant from, Instant to);

    @EntityGraph(attributePaths = {"slot", "slot.station", "vehicle", "vehicle.owner"})
    Optional<Appointment> findWithDetailsById(Long id);

    boolean existsByVehicleId(Long vehicleId);

    boolean existsByVehicleIdAndStatus(Long vehicleId, AppointmentStatus status);
}
