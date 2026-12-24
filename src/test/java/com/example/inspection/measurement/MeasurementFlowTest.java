package com.example.inspection.measurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.example.inspection.slot.Slot;
import com.example.inspection.station.Station;
import com.example.inspection.support.ApiTest;
import com.example.inspection.support.FakeDevices;
import com.example.inspection.user.User;
import com.example.inspection.vehicle.Vehicle;

class MeasurementFlowTest extends ApiTest {

    @Autowired
    private FakeDevices devices;

    private String owner;
    private String staff;
    private long appointment;

    /** A booked appointment whose slot has just started. */
    @BeforeEach
    void setUp() throws Exception {
        Station station = data.station(2);
        User user = data.owner();
        owner = tokenFor(user);
        staff = tokenFor(data.staff(station));
        appointment = book(user, station);
        clock.advance(Duration.ofMinutes(65));
    }

    @AfterEach
    void resetDevices() {
        devices.reset();
    }

    private long book(User user, Station station) throws Exception {
        Vehicle vehicle = data.vehicle(user);
        Slot slot = data.slot(station, Duration.ofHours(1));
        return idOf(postJson("/appointments", tokenFor(user), """
                {"vehicleId":%d,"slotId":%d,"cardToken":"tok_visa"}""".formatted(vehicle.getId(), slot.getId()))
                .andExpect(status().isCreated()));
    }

    private ResultActions brakeTest(String axle, BrakeVerdict verdict) throws Exception {
        devices.nextVerdict(verdict);
        return postJson("/appointments/" + appointment + "/brake-tests", staff, """
                {"axle":"%s","scenario":0}""".formatted(axle));
    }

    private ResultActions uploadPhoto(String token) throws Exception {
        return mvc.perform(multipart("/appointments/" + appointment + "/damage-checks")
                .file(new MockMultipartFile("photo", "car.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                .header("Authorization", "Bearer " + token));
    }

    private ResultActions pass() throws Exception {
        return postJson("/appointments/" + appointment + "/inspection", staff, """
                {"result":"PASSED"}""");
    }

    private int rows(String table) {
        return jdbc.queryForObject("select count(*) from " + table + " where appointment_id = ?", Integer.class,
                appointment);
    }

    @Test
    void brakeTestIsStoredAndVisibleToTheOwner() throws Exception {
        brakeTest("FRONT", BrakeVerdict.WARN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verdict").value("WARN"))
                .andExpect(jsonPath("$.leftForceN").value(3000.5));

        getAs("/appointments/" + appointment + "/measurements", owner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brakeTests.length()").value(1))
                .andExpect(jsonPath("$.brakeTests[0].flags[1]").value("OVALITY"))
                .andExpect(jsonPath("$.brakeTests[0].curve.stepMs").value(50))
                .andExpect(jsonPath("$.brakeTests[0].curve.rightN[2]").value(1800.0));
    }

    @Test
    void failedBrakesBlockPassingButNotFailing() throws Exception {
        brakeTest("FRONT", BrakeVerdict.FAIL);
        pass().andExpect(status().is(422));

        postJson("/appointments/" + appointment + "/inspection", staff, """
                {"result":"FAILED","notes":"Brakes"}""").andExpect(status().isOk());
    }

    @Test
    void theLatestTestPerAxleCounts() throws Exception {
        brakeTest("FRONT", BrakeVerdict.PASS);
        brakeTest("REAR", BrakeVerdict.INVALID);
        pass().andExpect(status().is(422));

        brakeTest("FRONT", BrakeVerdict.PASS); // the good front axle must not hide the rear one
        pass().andExpect(status().is(422));

        brakeTest("REAR", BrakeVerdict.WARN); // repeated: valid now, and a warning does not block
        pass().andExpect(status().isOk());
    }

    @Test
    void damageIsAdvisoryAndNeverBlocksPassing() throws Exception {
        uploadPhoto(staff)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.findings[0].label").value("dent"))
                .andExpect(jsonPath("$.findings[1].confidence").value(0.4));

        pass().andExpect(status().isOk());
    }

    @Test
    void annotatedPhotoIsServedOnlyThroughItsOwnAppointment() throws Exception {
        long check = idOf(uploadPhoto(staff));

        getAs("/appointments/" + appointment + "/damage-checks/" + check + "/photo", owner)
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(FakeDevices.JPEG));

        User stranger = data.owner();
        long other = book(stranger, data.station(1));
        getAs("/appointments/" + appointment + "/damage-checks/" + check + "/photo", tokenFor(stranger))
                .andExpect(status().isNotFound());
        getAs("/appointments/" + other + "/damage-checks/" + check + "/photo", tokenFor(stranger))
                .andExpect(status().isNotFound());
    }

    @Test
    void offlineDevicesAnswer503AndSaveNothing() throws Exception {
        devices.goOffline();

        brakeTest("FRONT", BrakeVerdict.PASS).andExpect(status().isServiceUnavailable());
        uploadPhoto(staff).andExpect(status().isServiceUnavailable());

        assertThat(rows("brake_test")).isZero();
        assertThat(rows("damage_check")).isZero();
    }

    @Test
    void nothingCanBeMeasuredAfterTheResult() throws Exception {
        pass().andExpect(status().isOk());

        brakeTest("FRONT", BrakeVerdict.PASS).andExpect(status().isConflict());
        uploadPhoto(staff).andExpect(status().isConflict());
    }

    @Test
    void onlyTheStationsOwnStaffMayMeasure() throws Exception {
        String otherStaff = tokenFor(data.staff(data.station(1)));
        String body = """
                {"axle":"FRONT","scenario":0}""";

        postJson("/appointments/" + appointment + "/brake-tests", otherStaff, body).andExpect(status().isForbidden());
        postJson("/appointments/" + appointment + "/brake-tests", owner, body).andExpect(status().isForbidden());
        uploadPhoto(owner).andExpect(status().isForbidden());
        getAs("/appointments/" + appointment + "/measurements", otherStaff).andExpect(status().isForbidden());
    }

    @Test
    void invalidRequestIsRejected() throws Exception {
        postJson("/appointments/" + appointment + "/brake-tests", staff, """
                {"scenario":-1}""").andExpect(status().isBadRequest());
    }
}
