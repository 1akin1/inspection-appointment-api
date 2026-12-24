package com.example.inspection.measurement;

/** The bench or the damage detector did not give a usable answer; HTTP 503. Nothing was saved. */
public class DeviceUnavailableException extends RuntimeException {

    public DeviceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
