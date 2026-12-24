package com.example.inspection.inspection;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.appointment.Appointment;
import com.example.inspection.appointment.AppointmentRepository;
import com.example.inspection.auth.AuthUser;
import com.example.inspection.common.BusinessRuleException;
import com.example.inspection.common.ConflictException;
import com.example.inspection.common.NotFoundException;
import com.example.inspection.config.InspectionRules;
import com.example.inspection.inspection.dto.InspectionRequest;
import com.example.inspection.inspection.dto.InspectionResponse;
import com.example.inspection.measurement.Axle;
import com.example.inspection.measurement.BrakeTest;
import com.example.inspection.measurement.BrakeTestRepository;
import com.example.inspection.user.UserService;
import com.example.inspection.vehicle.Vehicle;

@Service
public class InspectionService {

    private final InspectionRepository inspectionRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserService userService;
    private final BrakeTestRepository brakeTestRepository;
    private final InspectionRules rules;
    private final Clock clock;

    public InspectionService(InspectionRepository inspectionRepository, AppointmentRepository appointmentRepository,
            UserService userService, BrakeTestRepository brakeTestRepository, InspectionRules rules,
            Clock clock) {
        this.inspectionRepository = inspectionRepository;
        this.appointmentRepository = appointmentRepository;
        this.userService = userService;
        this.brakeTestRepository = brakeTestRepository;
        this.rules = rules;
        this.clock = clock;
    }

    /**
     * The appointment, if this staff member may work on it now: at their own station, booked,
     * started, and without a result. Call it inside a transaction.
     */
    public Appointment findInspectable(AuthUser staff, Long appointmentId) {
        Appointment appointment = appointmentRepository.findWithDetailsById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment " + appointmentId + " not found"));
        Long stationId = appointment.getSlot().getStation().getId();
        if (!staff.isAdmin() && !stationId.equals(staff.stationId())) {
            throw new AccessDeniedException("Appointment belongs to another station");
        }
        if (inspectionRepository.existsByAppointmentId(appointmentId)) {
            throw new ConflictException("A result was already recorded for appointment " + appointmentId);
        }
        if (!appointment.isBooked()) {
            throw new BusinessRuleException("Only booked appointments can be inspected");
        }
        if (clock.instant().isBefore(appointment.getSlot().getStartTime())) {
            throw new BusinessRuleException("The appointment has not started yet");
        }
        return appointment;
    }

    /**
     * Staff enter the result for an appointment at their own station. One transaction: the
     * inspection row, the appointment status and the vehicle's new expiry date change together.
     */
    @Transactional
    public InspectionResponse record(AuthUser staff, Long appointmentId, InspectionRequest request) {
        Appointment appointment = findInspectable(staff, appointmentId);
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);
        Vehicle vehicle = appointment.getVehicle();
        LocalDate deadline = null;
        LocalDate newExpiry = null;
        if (request.result() == InspectionResult.PASSED) {
            requireBrakesAllowPassing(appointmentId);
            newExpiry = today.plusYears(rules.validityYears());
            vehicle.renewInspection(newExpiry);
        } else {
            deadline = request.reinspectionDeadline() != null
                    ? request.reinspectionDeadline()
                    : today.plusDays(rules.reinspectionDays());
            if (deadline.isBefore(today)) {
                throw new BusinessRuleException("reinspectionDeadline cannot be in the past");
            }
        }
        appointment.complete();
        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
        Inspection inspection = inspectionRepository.save(new Inspection(appointment,
                userService.findOrThrow(staff.id()), request.result(), notes, deadline, now));
        return new InspectionResponse(inspection.getId(), appointmentId, vehicle.getId(), vehicle.getPlate(),
                inspection.getResult(), notes, deadline, newExpiry, now);
    }

    /**
     * A person decides the result, but cannot pass a vehicle against the bench: the latest test of
     * each axle must be PASS or WARN. INVALID blocks too, because it means "not measured yet".
     */
    private void requireBrakesAllowPassing(Long appointmentId) {
        for (Axle axle : Axle.values()) {
            BrakeTest latest = brakeTestRepository
                    .findFirstByAppointmentIdAndAxleOrderByIdDesc(appointmentId, axle).orElse(null);
            if (latest == null) {
                if (rules.requireBrakeTest()) {
                    throw new BusinessRuleException("Cannot pass: the " + axle + " axle has no brake test");
                }
            } else if (!latest.getVerdict().allowsPassing()) {
                throw new BusinessRuleException("Cannot pass: the latest brake test of the " + axle + " axle is "
                        + latest.getVerdict());
            }
        }
    }
}
