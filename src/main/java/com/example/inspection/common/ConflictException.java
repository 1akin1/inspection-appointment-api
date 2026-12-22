package com.example.inspection.common;

/** The request is valid but clashes with existing data (duplicate plate, full slot...); HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
