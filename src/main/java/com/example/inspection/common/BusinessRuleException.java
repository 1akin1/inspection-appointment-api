package com.example.inspection.common;

/**
 * The request is well-formed but breaks a business rule (cancellation deadline passed,
 * staff account without a station...). Mapped to HTTP 422 Unprocessable Content.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
