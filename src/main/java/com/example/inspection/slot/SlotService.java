package com.example.inspection.slot;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.common.BusinessRuleException;
import com.example.inspection.common.ConflictException;
import com.example.inspection.common.NotFoundException;
import com.example.inspection.config.BookingRules;
import com.example.inspection.slot.dto.GenerateSlotsRequest;
import com.example.inspection.slot.dto.SlotResponse;
import com.example.inspection.station.Station;
import com.example.inspection.station.StationService;

@Service
@Transactional(readOnly = true)
public class SlotService {

    private final SlotRepository slotRepository;
    private final StationService stationService;
    private final BookingRules bookingRules;
    private final Clock clock;

    public SlotService(SlotRepository slotRepository, StationService stationService, BookingRules bookingRules,
            Clock clock) {
        this.slotRepository = slotRepository;
        this.stationService = stationService;
        this.bookingRules = bookingRules;
        this.clock = clock;
    }

    /** Free, future slots of a station on one day. */
    public List<SlotResponse> available(Long stationId, LocalDate date) {
        stationService.findOrThrow(stationId);
        Instant now = clock.instant();
        return slotsOfDay(stationId, date).stream()
                .filter(s -> !s.isFull() && s.getStartTime().isAfter(now))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public List<SlotResponse> generate(Long stationId, GenerateSlotsRequest request) {
        if (!request.closingTime().isAfter(request.openingTime())) {
            throw new BusinessRuleException("closingTime must be after openingTime");
        }
        if (request.date().isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleException("Cannot create slots in the past");
        }
        Station station = stationService.findOrThrow(stationId);
        ZoneId zone = clock.getZone();
        Set<Instant> existing = new HashSet<>();
        slotsOfDay(stationId, request.date()).forEach(s -> existing.add(s.getStartTime()));

        List<Slot> created = new ArrayList<>();
        LocalDateTime start = request.date().atTime(request.openingTime());
        LocalDateTime closing = request.date().atTime(request.closingTime());
        while (!start.plusMinutes(request.slotMinutes()).isAfter(closing)) {
            LocalDateTime end = start.plusMinutes(request.slotMinutes());
            Instant startInstant = start.atZone(zone).toInstant();
            // Calling generate twice for the same day is harmless: existing slots are skipped.
            if (!existing.contains(startInstant)) {
                created.add(new Slot(station, startInstant, end.atZone(zone).toInstant(), station.getCapacity()));
            }
            start = end;
        }
        return slotRepository.saveAll(created).stream().map(this::toResponse).toList();
    }

    /** Only slots nobody ever booked; the foreign key of the appointments is the guarantee. */
    @Transactional
    public void delete(Long stationId, Long slotId) {
        Slot slot = findOrThrow(slotId);
        if (!slot.getStation().getId().equals(stationId)) {
            throw new NotFoundException("Slot " + slotId + " not found");
        }
        slotRepository.delete(slot);
        try {
            slotRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("This slot has or had appointments and cannot be deleted");
        }
    }

    public Slot findOrThrow(Long slotId) {
        return slotRepository.findById(slotId)
                .orElseThrow(() -> new NotFoundException("Slot " + slotId + " not found"));
    }

    /** Loads a slot that is about to be booked, with a row lock if the pessimistic strategy is on. */
    public Slot findForBooking(Long slotId) {
        var slot = bookingRules.locking() == BookingRules.Locking.PESSIMISTIC
                ? slotRepository.findByIdForUpdate(slotId)
                : slotRepository.findById(slotId);
        return slot.orElseThrow(() -> new NotFoundException("Slot " + slotId + " not found"));
    }

    public SlotResponse toResponse(Slot slot) {
        ZoneId zone = clock.getZone();
        return new SlotResponse(slot.getId(), slot.getStation().getId(),
                slot.getStartTime().atZone(zone).toOffsetDateTime(),
                slot.getEndTime().atZone(zone).toOffsetDateTime(),
                slot.getCapacity(), slot.remaining());
    }

    private List<Slot> slotsOfDay(Long stationId, LocalDate date) {
        ZoneId zone = clock.getZone();
        return slotRepository.findByStationBetween(stationId, date.atStartOfDay(zone).toInstant(),
                date.plusDays(1).atStartOfDay(zone).toInstant());
    }
}
