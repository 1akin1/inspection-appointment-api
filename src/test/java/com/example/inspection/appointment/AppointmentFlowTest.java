package com.example.inspection.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.inspection.slot.Slot;
import com.example.inspection.station.Station;
import com.example.inspection.support.ApiTest;
import com.example.inspection.user.User;
import com.example.inspection.vehicle.Vehicle;

class AppointmentFlowTest extends ApiTest {

    private Station station;
    private User owner;
    private String ownerToken;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        station = data.station(2);
        owner = data.owner();
        ownerToken = tokenFor(owner);
        vehicle = data.vehicle(owner);
    }

    private String bookJson(Slot slot, String cardToken) {
        return """
                {"vehicleId":%d,"slotId":%d,"cardToken":"%s"}""".formatted(vehicle.getId(), slot.getId(), cardToken);
    }

    private int bookedCount(Slot slot) {
        return jdbc.queryForObject("select booked_count from slot where id = ?", Integer.class, slot.getId());
    }

    @Test
    void bookingChargesTheStandardFeeAndTakesALane() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(2));

        postJson("/appointments", ownerToken, bookJson(slot, "tok_visa"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.type").value("STANDARD"))
                .andExpect(jsonPath("$.fee").value(2500.00))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        assertThat(bookedCount(slot)).isEqualTo(1);
    }

    @Test
    void declinedPaymentRollsTheWholeBookingBack() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(2));

        postJson("/appointments", ownerToken, bookJson(slot, "fail_card"))
                .andExpect(status().isPaymentRequired());

        assertThat(bookedCount(slot)).isZero();
        Integer appointments = jdbc.queryForObject(
                "select count(*) from appointment where vehicle_id = ?", Integer.class, vehicle.getId());
        assertThat(appointments).isZero();
    }

    @Test
    void fullSlotIsRejected() throws Exception {
        Station oneLane = data.station(1);
        Slot slot = data.slot(oneLane, Duration.ofDays(2));
        postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")).andExpect(status().isCreated());

        User other = data.owner();
        Vehicle otherVehicle = data.vehicle(other);
        postJson("/appointments", tokenFor(other), """
                {"vehicleId":%d,"slotId":%d,"cardToken":"tok_visa"}""".formatted(otherVehicle.getId(), slot.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void pastSlotCannotBeBooked() throws Exception {
        Slot slot = data.slot(station, Duration.ofHours(1));
        clock.advance(Duration.ofHours(2));
        postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")).andExpect(status().is(422));
    }

    @Test
    void cancellingBeforeTheDeadlineRefundsAndFreesTheLane() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(2));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));

        postJson("/appointments/" + id + "/cancel", ownerToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDED"));
        assertThat(bookedCount(slot)).isZero();
    }

    @Test
    void cancellingAfterTheDeadlineIsRefused() throws Exception {
        Slot slot = data.slot(station, Duration.ofHours(3));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));

        clock.advance(Duration.ofMinutes(61)); // now 1h59m before the start: inside the 2h deadline

        postJson("/appointments/" + id + "/cancel", ownerToken, "").andExpect(status().is(422));
        assertThat(bookedCount(slot)).isEqualTo(1);
    }

    @Test
    void rescheduleMovesTheLane() throws Exception {
        Slot first = data.slot(station, Duration.ofDays(2));
        Slot second = data.slot(station, Duration.ofDays(2).plusHours(1));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(first, "tok_visa")));

        postJson("/appointments/" + id + "/reschedule", ownerToken, """
                {"slotId":%d}""".formatted(second.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotId").value(second.getId()));

        assertThat(bookedCount(first)).isZero();
        assertThat(bookedCount(second)).isEqualTo(1);
    }

    @Test
    void otherOwnersAppointmentIsInvisible() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(2));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));

        String stranger = tokenFor(data.owner());
        getAs("/appointments/" + id, stranger).andExpect(status().isNotFound());
        postJson("/appointments/" + id + "/cancel", stranger, "").andExpect(status().isNotFound());
    }

    @Test
    void expiredInspectionProducesAWarning() throws Exception {
        Vehicle expired = data.vehicle(owner, LocalDate.now(clock).minusDays(3));
        Slot slot = data.slot(station, Duration.ofDays(2));

        postJson("/appointments", ownerToken, """
                {"vehicleId":%d,"slotId":%d,"cardToken":"tok_visa"}""".formatted(expired.getId(), slot.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warnings[0]").value(org.hamcrest.Matchers.containsString("expired")));

        getAs("/vehicles/" + expired.getId(), ownerToken)
                .andExpect(jsonPath("$.inspectionStatus").value("EXPIRED"));
    }

    @Test
    void passedInspectionRenewsTheExpiryDate() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(1));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));
        String staff = tokenFor(data.staff(station));

        postJson("/appointments/" + id + "/inspection", staff, """
                {"result":"PASSED"}""").andExpect(status().is(422)); // not started yet

        clock.advance(Duration.ofDays(1).plusMinutes(5));
        LocalDate today = LocalDate.now(clock);

        postJson("/appointments/" + id + "/inspection", staff, """
                {"result":"PASSED","notes":"All good"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newInspectionExpiryDate").value(today.plusYears(2).toString()));

        getAs("/appointments/" + id, ownerToken).andExpect(jsonPath("$.status").value("COMPLETED"));
        getAs("/vehicles/" + vehicle.getId(), ownerToken)
                .andExpect(jsonPath("$.inspectionExpiryDate").value(today.plusYears(2).toString()));

        postJson("/appointments/" + id + "/inspection", staff, """
                {"result":"PASSED"}""").andExpect(status().isConflict()); // only one result per appointment
    }

    @Test
    void failedInspectionGivesAReducedFeeReinspection() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(1));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));
        clock.advance(Duration.ofDays(1).plusMinutes(5));

        postJson("/appointments/" + id + "/inspection", tokenFor(data.staff(station)), """
                {"result":"FAILED","notes":"Brake imbalance"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reinspectionDeadline").value(LocalDate.now(clock).plusDays(30).toString()));

        Slot within = data.slot(station, Duration.ofDays(10));
        postJson("/appointments", ownerToken, bookJson(within, "tok_visa"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("REINSPECTION"))
                .andExpect(jsonPath("$.fee").value(625.00));
    }

    @Test
    void reinspectionFeeDoesNotApplyAfterTheWindow() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(1));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));
        clock.advance(Duration.ofDays(1).plusMinutes(5));
        postJson("/appointments/" + id + "/inspection", tokenFor(data.staff(station)), """
                {"result":"FAILED"}""").andExpect(status().isOk());

        Slot late = data.slot(station, Duration.ofDays(45));
        postJson("/appointments", ownerToken, bookJson(late, "tok_visa"))
                .andExpect(jsonPath("$.type").value("STANDARD"))
                .andExpect(jsonPath("$.fee").value(2500.00));
    }

    @Test
    void staffCannotInspectAnotherStationsAppointment() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(1));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));
        clock.advance(Duration.ofDays(1).plusMinutes(5));

        String otherStaff = tokenFor(data.staff(data.station(1)));
        postJson("/appointments/" + id + "/inspection", otherStaff, """
                {"result":"PASSED"}""").andExpect(status().isForbidden());
    }

    @Test
    void ownersCannotEnterResults() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(1));
        long id = idOf(postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")));
        postJson("/appointments/" + id + "/inspection", ownerToken, """
                {"result":"PASSED"}""").andExpect(status().isForbidden());
    }

    @Test
    void staffSeeTheDaysAppointmentsOfTheirStation() throws Exception {
        Slot slot = data.slot(station, Duration.ofDays(2));
        postJson("/appointments", ownerToken, bookJson(slot, "tok_visa")).andExpect(status().isCreated());
        LocalDate day = slot.getStartTime().atZone(clock.getZone()).toLocalDate();

        getAs("/staff/appointments?date=" + day, tokenFor(data.staff(station)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].plate").value(vehicle.getPlate()));
    }
}
