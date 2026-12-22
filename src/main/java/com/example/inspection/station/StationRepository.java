package com.example.inspection.station;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StationRepository extends JpaRepository<Station, Long> {

    List<Station> findByCityIgnoreCaseOrderByName(String city);

    List<Station> findAllByOrderByCityAscNameAsc();

    @Query("select distinct s.city from Station s order by s.city")
    List<String> findDistinctCities();
}
