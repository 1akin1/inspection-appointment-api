package com.example.inspection.vehicle;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final UserService userService;
    private final InspectionRules rules;
    private final Clock clock;

    public VehicleService(VehicleRepository vehicleRepository, UserService userService,
            InspectionRules rules, Clock clock) {
        this.vehicleRepository = vehicleRepository;
        this.userService = userService;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional
    public VehicleResponse add(Long ownerId, VehicleRequest request) {
        String plate = normalizePlate(request.plate());
        if (vehicleRepository.existsByPlate(plate)) {
            throw new ConflictException("Plate " + plate + " is already registered");
        }
        Vehicle vehicle = new Vehicle(userService.findOrThrow(ownerId), plate, trimToNull(request.brand()),
                trimToNull(request.model()), request.modelYear(), request.inspectionExpiryDate());
        return toResponse(vehicleRepository.save(vehicle));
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
