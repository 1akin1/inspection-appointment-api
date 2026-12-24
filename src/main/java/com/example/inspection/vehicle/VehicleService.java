package com.example.inspection.vehicle;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.appointment.AppointmentRepository;
import com.example.inspection.common.BusinessRuleException;
import com.example.inspection.common.ConflictException;
import com.example.inspection.common.NotFoundException;
import com.example.inspection.config.InspectionRules;
import com.example.inspection.user.UserService;
import com.example.inspection.vehicle.dto.VehicleRequest;
import com.example.inspection.vehicle.dto.VehicleResponse;

@Service
@Transactional(readOnly = true)
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserService userService;
    private final InspectionRules rules;
    private final Clock clock;

    public VehicleService(VehicleRepository vehicleRepository, AppointmentRepository appointmentRepository,
            UserService userService, InspectionRules rules, Clock clock) {
        this.vehicleRepository = vehicleRepository;
        this.appointmentRepository = appointmentRepository;
        this.userService = userService;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional
    public VehicleResponse add(Long ownerId, VehicleRequest request) {
        String plate = normalizePlate(request.plate());
        requireFreePlate(plate);
        Vehicle vehicle = new Vehicle(userService.findOrThrow(ownerId), plate, trimToNull(request.brand()),
                trimToNull(request.model()), request.modelYear(), request.inspectionExpiryDate());
        return toResponse(vehicleRepository.save(vehicle));
    }

    /**
     * Plate and expiry date can be corrected only until the first booking. Afterwards they belong to
     * an inspection history, and an owner must not be able to extend the inspection by typing a date.
     */
    @Transactional
    public VehicleResponse update(Long ownerId, Long vehicleId, VehicleRequest request) {
        Vehicle vehicle = findOwnedOrThrow(ownerId, vehicleId);
        String plate = normalizePlate(request.plate());
        boolean samePlate = plate.equals(vehicle.getPlate());
        if ((!samePlate || !request.inspectionExpiryDate().equals(vehicle.getInspectionExpiryDate()))
                && appointmentRepository.existsByVehicleId(vehicleId)) {
            throw new BusinessRuleException(
                    "Plate and inspection expiry date cannot be changed once the vehicle has an appointment");
        }
        if (!samePlate) {
            requireFreePlate(plate);
        }
        vehicle.update(plate, trimToNull(request.brand()), trimToNull(request.model()), request.modelYear(),
                request.inspectionExpiryDate());
        return toResponse(vehicle);
    }

    @Transactional
    public void delete(Long ownerId, Long vehicleId) {
        Vehicle vehicle = findOwnedOrThrow(ownerId, vehicleId);
        if (appointmentRepository.existsByVehicleId(vehicleId)) {
            throw new ConflictException("Vehicle " + vehicle.getPlate()
                    + " has appointments; its history must be kept, so it cannot be deleted");
        }
        vehicleRepository.delete(vehicle);
    }

    private void requireFreePlate(String plate) {
        if (vehicleRepository.existsByPlate(plate)) {
            throw new ConflictException("Plate " + plate + " is already registered");
        }
    }

    public List<VehicleResponse> listMine(Long ownerId) {
        return vehicleRepository.findByOwnerIdOrderByPlate(ownerId).stream().map(this::toResponse).toList();
    }

    public VehicleResponse getMine(Long ownerId, Long vehicleId) {
        return toResponse(findOwnedOrThrow(ownerId, vehicleId));
    }

    /**
     * Someone else's vehicle answers 404, not 403: a 403 would confirm that the id exists.
     */
    public Vehicle findOwnedOrThrow(Long ownerId, Long vehicleId) {
        return vehicleRepository.findById(vehicleId)
                .filter(v -> v.isOwnedBy(ownerId))
                .orElseThrow(() -> new NotFoundException("Vehicle " + vehicleId + " not found"));
    }

    public VehicleResponse toResponse(Vehicle v) {
        LocalDate today = LocalDate.now(clock);
        InspectionStatus status = v.inspectionStatus(today, rules.warningDays());
        String warning = switch (status) {
            case EXPIRED -> "Inspection expired on " + v.getInspectionExpiryDate()
                    + ". Driving without a valid inspection is fined; book an appointment now.";
            case EXPIRING_SOON -> "Inspection expires on " + v.getInspectionExpiryDate()
                    + ". Book an appointment before that date.";
            case VALID -> null;
        };
        return new VehicleResponse(v.getId(), v.getPlate(), v.getBrand(), v.getModel(), v.getModelYear(),
                v.getInspectionExpiryDate(), status, warning);
    }

    /** "06 abc 123" -> "06ABC123", so the unique constraint catches the same plate typed differently. */
    static String normalizePlate(String plate) {
        return plate.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
