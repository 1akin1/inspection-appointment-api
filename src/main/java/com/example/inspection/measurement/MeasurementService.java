package com.example.inspection.measurement;

import java.time.Clock;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.inspection.appointment.Appointment;
import com.example.inspection.appointment.AppointmentRepository;
import com.example.inspection.auth.AuthUser;
import com.example.inspection.common.NotFoundException;
import com.example.inspection.inspection.InspectionService;
import com.example.inspection.measurement.dto.BrakeTestRequest;
import com.example.inspection.measurement.dto.BrakeTestResponse;
import com.example.inspection.measurement.dto.DamageCheckResponse;
import com.example.inspection.measurement.dto.MeasurementsResponse;
import com.example.inspection.user.Role;
import com.example.inspection.user.UserService;

/**
 * Takes measurements and stores them with the appointment. The backend calls the devices itself:
 * if the browser sent the numbers, anyone with a staff login could send invented ones.
 */
@Service
public class MeasurementService {

    private final BrakeBench brakeBench;
    private final DamageDetector damageDetector;
    private final BrakeTestRepository brakeTests;
    private final DamageCheckRepository damageChecks;
    private final DamagePhotoRepository damagePhotos;
    private final AppointmentRepository appointments;
    private final InspectionService inspectionService;
    private final UserService userService;
    private final Clock clock;
    private final TransactionTemplate tx;

    public MeasurementService(BrakeBench brakeBench, DamageDetector damageDetector, BrakeTestRepository brakeTests,
            DamageCheckRepository damageChecks, DamagePhotoRepository damagePhotos,
            AppointmentRepository appointments, InspectionService inspectionService, UserService userService,
            Clock clock, PlatformTransactionManager transactionManager) {
        this.brakeBench = brakeBench;
        this.damageDetector = damageDetector;
        this.brakeTests = brakeTests;
        this.damageChecks = damageChecks;
        this.damagePhotos = damagePhotos;
        this.appointments = appointments;
        this.inspectionService = inspectionService;
        this.userService = userService;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public List<BrakeBench.Scenario> scenarios() {
        return brakeBench.scenarios();
    }

    /**
     * Check, measure, save - with the slow device call outside any transaction, so a hanging device
     * never holds a database connection. The appointment is checked again before saving because it
     * may have been completed in the meantime.
     */
    public BrakeTestResponse runBrakeTest(AuthUser staff, Long appointmentId, BrakeTestRequest request) {
        tx.executeWithoutResult(status -> inspectionService.findInspectable(staff, appointmentId));
        BrakeBench.Reading reading = brakeBench.run(request.scenario());
        return tx.execute(status -> {
            Appointment appointment = inspectionService.findInspectable(staff, appointmentId);
            return BrakeTestResponse.from(brakeTests.save(new BrakeTest(appointment,
                    userService.findOrThrow(staff.id()), request.axle(), reading, clock.instant())));
        });
    }

    public DamageCheckResponse checkDamage(AuthUser staff, Long appointmentId, byte[] photo) {
        tx.executeWithoutResult(status -> inspectionService.findInspectable(staff, appointmentId));
        DamageDetector.Analysis analysis = damageDetector.analyse(photo);
        return tx.execute(status -> {
            Appointment appointment = inspectionService.findInspectable(staff, appointmentId);
            DamageCheck check = damageChecks.save(new DamageCheck(appointment,
                    userService.findOrThrow(staff.id()), analysis.findings(), clock.instant()));
            damagePhotos.save(new DamagePhoto(check.getId(), analysis.annotatedJpeg()));
            return DamageCheckResponse.from(check);
        });
    }

    @Transactional(readOnly = true)
    public MeasurementsResponse list(AuthUser user, Long appointmentId) {
        findVisible(user, appointmentId);
        return new MeasurementsResponse(
                brakeTests.findByAppointmentIdOrderById(appointmentId).stream().map(BrakeTestResponse::from).toList(),
                damageChecks.findByAppointmentIdOrderById(appointmentId).stream()
                        .map(DamageCheckResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public byte[] photo(AuthUser user, Long appointmentId, Long checkId) {
        findVisible(user, appointmentId);
        // The check must belong to this appointment, or its id could be used to read another car's photo.
        if (!damageChecks.existsByIdAndAppointmentId(checkId, appointmentId)) {
            throw new NotFoundException("Damage check " + checkId + " not found");
        }
        return damagePhotos.findById(checkId).map(DamagePhoto::getJpeg)
                .orElseThrow(() -> new NotFoundException("Damage check " + checkId + " has no photo"));
    }

    /** The appointment, if this user may see it: owners their own, staff their station's, admins all. */
    public Appointment findVisible(AuthUser user, Long appointmentId) {
        Appointment appointment = appointments.findWithDetailsById(appointmentId)
                .filter(a -> user.role() != Role.OWNER || a.getVehicle().isOwnedBy(user.id()))
                .orElseThrow(() -> new NotFoundException("Appointment " + appointmentId + " not found"));
        if (user.role() == Role.STAFF && !appointment.getSlot().getStation().getId().equals(user.stationId())) {
            throw new AccessDeniedException("Appointment belongs to another station");
        }
        return appointment;
    }
}
