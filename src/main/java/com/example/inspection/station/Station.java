package com.example.inspection.station;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An inspection station. {@code capacity} is the number of inspection lanes,
 * i.e. how many vehicles can be inspected in the same time slot.
 */
@Entity
@Table(name = "station")
public class Station {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 60)
    private String city;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private int capacity;

    /** Required by JPA; not meant to be called by application code. */
    protected Station() {
    }

    public Station(String name, String city, String address, int capacity) {
        update(name, city, address, capacity);
    }

    public void update(String name, String city, String address, int capacity) {
        this.name = name;
        this.city = city;
        this.address = address;
        this.capacity = capacity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }

    public int getCapacity() {
        return capacity;
    }
}
