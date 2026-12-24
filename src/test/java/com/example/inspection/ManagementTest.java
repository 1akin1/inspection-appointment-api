package com.example.inspection;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.example.inspection.slot.Slot;
import com.example.inspection.station.Station;
import com.example.inspection.support.ApiTest;
import com.example.inspection.support.TestData;
import com.example.inspection.user.Role;
import com.example.inspection.user.User;
import com.example.inspection.vehicle.Vehicle;

/** Editing and deleting vehicles, staff accounts and slots: allowed only while no history depends on them. */
class ManagementTest extends ApiTest {

    private ResultActions putJson(String url, String token, String json) throws Exception {
        return mvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(json)
                .header("Authorization", "Bearer " + token));
    }

    private ResultActions deleteAs(String url, String token) throws Exception {
        return mvc.perform(delete(url).header("Authorization", "Bearer " + token));
    }

    private String admin() {
        return tokenFor(data.user(Role.ADMIN, null));
    }

    private long book(String owner, Vehicle vehicle, Slot slot) throws Exception {
        return idOf(postJson("/appointments", owner, """
                {"vehicleId":%d,"slotId":%d,"cardToken":"tok_visa"}""".formatted(vehicle.getId(), slot.getId()))
                .andExpect(status().isCreated()));
    }

    private static String vehicleJson(String plate, String brand, LocalDate expiry) {
        return """
                {"plate":"%s","brand":"%s","model":"M","modelYear":2021,"inspectionExpiryDate":"%s"}"""
                .formatted(plate, brand, expiry);
    }

    private static String userJson(String role, Long station, boolean active, String password) {
        return """
                {"fullName":"New Name","role":"%s","stationId":%s,"active":%s,"password":%s}"""
                .formatted(role, station, active, password == null ? null : '"' + password + '"');
    }

    private ResultActions login(User user, String password) throws Exception {
        return postJson("/auth/login", null, """
                {"email":"%s","password":"%s"}""".formatted(user.getEmail(), password));
    }

    @Test
    void unbookedVehicleCanBeCorrectedAndDeleted() throws Exception {
        User user = data.owner();
        String url = "/vehicles/" + data.vehicle(user).getId();
        putJson(url, tokenFor(user), vehicleJson("35 zz 77", "Fiat", LocalDate.of(2030, 1, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plate").value("35ZZ77"))
                .andExpect(jsonPath("$.inspectionExpiryDate").value("2030-01-02"));

        deleteAs(url, tokenFor(user)).andExpect(status().isNoContent());
        getAs(url, tokenFor(user)).andExpect(status().isNotFound());
    }

    @Test
    void bookedVehicleKeepsPlateAndExpiryDate() throws Exception {
        User user = data.owner();
        String owner = tokenFor(user);
        Vehicle v = data.vehicle(user);
        String url = "/vehicles/" + v.getId();
        book(owner, v, data.slot(data.station(1), Duration.ofDays(1)));

        putJson(url, owner, vehicleJson(v.getPlate(), "Fiat", v.getInspectionExpiryDate()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.brand").value("Fiat"));
        putJson(url, owner, vehicleJson(v.getPlate(), "Fiat", v.getInspectionExpiryDate().plusYears(5)))
                .andExpect(status().is(422));
        putJson(url, owner, vehicleJson("35 QQ 11", "Fiat", v.getInspectionExpiryDate())).andExpect(status().is(422));
        deleteAs(url, owner).andExpect(status().isConflict());
    }

    @Test
    void plateOfAnotherVehicleAndOtherPeoplesVehiclesAreOffLimits() throws Exception {
        User user = data.owner();
        Vehicle mine = data.vehicle(user);
        Vehicle other = data.vehicle(data.owner());
        putJson("/vehicles/" + mine.getId(), tokenFor(user),
                vehicleJson(other.getPlate(), "X", mine.getInspectionExpiryDate())).andExpect(status().isConflict());
        putJson("/vehicles/" + other.getId(), tokenFor(user),
                vehicleJson(other.getPlate(), "X", other.getInspectionExpiryDate())).andExpect(status().isNotFound());
        deleteAs("/vehicles/" + other.getId(), tokenFor(user)).andExpect(status().isNotFound());
    }

    @Test
    void adminEditsStaffAndResetsThePassword() throws Exception {
        User staff = data.staff(data.station(1));
        long newStation = data.station(1).getId();
        putJson("/admin/users/" + staff.getId(), admin(), userJson("STAFF", newStation, true, "brand-new-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("New Name"))
                .andExpect(jsonPath("$.stationId").value(newStation));
        login(staff, TestData.PASSWORD).andExpect(status().isUnauthorized());
        login(staff, "brand-new-1").andExpect(status().isOk());
    }

    @Test
    void inactiveStaffCannotLogIn() throws Exception {
        Station station = data.station(1);
        User staff = data.staff(station);
        login(staff, TestData.PASSWORD).andExpect(status().isOk());
        putJson("/admin/users/" + staff.getId(), admin(), userJson("STAFF", station.getId(), false, null))
                .andExpect(status().isOk());
        login(staff, TestData.PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void adminsCannotLockThemselvesOut() throws Exception {
        User me = data.user(Role.ADMIN, null);
        String url = "/admin/users/" + me.getId();
        putJson(url, tokenFor(me), userJson("ADMIN", null, false, null)).andExpect(status().is(422));
        putJson(url, tokenFor(me), userJson("STAFF", data.station(1).getId(), true, null))
                .andExpect(status().is(422));
        deleteAs(url, tokenFor(me)).andExpect(status().is(422));
    }

    @Test
    void ownersAreNotListedOrManaged() throws Exception {
        User owner = data.owner();
        User staff = data.staff(data.station(1));
        getAs("/admin/users", admin()).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + staff.getId() + ")]").exists())
                .andExpect(jsonPath("$[?(@.role == 'OWNER')]").doesNotExist());
        deleteAs("/admin/users/" + owner.getId(), admin()).andExpect(status().isNotFound());
        getAs("/admin/users", tokenFor(staff)).andExpect(status().isForbidden());
    }

    @Test
    void staffWithRecordedResultsStayAndTheResultIsListed() throws Exception {
        Station station = data.station(1);
        User user = data.owner();
        User staff = data.staff(station);
        Slot slot = data.slot(station, Duration.ofHours(1));
        long appointment = book(tokenFor(user), data.vehicle(user), slot);
        getAs("/appointments/" + appointment, tokenFor(user)).andExpect(jsonPath("$.result").doesNotExist());
        clock.advance(Duration.ofMinutes(65));
        postJson("/appointments/" + appointment + "/inspection", tokenFor(staff), """
                {"result":"FAILED"}""").andExpect(status().isOk());

        LocalDate day = slot.getStartTime().atZone(clock.getZone()).toLocalDate();
        getAs("/staff/appointments?date=" + day, tokenFor(staff)).andExpect(jsonPath("$[0].result").value("FAILED"));
        getAs("/appointments", tokenFor(user)).andExpect(jsonPath("$[0].result").value("FAILED"));

        deleteAs("/admin/users/" + staff.getId(), admin()).andExpect(status().isConflict());
        deleteAs("/admin/users/" + data.staff(station).getId(), admin()).andExpect(status().isNoContent());
    }

    @Test
    void onlyUnusedSlotsCanBeDeleted() throws Exception {
        Station station = data.station(2);
        Slot free = data.slot(station, Duration.ofDays(1));
        Slot booked = data.slot(station, Duration.ofDays(2));
        User user = data.owner();
        book(tokenFor(user), data.vehicle(user), booked);
        String slots = "/stations/" + station.getId() + "/slots/";

        deleteAs(slots + free.getId(), tokenFor(user)).andExpect(status().isForbidden());
        deleteAs("/stations/" + data.station(1).getId() + "/slots/" + free.getId(), admin())
                .andExpect(status().isNotFound());
        deleteAs(slots + free.getId(), admin()).andExpect(status().isNoContent());
        deleteAs(slots + booked.getId(), admin()).andExpect(status().isConflict());
    }
}
