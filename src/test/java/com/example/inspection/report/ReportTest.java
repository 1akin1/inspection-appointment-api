package com.example.inspection.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import com.example.inspection.measurement.BrakeVerdict;
import com.example.inspection.slot.Slot;
import com.example.inspection.station.Station;
import com.example.inspection.support.ApiTest;
import com.example.inspection.support.FakeDevices;
import com.example.inspection.user.User;
import com.example.inspection.vehicle.Vehicle;

class ReportTest extends ApiTest {

    @Autowired
    private FakeDevices devices;

    private String owner;
    private String staff;
    private Vehicle vehicle;
    private String url;

    @BeforeEach
    void setUp() throws Exception {
        Station station = data.station(1);
        User user = data.owner();
        owner = tokenFor(user);
        staff = tokenFor(data.staff(station));
        vehicle = data.vehicle(user);
        Slot slot = data.slot(station, Duration.ofHours(1));
        url = "/appointments/" + idOf(postJson("/appointments", owner, """
                {"vehicleId":%d,"slotId":%d,"cardToken":"tok_visa"}""".formatted(vehicle.getId(), slot.getId())));
        clock.advance(Duration.ofMinutes(65));
    }

    @AfterEach
    void resetDevices() {
        devices.reset();
    }

    private void record(String json) throws Exception {
        postJson(url + "/inspection", staff, json).andExpect(status().isOk());
    }

    private String reportText() throws Exception {
        byte[] pdf = getAs(url + "/report", owner)
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        PdfReader reader = new PdfReader(pdf);
        StringBuilder text = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            text.append(new PdfTextExtractor(reader).getTextFromPage(page));
        }
        return text.toString();
    }

    @Test
    void containsMeasurementsPhotoAndTurkishNotes() throws Exception {
        devices.nextVerdict(BrakeVerdict.FAIL);
        postJson(url + "/brake-tests", staff, """
                {"axle":"FRONT","scenario":0}""").andExpect(status().isCreated());
        mvc.perform(multipart(url + "/damage-checks")
                .file(new MockMultipartFile("photo", "car.jpg", "image/jpeg", new byte[] {1}))
                .header("Authorization", "Bearer " + staff)).andExpect(status().isCreated());
        record("""
                {"result":"FAILED","notes":"Sağ ön fren zayıf, değişmeli"}""");

        assertThat(reportText()).contains(vehicle.getPlate(), "FAILED", "Re-inspection by", "3001 N", "40.0 %",
                "imbalance, ovality", "dent (80%)", "Sağ ön fren zayıf, değişmeli", "Not an official document");
    }

    @Test
    void worksWithoutAnyMeasurement() throws Exception {
        record("""
                {"result":"PASSED"}""");
        assertThat(reportText()).contains("PASSED", "Valid until", "No brake test was made", "No photo was analysed");
    }

    @Test
    void doesNotExistBeforeTheResult() throws Exception {
        getAs(url + "/report", owner).andExpect(status().isConflict());
    }

    @Test
    void isPrivate() throws Exception {
        record("""
                {"result":"PASSED"}""");
        getAs(url + "/report", tokenFor(data.owner())).andExpect(status().isNotFound());
        getAs(url + "/report", tokenFor(data.staff(data.station(1)))).andExpect(status().isForbidden());
        getAs(url + "/report", null).andExpect(status().isUnauthorized());
    }
}
