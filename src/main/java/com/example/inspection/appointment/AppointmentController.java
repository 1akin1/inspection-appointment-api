package com.example.inspection.appointment;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.inspection.appointment.dto.AppointmentResponse;
import com.example.inspection.appointment.dto.BookAppointmentRequest;
import com.example.inspection.appointment.dto.RescheduleRequest;
import com.example.inspection.auth.AuthUser;
import com.example.inspection.inspection.InspectionService;
import com.example.inspection.inspection.dto.InspectionRequest;
import com.example.inspection.inspection.dto.InspectionResponse;

import jakarta.validation.Valid;

@RestController
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final InspectionService inspectionService;

    public AppointmentController(AppointmentService appointmentService, InspectionService inspectionService) {
        this.appointmentService = appointmentService;
        this.inspectionService = inspectionService;
    }

    @PostMapping("/appointments")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<AppointmentResponse> book(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BookAppointmentRequest request) {
        AppointmentResponse created = appointmentService.book(AuthUser.from(jwt).id(), request);
        return ResponseEntity.created(URI.create("/appointments/" + created.id())).body(created);
    }

    @GetMapping("/appointments")
    @PreAuthorize("hasRole('OWNER')")
    public List<AppointmentResponse> listMine(@AuthenticationPrincipal Jwt jwt) {
        return appointmentService.listMine(AuthUser.from(jwt).id());
    }

    @GetMapping("/appointments/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public AppointmentResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return appointmentService.getMine(AuthUser.from(jwt).id(), id);
    }

    @PostMapping("/appointments/{id}/cancel")
    @PreAuthorize("hasRole('OWNER')")
    public AppointmentResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return appointmentService.cancel(AuthUser.from(jwt).id(), id);
    }

    @PostMapping("/appointments/{id}/reschedule")
    @PreAuthorize("hasRole('OWNER')")
    public AppointmentResponse reschedule(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody RescheduleRequest request) {
        return appointmentService.reschedule(AuthUser.from(jwt).id(), id, request.slotId());
    }

    @PostMapping("/appointments/{id}/inspection")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public InspectionResponse recordInspection(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody InspectionRequest request) {
        return inspectionService.record(AuthUser.from(jwt), id, request);
    }

    @GetMapping("/staff/appointments")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public List<AppointmentResponse> forStation(@AuthenticationPrincipal Jwt jwt, @RequestParam LocalDate date,
            @RequestParam(required = false) Long stationId) {
        return appointmentService.listForStation(AuthUser.from(jwt), stationId, date);
    }
}
