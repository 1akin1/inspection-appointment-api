package com.example.inspection.appointment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.inspection.appointment.dto.AppointmentResponse;
import com.example.inspection.appointment.dto.BookAppointmentRequest;
import com.example.inspection.auth.AuthUser;
import com.example.inspection.common.BusinessRuleException;
import com.example.inspection.common.ConflictException;
import com.example.inspection.common.NotFoundException;
import com.example.inspection.config.BookingRules;
import com.example.inspection.config.InspectionRules;
import com.example.inspection.inspection.Inspection;
import com.example.inspection.inspection.InspectionRepository;
import com.example.inspection.inspection.InspectionResult;
import com.example.inspection.payment.Payment;
import com.example.inspection.payment.PaymentGateway;
import com.example.inspection.payment.PaymentRepository;
import com.example.inspection.payment.PaymentStatus;
import com.example.inspection.slot.Slot;
import com.example.inspection.slot.SlotService;
import com.example.inspection.vehicle.InspectionStatus;
import com.example.inspection.vehicle.Vehicle;
import com.example.inspection.vehicle.VehicleService;

/**
 * All appointment business rules live here, not in the controller: the same rules then apply
 * whatever calls them (REST, a scheduled job, a test), and each use case is one transaction.
 */
@Service
public class AppointmentService {

    /** With optimistic locking, a booking that lost a race is retried this many times in total. */
    static final int MAX_ATTEMPTS = 5;

    private final AppointmentRepository appointmentRepository;
    private final SlotService slotService;
    private final VehicleService vehicleService;
    private final InspectionRepository inspectionRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final BookingRules bookingRules;
    private final InspectionRules inspectionRules;
    private final Clock clock;
    private final TransactionTemplate tx;

