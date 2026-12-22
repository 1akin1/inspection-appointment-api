-- A time window at a station. capacity = number of lanes at the station when the slot was created.
CREATE TABLE slot (
    id           BIGSERIAL   PRIMARY KEY,
    station_id   BIGINT      NOT NULL REFERENCES station (id),
    start_time   TIMESTAMPTZ NOT NULL,
    end_time     TIMESTAMPTZ NOT NULL,
    capacity     INTEGER     NOT NULL CHECK (capacity > 0),
    booked_count INTEGER     NOT NULL DEFAULT 0 CHECK (booked_count >= 0),
    CONSTRAINT chk_slot_time CHECK (end_time > start_time),
    -- Also serves as the index for "slots of station X on day Y" (leftmost column = station_id).
    CONSTRAINT uq_slot_station_start UNIQUE (station_id, start_time)
);

CREATE TABLE appointment (
    id           BIGSERIAL      PRIMARY KEY,
    vehicle_id   BIGINT         NOT NULL REFERENCES vehicle (id),
    slot_id      BIGINT         NOT NULL REFERENCES slot (id),
    status       VARCHAR(20)    NOT NULL CHECK (status IN ('BOOKED', 'CANCELLED', 'COMPLETED')),
    type         VARCHAR(20)    NOT NULL CHECK (type IN ('STANDARD', 'REINSPECTION')),
    fee          NUMERIC(10, 2) NOT NULL CHECK (fee >= 0),
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    cancelled_at TIMESTAMPTZ
);
CREATE INDEX idx_appointment_vehicle ON appointment (vehicle_id);
CREATE INDEX idx_appointment_slot ON appointment (slot_id);

-- One inspection per appointment (one-to-one, enforced by UNIQUE).
CREATE TABLE inspection (
    id                    BIGSERIAL     PRIMARY KEY,
    appointment_id        BIGINT        NOT NULL UNIQUE REFERENCES appointment (id),
    inspector_id          BIGINT        NOT NULL REFERENCES app_user (id),
    result                VARCHAR(20)   NOT NULL CHECK (result IN ('PASSED', 'FAILED')),
    notes                 VARCHAR(1000),
    reinspection_deadline DATE,
    inspected_at          TIMESTAMPTZ   NOT NULL,
    CONSTRAINT chk_failed_has_deadline CHECK (result <> 'FAILED' OR reinspection_deadline IS NOT NULL)
);

CREATE TABLE payment (
    id                 BIGSERIAL      PRIMARY KEY,
    appointment_id     BIGINT         NOT NULL UNIQUE REFERENCES appointment (id),
    amount             NUMERIC(10, 2) NOT NULL CHECK (amount > 0),
    status             VARCHAR(20)    NOT NULL CHECK (status IN ('PAID', 'REFUNDED')),
    provider_reference VARCHAR(64)    NOT NULL,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    refunded_at        TIMESTAMPTZ
);
