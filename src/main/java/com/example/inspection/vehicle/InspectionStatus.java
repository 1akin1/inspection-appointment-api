package com.example.inspection.vehicle;

public enum InspectionStatus {
    VALID,
    /** Expires within the warning window (30 days by default). */
    EXPIRING_SOON,
    EXPIRED
}
