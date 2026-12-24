package com.example.inspection.measurement;

/** The bench firmware's own verdict; the names match its serial protocol. */
public enum BrakeVerdict {
    PASS,
    WARN,
    FAIL,
    /** The measurement cannot be trusted (vibration, drift, brake not applied...): repeat it. */
    INVALID;

    public boolean allowsPassing() {
        return this == PASS || this == WARN;
    }
}
