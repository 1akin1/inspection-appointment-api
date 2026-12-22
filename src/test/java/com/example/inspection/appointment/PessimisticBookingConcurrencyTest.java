package com.example.inspection.appointment;

import org.springframework.test.context.TestPropertySource;

/** Same tests as the parent, with app.booking.locking=pessimistic (SELECT ... FOR UPDATE). */
@TestPropertySource(properties = "app.booking.locking=pessimistic")
class PessimisticBookingConcurrencyTest extends BookingConcurrencyTest {
}
