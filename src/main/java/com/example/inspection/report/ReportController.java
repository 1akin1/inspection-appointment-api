package com.example.inspection.report;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.example.inspection.auth.AuthUser;

@RestController
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping(path = "/appointments/{id}/report", produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] report(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return reportService.create(AuthUser.from(jwt), id);
    }
}