    public AppointmentService(AppointmentRepository appointmentRepository, SlotService slotService,
            VehicleService vehicleService, InspectionRepository inspectionRepository,
            PaymentRepository paymentRepository, PaymentGateway paymentGateway, BookingRules bookingRules,
            InspectionRules inspectionRules, Clock clock, PlatformTransactionManager transactionManager) {
        this.appointmentRepository = appointmentRepository;
        this.slotService = slotService;
        this.vehicleService = vehicleService;
        this.inspectionRepository = inspectionRepository;
        this.paymentRepository = paymentRepository;
        this.paymentGateway = paymentGateway;
        this.bookingRules = bookingRules;
        this.inspectionRules = inspectionRules;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /**
     * Book -> take a lane in the slot -> charge. If the charge fails, PaymentFailedException
     * (unchecked) rolls back the whole transaction: no appointment, no lane taken.
     */
    public AppointmentResponse book(Long ownerId, BookAppointmentRequest request) {
        return inTransactionWithRetry(() -> doBook(ownerId, request));
    }

    public AppointmentResponse cancel(Long ownerId, Long appointmentId) {
        return inTransactionWithRetry(() -> doCancel(ownerId, appointmentId));
    }

    /** Moves the booking to another slot (possibly at another station) in one transaction. */
    public AppointmentResponse reschedule(Long ownerId, Long appointmentId, Long newSlotId) {
        return inTransactionWithRetry(() -> doReschedule(ownerId, appointmentId, newSlotId));
    }

    /**
     * Each attempt is a fresh transaction (TransactionTemplate), so a retry re-reads the slot and
     * sees the winner's booking; if the slot is now full, the retry ends with a normal 409.
     * A retry inside one transaction would not work: its stale entities would fail again.
     */
    private AppointmentResponse inTransactionWithRetry(Supplier<AppointmentResponse> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return tx.execute(status -> work.get());
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    private AppointmentResponse doBook(Long ownerId, BookAppointmentRequest request) {
        Vehicle vehicle = vehicleService.findOwnedOrThrow(ownerId, request.vehicleId());
        if (appointmentRepository.existsByVehicleIdAndStatus(vehicle.getId(), AppointmentStatus.BOOKED)) {
            throw new ConflictException("Vehicle " + vehicle.getPlate() + " already has an active appointment");
        }
        Slot slot = slotService.findForBooking(request.slotId());
        Instant now = clock.instant();
        requireBookable(slot, now);

        slot.book();

        LocalDate slotDate = slot.getStartTime().atZone(clock.getZone()).toLocalDate();
        boolean reinspection = inspectionRepository
                .findFirstByAppointmentVehicleIdOrderByInspectedAtDesc(vehicle.getId())
                .map(last -> last.grantsReinspectionOn(slotDate))
                .orElse(false);
        AppointmentType type = reinspection ? AppointmentType.REINSPECTION : AppointmentType.STANDARD;
        BigDecimal fee = reinspection ? bookingRules.reinspectionFee() : bookingRules.standardFee();

        Appointment appointment = appointmentRepository.save(new Appointment(vehicle, slot, type, fee, now));

        Payment payment = null;
        if (fee.signum() > 0) {
            String reference = paymentGateway.charge(fee, request.cardToken());
            payment = paymentRepository.save(new Payment(appointment, fee, reference, now));
        }
        return toResponse(appointment, payment, warningsFor(vehicle, slotDate));
    }

    private AppointmentResponse doCancel(Long ownerId, Long appointmentId) {
        Appointment appointment = findOwnedOrThrow(ownerId, appointmentId);
        Instant now = clock.instant();
        requireChangeable(appointment, now);

        appointment.cancel(now);
        appointment.getSlot().release();
        Payment payment = paymentRepository.findByAppointmentId(appointmentId).orElse(null);
        if (payment != null && payment.getStatus() == PaymentStatus.PAID) {
            paymentGateway.refund(payment.getProviderReference());
            payment.markRefunded(now);
        }
        return toResponse(appointment, payment, List.of());
    }

    private AppointmentResponse doReschedule(Long ownerId, Long appointmentId, Long newSlotId) {
        Appointment appointment = findOwnedOrThrow(ownerId, appointmentId);
        Instant now = clock.instant();
        requireChangeable(appointment, now);
        if (appointment.getSlot().getId().equals(newSlotId)) {
            throw new BusinessRuleException("The appointment is already in this slot");
        }
        Slot newSlot = slotService.findForBooking(newSlotId);
        requireBookable(newSlot, now);

        newSlot.book();
        appointment.getSlot().release();
        appointment.moveTo(newSlot);

        Payment payment = paymentRepository.findByAppointmentId(appointmentId).orElse(null);
        LocalDate slotDate = newSlot.getStartTime().atZone(clock.getZone()).toLocalDate();
        return toResponse(appointment, payment, warningsFor(appointment.getVehicle(), slotDate));
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> listMine(Long ownerId) {
        List<Appointment> appointments = appointmentRepository.findByOwner(ownerId);
        Map<Long, InspectionResult> results = resultsOf(appointments);
        return appointments.stream()
                .map(a -> toResponse(a, paymentRepository.findByAppointmentId(a.getId()).orElse(null),
                        results.get(a.getId()), List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AppointmentResponse getMine(Long ownerId, Long appointmentId) {
        Appointment appointment = findOwnedOrThrow(ownerId, appointmentId);
        return toResponse(appointment, paymentRepository.findByAppointmentId(appointmentId).orElse(null),
                resultsOf(List.of(appointment)).get(appointmentId), List.of());
    }

    /** Staff: the day's appointments at their own station. Admins may ask for any station. */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> listForStation(AuthUser user, Long requestedStationId, LocalDate date) {
        Long stationId = user.isAdmin() ? requestedStationId : user.stationId();
        if (stationId == null) {
            throw new BusinessRuleException("stationId is required");
        }
        ZoneId zone = clock.getZone();
        List<Appointment> appointments = appointmentRepository.findForStationBetween(stationId,
                date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant());
        Map<Long, InspectionResult> results = resultsOf(appointments);
        return appointments.stream().map(a -> toResponse(a, null, results.get(a.getId()), List.of())).toList();
    }

    /** One query for the whole list instead of one per appointment. */
    private Map<Long, InspectionResult> resultsOf(List<Appointment> appointments) {
        return inspectionRepository.findByAppointmentIdIn(appointments.stream().map(Appointment::getId).toList())
                .stream().collect(Collectors.toMap(i -> i.getAppointment().getId(), Inspection::getResult));
    }

    private void requireBookable(Slot slot, Instant now) {
        if (!slot.getStartTime().isAfter(now)) {
            throw new BusinessRuleException("This slot is in the past");
        }
        if (slot.isFull()) {
            throw new ConflictException("Slot " + slot.getId() + " is full");
        }
    }

    /** Cancellation deadline: no changes later than N hours before the appointment starts. */
    private void requireChangeable(Appointment appointment, Instant now) {
        if (!appointment.isBooked()) {
            throw new BusinessRuleException("Only booked appointments can be changed");
        }
        Instant deadline = appointment.getSlot().getStartTime().minus(bookingRules.cancellationDeadline());
        if (now.isAfter(deadline)) {
            throw new BusinessRuleException("Appointments can only be changed until "
                    + bookingRules.cancellationDeadline().toHours() + " hours before they start");
        }
    }

    private Appointment findOwnedOrThrow(Long ownerId, Long appointmentId) {
        return appointmentRepository.findWithDetailsById(appointmentId)
                .filter(a -> a.getVehicle().isOwnedBy(ownerId))
                .orElseThrow(() -> new NotFoundException("Appointment " + appointmentId + " not found"));
    }

    private List<String> warningsFor(Vehicle vehicle, LocalDate slotDate) {
        List<String> warnings = new ArrayList<>();
        InspectionStatus status = vehicle.inspectionStatus(LocalDate.now(clock), inspectionRules.warningDays());
        if (status == InspectionStatus.EXPIRED) {
            warnings.add("Inspection already expired on " + vehicle.getInspectionExpiryDate()
                    + "; the vehicle may be fined until it passes.");
        } else if (slotDate.isAfter(vehicle.getInspectionExpiryDate())) {
            warnings.add("This appointment is after the inspection expiry date ("
                    + vehicle.getInspectionExpiryDate() + "); consider an earlier slot.");
        }
        return warnings;
    }

    private AppointmentResponse toResponse(Appointment a, Payment payment, List<String> warnings) {
        return toResponse(a, payment, null, warnings);
    }

    private AppointmentResponse toResponse(Appointment a, Payment payment, InspectionResult result,
            List<String> warnings) {
        Slot slot = a.getSlot();
        ZoneId zone = clock.getZone();
        return new AppointmentResponse(a.getId(), a.getStatus(), a.getType(), a.getFee(),
                payment == null ? null : payment.getStatus(),
                a.getVehicle().getId(), a.getVehicle().getPlate(),
                slot.getStation().getId(), slot.getStation().getName(), slot.getStation().getCity(),
                slot.getId(), slot.getStartTime().atZone(zone).toOffsetDateTime(),
                slot.getEndTime().atZone(zone).toOffsetDateTime(), result, warnings);
    }
}
