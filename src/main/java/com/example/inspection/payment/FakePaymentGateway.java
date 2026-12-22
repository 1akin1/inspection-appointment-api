package com.example.inspection.payment;

import java.math.BigDecimal;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * SIMULATION. Declines any card token starting with "fail" (e.g. "fail_card"),
 * accepts everything else (e.g. "tok_visa"). No money moves.
 */
@Component
public class FakePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    @Override
    public String charge(BigDecimal amount, String cardToken) {
        if (cardToken.startsWith("fail")) {
            throw new PaymentFailedException("Card was declined (simulated)");
        }
        String reference = "fake_" + UUID.randomUUID();
        log.info("Simulated charge of {} -> {}", amount, reference);
        return reference;
    }

    @Override
    public void refund(String providerReference) {
        log.info("Simulated refund of {}", providerReference);
    }
}
