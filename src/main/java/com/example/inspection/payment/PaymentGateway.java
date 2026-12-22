package com.example.inspection.payment;

import java.math.BigDecimal;

/** Port to a payment provider. Only a fake implementation exists: this is a portfolio project. */
public interface PaymentGateway {

    /** @return the provider's reference for the charge; throws PaymentFailedException if declined */
    String charge(BigDecimal amount, String cardToken);

    void refund(String providerReference);
}
