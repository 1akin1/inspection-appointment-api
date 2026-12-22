package com.example.inspection.vehicle;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByOwnerIdOrderByPlate(Long ownerId);

    boolean existsByPlate(String plate);
}
