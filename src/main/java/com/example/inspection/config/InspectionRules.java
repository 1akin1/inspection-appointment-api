package com.example.inspection.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Business-rule numbers live in configuration, not in code, so they can change without a release.
 *
 * @param warningDays      warn the owner when the inspection expires within this many days
 * @param validityYears    how long a passed inspection is valid
 * @param reinspectionDays after a failed inspection, the owner may re-inspect for the
 *                         reduced fee within this many days
 */
@ConfigurationProperties("app.inspection")
public record InspectionRules(int warningDays, int validityYears, int reinspectionDays) {
}
