package com.example.inspection.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param cancellationDeadline appointments cannot be cancelled or moved later than this before they start
 * @param standardFee          fee for a normal inspection
 * @param reinspectionFee      reduced fee when re-inspecting within the re-inspection window
 */
@ConfigurationProperties("app.booking")
public record BookingRules(Duration cancellationDeadline, BigDecimal standardFee, BigDecimal reinspectionFee) {
}
