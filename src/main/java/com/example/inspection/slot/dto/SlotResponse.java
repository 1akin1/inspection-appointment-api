package com.example.inspection.slot.dto;

import java.time.OffsetDateTime;

public record SlotResponse(Long id, Long stationId, OffsetDateTime startTime, OffsetDateTime endTime,
        int capacity, int remaining) {
}
