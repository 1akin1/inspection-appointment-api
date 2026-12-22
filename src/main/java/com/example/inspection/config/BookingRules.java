package com.example.inspection.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param cancellationDeadline appointments cannot be cancelled or moved later than this before they start
 * @param standardFee          fee for a normal inspection
 * @param reinspectionFee      reduced fee when re-inspecting within the re-inspection window
 * @param locking              how concurrent bookings of the same slot are serialized
 */
@ConfigurationProperties("app.booking")
public record BookingRules(Duration cancellationDeadline, BigDecimal standardFee, BigDecimal reinspectionFee,
        Locking locking) {

    public enum Locking {
        /** @Version check at commit; the loser retries. No waiting, best when conflicts are rare. */
        OPTIMISTIC,
        /** SELECT ... FOR UPDATE; others wait in line. Simple, but holds row locks while waiting. */
        PESSIMISTIC
    }

    public BookingRules {
        if (locking == null) {
            locking = Locking.OPTIMISTIC;
        }
    }
}
