package com.example.inspection.vehicle;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.inspection.auth.AuthUser;
import com.example.inspection.vehicle.dto.VehicleRequest;
import com.example.inspection.vehicle.dto.VehicleResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/vehicles")
@PreAuthorize("hasRole('OWNER')")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    public ResponseEntity<VehicleResponse> add(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody VehicleRequest request) {
        VehicleResponse created = vehicleService.add(AuthUser.from(jwt).id(), request);
        return ResponseEntity.created(URI.create("/vehicles/" + created.id())).body(created);
    }

    @GetMapping
    public List<VehicleResponse> listMine(@AuthenticationPrincipal Jwt jwt) {
        return vehicleService.listMine(AuthUser.from(jwt).id());
    }

    @GetMapping("/{id}")
    public VehicleResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return vehicleService.getMine(AuthUser.from(jwt).id(), id);
    }

    @PutMapping("/{id}")
    public VehicleResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody VehicleRequest request) {
        return vehicleService.update(AuthUser.from(jwt).id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        vehicleService.delete(AuthUser.from(jwt).id(), id);
    }
}
