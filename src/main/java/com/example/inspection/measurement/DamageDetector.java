package com.example.inspection.measurement;

import java.util.List;

/** Finds visible damage on a photo. Assistive: its answer never decides an inspection result. */
public interface DamageDetector {

    Analysis analyse(byte[] photo);

    /** @param annotatedJpeg the photo, re-encoded by the detector, with the findings drawn on it */
    record Analysis(List<DamageFinding> findings, byte[] annotatedJpeg) {
    }
}
