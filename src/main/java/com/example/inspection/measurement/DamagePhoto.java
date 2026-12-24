package com.example.inspection.measurement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The annotated photo of a damage check, kept apart so that lists never load image bytes. */
@Entity
@Table(name = "damage_photo")
public class DamagePhoto {

    @Id
    @Column(name = "damage_check_id")
    private Long damageCheckId;

    @Column(nullable = false)
    private byte[] jpeg;

    protected DamagePhoto() {
    }

    public DamagePhoto(Long damageCheckId, byte[] jpeg) {
        this.damageCheckId = damageCheckId;
        this.jpeg = jpeg;
    }

    public byte[] getJpeg() {
        return jpeg;
    }
}
