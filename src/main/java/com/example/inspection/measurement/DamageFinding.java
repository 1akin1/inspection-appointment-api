package com.example.inspection.measurement;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record DamageFinding(@Column(nullable = false, length = 40) String label,
        @Column(nullable = false) double confidence) {
}
