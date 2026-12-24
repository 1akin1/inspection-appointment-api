package com.example.inspection.slot;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.inspection.slot.dto.GenerateSlotsRequest;
import com.example.inspection.slot.dto.SlotResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/stations/{stationId}/slots")
public class SlotController {

    private final SlotService slotService;

    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    @GetMapping
    public List<SlotResponse> available(@PathVariable Long stationId, @RequestParam LocalDate date) {
        return slotService.available(stationId, date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public List<SlotResponse> generate(@PathVariable Long stationId,
            @Valid @RequestBody GenerateSlotsRequest request) {
        return slotService.generate(stationId, request);
    }

    @DeleteMapping("/{slotId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long stationId, @PathVariable Long slotId) {
        slotService.delete(stationId, slotId);
    }
}
