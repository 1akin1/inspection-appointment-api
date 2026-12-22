package com.example.inspection.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Plain unit tests: no Spring, no database, milliseconds to run. */
class VehicleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    private static Vehicle expiringOn(LocalDate date) {
        return new Vehicle(null, "06ABC123", null, null, null, date);
    }

    @Test
    void inspectionStatusFollowsTheExpiryDate() {
        assertThat(expiringOn(TODAY.minusDays(1)).inspectionStatus(TODAY, 30)).isEqualTo(InspectionStatus.EXPIRED);
        assertThat(expiringOn(TODAY).inspectionStatus(TODAY, 30)).isEqualTo(InspectionStatus.EXPIRING_SOON);
        assertThat(expiringOn(TODAY.plusDays(30)).inspectionStatus(TODAY, 30))
                .isEqualTo(InspectionStatus.EXPIRING_SOON);
        assertThat(expiringOn(TODAY.plusDays(31)).inspectionStatus(TODAY, 30)).isEqualTo(InspectionStatus.VALID);
    }

    @Test
    void platesAreNormalized() {
        assertThat(VehicleService.normalizePlate(" 06 abc 123 ")).isEqualTo("06ABC123");
        assertThat(VehicleService.normalizePlate("34\tkl\t9")).isEqualTo("34KL9");
    }
}
