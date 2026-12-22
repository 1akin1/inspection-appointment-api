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
import com.example.inspection.user.UserService;
import com.example.inspection.vehicle.Vehicle;

@Service
public class InspectionService {

    private final InspectionRepository inspectionRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserService userService;
    private final InspectionRules rules;
    private final Clock clock;

    public InspectionService(InspectionRepository inspectionRepository, AppointmentRepository appointmentRepository,
            UserService userService, InspectionRules rules, Clock clock) {
        this.inspectionRepository = inspectionRepository;
        this.appointmentRepository = appointmentRepository;
        this.userService = userService;
        this.rules = rules;
        this.clock = clock;
    }

    /**
     * Staff enter the result for an appointment at their own station. One transaction: the
     * inspection row, the appointment status and the vehicle's new expiry date change together.
     */
    @Transactional
    public InspectionResponse record(AuthUser staff, Long appointmentId, InspectionRequest request) {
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
        Instant now = clock.instant();
        if (now.isBefore(appointment.getSlot().getStartTime())) {
            throw new BusinessRuleException("The appointment has not started yet");
        }

        LocalDate today = LocalDate.now(clock);
        Vehicle vehicle = appointment.getVehicle();
        LocalDate deadline = null;
        LocalDate newExpiry = null;
        if (request.result() == InspectionResult.PASSED) {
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
}
