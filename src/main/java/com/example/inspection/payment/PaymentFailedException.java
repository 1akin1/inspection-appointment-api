package com.example.inspection.payment;

/** The card was declined. Unchecked, so @Transactional rolls the booking back. HTTP 402. */
public class PaymentFailedException extends RuntimeException {

    public PaymentFailedException(String message) {
        super(message);
    }
}
