package com.example.inspection.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.inspection.slot.Slot;
import com.example.inspection.slot.SlotRepository;
import com.example.inspection.station.Station;
import com.example.inspection.station.StationRepository;
import com.example.inspection.user.Role;
import com.example.inspection.user.User;
import com.example.inspection.user.UserRepository;
import com.example.inspection.vehicle.Vehicle;
import com.example.inspection.vehicle.VehicleRepository;

/** Creates rows directly through repositories, with unique emails/plates so tests never collide. */
@Component
public class TestData {

    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    private final StationRepository stations;
    private final SlotRepository slots;
    private final UserRepository users;
    private final VehicleRepository vehicles;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public TestData(StationRepository stations, SlotRepository slots, UserRepository users,
            VehicleRepository vehicles, PasswordEncoder passwordEncoder, Clock clock) {
        this.stations = stations;
        this.slots = slots;
        this.users = users;
        this.vehicles = vehicles;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public static final String PASSWORD = "password1";

    public Station station(int capacity) {
        return stations.save(new Station("Station " + SEQ.incrementAndGet(), "Ankara", "Test address", capacity));
    }

    /** A slot starting {@code fromNow} after the (test) clock's current time. */
    public Slot slot(Station station, Duration fromNow) {
        Instant start = clock.instant().plus(fromNow);
        return slots.save(new Slot(station, start, start.plus(Duration.ofMinutes(30)), station.getCapacity()));
    }

    public User owner() {
        return user(Role.OWNER, null);
    }

    public User staff(Station station) {
        return user(Role.STAFF, station);
    }

    public User user(Role role, Station station) {
        int n = SEQ.incrementAndGet();
        return users.save(new User("user" + n + "@test.local", passwordEncoder.encode(PASSWORD),
                "Test User " + n, role, station));
    }

    public Vehicle vehicle(User owner) {
        return vehicle(owner, LocalDate.now(clock).plusMonths(6));
    }

    public Vehicle vehicle(User owner, LocalDate inspectionExpiry) {
        int n = SEQ.incrementAndGet();
        return vehicles.save(new Vehicle(owner, "34TS" + n, "Test", "Car", 2020, inspectionExpiry));
    }
}
