package com.example.inspection.report;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.appointment.Appointment;
import com.example.inspection.auth.AuthUser;
import com.example.inspection.common.ConflictException;
import com.example.inspection.config.InspectionRules;
import com.example.inspection.inspection.Inspection;
import com.example.inspection.inspection.InspectionRepository;
import com.example.inspection.inspection.InspectionResult;
import com.example.inspection.measurement.BrakeTestRepository;
import com.example.inspection.measurement.DamageCheckRepository;
import com.example.inspection.measurement.DamagePhoto;
import com.example.inspection.measurement.DamagePhotoRepository;
import com.example.inspection.measurement.MeasurementService;

/**
 * Collects what the report needs. The PDF is created on request and not stored: nothing can be
 * measured after the result, and the plate is fixed after the first booking.
 */
@Service
public class ReportService {

    private final MeasurementService measurementService;
    private final InspectionRepository inspections;
    private final BrakeTestRepository brakeTests;
    private final DamageCheckRepository damageChecks;
    private final DamagePhotoRepository damagePhotos;
    private final InspectionRules rules;
    private final Clock clock;

    public ReportService(MeasurementService measurementService, InspectionRepository inspections,
            BrakeTestRepository brakeTests, DamageCheckRepository damageChecks, DamagePhotoRepository damagePhotos,
            InspectionRules rules, Clock clock) {
        this.measurementService = measurementService;
        this.inspections = inspections;
        this.brakeTests = brakeTests;
        this.damageChecks = damageChecks;
        this.damagePhotos = damagePhotos;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public byte[] create(AuthUser user, Long appointmentId) {
        Appointment appointment = measurementService.findVisible(user, appointmentId);
        Inspection inspection = inspections.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ConflictException("The report is available once a result is recorded"));
        // Not the vehicle's current expiry date: a later inspection would change this older report.
        LocalDate validUntil = inspection.getResult() == InspectionResult.PASSED
                ? LocalDate.ofInstant(inspection.getInspectedAt(), clock.getZone()).plusYears(rules.validityYears())
                : null;
        List<InspectionReportPdf.Photo> photos = damageChecks.findByAppointmentIdOrderById(appointmentId).stream()
                .map(check -> new InspectionReportPdf.Photo(check.getFindings(),
                        damagePhotos.findById(check.getId()).map(DamagePhoto::getJpeg).orElseThrow()))
                .toList();
        return new InspectionReportPdf(clock.getZone()).render(appointment, inspection, validUntil,
                brakeTests.findByAppointmentIdOrderById(appointmentId), photos);
    }
}
