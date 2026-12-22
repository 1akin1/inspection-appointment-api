package com.example.inspection.slot;

import java.time.Instant;

import com.example.inspection.station.Station;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "slot")
public class Slot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private Station station;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "booked_count", nullable = false)
    private int bookedCount;

    /** Optimistic lock: incremented on every update; a stale update fails instead of overwriting. */
    @Version
    private long version;

    protected Slot() {
    }

    public Slot(Station station, Instant startTime, Instant endTime, int capacity) {
        this.station = station;
        this.startTime = startTime;
        this.endTime = endTime;
        this.capacity = capacity;
    }

    public boolean isFull() {
        return bookedCount >= capacity;
    }

    public int remaining() {
        return capacity - bookedCount;
    }

    /**
     * Takes one lane. On its own this read-check-write is not safe under concurrency; it is safe
     * because of @Version (or a SELECT ... FOR UPDATE, see SlotService#findForBooking).
     */
    public void book() {
        if (isFull()) {
            throw new IllegalStateException("Slot " + id + " is full");
        }
        bookedCount++;
    }

    public void release() {
        if (bookedCount > 0) {
            bookedCount--;
        }
    }

    public Long getId() {
        return id;
    }

    public Station getStation() {
        return station;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getBookedCount() {
        return bookedCount;
    }
}
