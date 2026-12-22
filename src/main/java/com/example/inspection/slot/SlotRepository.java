package com.example.inspection.slot;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    @Query("""
            select s from Slot s
            where s.station.id = :stationId and s.startTime >= :from and s.startTime < :to
            order by s.startTime""")
    List<Slot> findByStationBetween(Long stationId, Instant from, Instant to);
}
