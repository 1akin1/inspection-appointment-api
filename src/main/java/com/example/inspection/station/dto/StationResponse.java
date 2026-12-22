package com.example.inspection.station.dto;

import com.example.inspection.station.Station;

/**
 * What the API returns. Kept separate from the entity so the JSON contract does not
 * change when the table changes, and so lazy JPA relations are never serialized.
 */
public record StationResponse(Long id, String name, String city, String address, int capacity) {

    public static StationResponse from(Station station) {
        return new StationResponse(station.getId(), station.getName(), station.getCity(),
                station.getAddress(), station.getCapacity());
    }
}
