package com.example.inspection.measurement;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.inspection.auth.AuthUser;
import com.example.inspection.measurement.dto.BrakeTestRequest;
import com.example.inspection.measurement.dto.BrakeTestResponse;
import com.example.inspection.measurement.dto.DamageCheckResponse;
import com.example.inspection.measurement.dto.MeasurementsResponse;

import jakarta.validation.Valid;

@RestController
public class MeasurementController {

    private final MeasurementService measurementService;

    public MeasurementController(MeasurementService measurementService) {
        this.measurementService = measurementService;
    }

    @GetMapping("/staff/brake-bench/scenarios")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public List<BrakeBench.Scenario> scenarios() {
        return measurementService.scenarios();
    }

    @PostMapping("/appointments/{id}/brake-tests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public BrakeTestResponse runBrakeTest(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody BrakeTestRequest request) {
        return measurementService.runBrakeTest(AuthUser.from(jwt), id, request);
    }

    @PostMapping(path = "/appointments/{id}/damage-checks", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public DamageCheckResponse checkDamage(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @RequestParam MultipartFile photo) throws IOException {
        return measurementService.checkDamage(AuthUser.from(jwt), id, photo.getBytes());
    }

    @GetMapping("/appointments/{id}/measurements")
    public MeasurementsResponse measurements(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return measurementService.list(AuthUser.from(jwt), id);
    }

    @GetMapping(path = "/appointments/{id}/damage-checks/{checkId}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] photo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long checkId) {
        return measurementService.photo(AuthUser.from(jwt), id, checkId);
    }
}
