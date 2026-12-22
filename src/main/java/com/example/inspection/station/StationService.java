package com.example.inspection.station;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.common.NotFoundException;
import com.example.inspection.station.dto.StationRequest;
import com.example.inspection.station.dto.StationResponse;

@Service
@Transactional(readOnly = true)
public class StationService {

    private final StationRepository stationRepository;

    public StationService(StationRepository stationRepository) {
        this.stationRepository = stationRepository;
    }

    public List<StationResponse> list(String city) {
        List<Station> stations = (city == null || city.isBlank())
                ? stationRepository.findAllByOrderByCityAscNameAsc()
                : stationRepository.findByCityIgnoreCaseOrderByName(city.trim());
        return stations.stream().map(StationResponse::from).toList();
    }

    public List<String> cities() {
        return stationRepository.findDistinctCities();
    }

    public StationResponse get(Long id) {
        return StationResponse.from(findOrThrow(id));
    }

    @Transactional
    public StationResponse create(StationRequest request) {
        Station station = new Station(request.name().trim(), request.city().trim(),
                request.address().trim(), request.capacity());
        return StationResponse.from(stationRepository.save(station));
    }

    @Transactional
    public StationResponse update(Long id, StationRequest request) {
        Station station = findOrThrow(id);
        // No save() call needed: the entity is managed, so the change is flushed on commit.
        station.update(request.name().trim(), request.city().trim(),
                request.address().trim(), request.capacity());
        return StationResponse.from(station);
    }

    @Transactional
    public void delete(Long id) {
        stationRepository.delete(findOrThrow(id));
    }

    /** Used by other modules that need the entity itself, not the DTO. */
    public Station findOrThrow(Long id) {
        return stationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Station " + id + " not found"));
    }
}
