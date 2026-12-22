package com.example.inspection.slot;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    @Query("""
            select s from Slot s
            where s.station.id = :stationId and s.startTime >= :from and s.startTime < :to
            order by s.startTime""")
    List<Slot> findByStationBetween(Long stationId, Instant from, Instant to);

    /** Pessimistic alternative: SELECT ... FOR UPDATE. Other bookers of this slot wait until we commit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Slot s where s.id = :id")
    Optional<Slot> findByIdForUpdate(Long id);
}
