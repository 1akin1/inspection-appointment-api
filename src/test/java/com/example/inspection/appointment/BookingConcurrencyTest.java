package com.example.inspection.appointment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.example.inspection.appointment.dto.BookAppointmentRequest;
import com.example.inspection.slot.Slot;
import com.example.inspection.station.Station;
import com.example.inspection.support.TestData;
import com.example.inspection.support.TestcontainersConfig;
import com.example.inspection.user.User;
import com.example.inspection.vehicle.Vehicle;

/**
 * Many owners try to book the same 2-lane slot at the same instant. A latch releases all threads
 * together so their transactions really overlap.
 *
 * Before the fix (step 5a) the first test printed: succeeded=10 appointmentsInSlot=10 bookedCount=1.
 * This class runs with optimistic locking (the default); PessimisticBookingConcurrencyTest
 * runs the same tests with SELECT ... FOR UPDATE.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
class BookingConcurrencyTest {

    private static final int THREADS = 10;

    @Autowired
    AppointmentService appointmentService;

    @Autowired
    TestData data;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void slotIsNeverOverbooked() throws Exception {
        Station station = data.station(2);
        Slot slot = data.slot(station, Duration.ofDays(2));
        List<Callable<String>> attempts = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            User owner = data.owner();
            Vehicle vehicle = data.vehicle(owner);
            attempts.add(() -> appointmentService
                    .book(owner.getId(), new BookAppointmentRequest(vehicle.getId(), slot.getId(), "tok_visa"))
                    .status().name());
        }

        List<String> outcomes = runAtTheSameTime(attempts);

        long succeeded = outcomes.stream().filter("BOOKED"::equals).count();
        Integer appointmentsInSlot = jdbc.queryForObject(
                "select count(*) from appointment where slot_id = ? and status = 'BOOKED'", Integer.class, slot.getId());
        Integer bookedCount = jdbc.queryForObject(
                "select booked_count from slot where id = ?", Integer.class, slot.getId());
        System.out.printf("succeeded=%d appointmentsInSlot=%d bookedCount=%d outcomes=%s%n",
                succeeded, appointmentsInSlot, bookedCount, outcomes);

        assertThat(succeeded).isEqualTo(2);
        assertThat(appointmentsInSlot).isEqualTo(2);
        assertThat(bookedCount).isEqualTo(2);
    }

    @Test
    void doubleClickCreatesOnlyOneBooking() throws Exception {
        // The same vehicle books 5 different slots at once: different slots never conflict on
        // @Version, so only the partial unique index can stop the second active booking.
        Station station = data.station(3);
        User owner = data.owner();
        Vehicle vehicle = data.vehicle(owner);
        List<Callable<String>> attempts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Slot slot = data.slot(station, Duration.ofDays(3).plusHours(i));
            attempts.add(() -> appointmentService
                    .book(owner.getId(), new BookAppointmentRequest(vehicle.getId(), slot.getId(), "tok_visa"))
                    .status().name());
        }

        List<String> outcomes = runAtTheSameTime(attempts);

        assertThat(outcomes).filteredOn("BOOKED"::equals).hasSize(1);
        Integer active = jdbc.queryForObject(
                "select count(*) from appointment where vehicle_id = ? and status = 'BOOKED'", Integer.class,
                vehicle.getId());
        assertThat(active).isEqualTo(1);
    }

    /** Starts every task, waits until all are ready, then releases them together. */
    static List<String> runAtTheSameTime(List<Callable<String>> tasks) throws Exception {
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (Callable<String> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        return task.call();
                    } catch (Exception e) {
                        return e.getClass().getSimpleName();
                    }
                }));
            }
            ready.await();
            go.countDown();
            List<String> outcomes = new ArrayList<>();
            for (Future<String> f : futures) {
                outcomes.add(f.get());
            }
            return outcomes;
        } finally {
            pool.shutdown();
        }
    }
}
