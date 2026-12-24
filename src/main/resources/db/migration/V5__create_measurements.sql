-- Measurements taken during an appointment. Several per appointment: an INVALID brake test is
-- repeated, and the history is kept. The latest test per axle is the one that counts.
CREATE TABLE brake_test (
    id             BIGSERIAL        PRIMARY KEY,
    appointment_id BIGINT           NOT NULL REFERENCES appointment (id),
    measured_by_id BIGINT           NOT NULL REFERENCES app_user (id),
    axle           VARCHAR(10)      NOT NULL CHECK (axle IN ('FRONT', 'REAR')),
    verdict        VARCHAR(10)      NOT NULL CHECK (verdict IN ('PASS', 'WARN', 'FAIL', 'INVALID')),
    left_force_n   DOUBLE PRECISION NOT NULL,
    right_force_n  DOUBLE PRECISION NOT NULL,
    imbalance_pct  DOUBLE PRECISION NOT NULL,
    flags          VARCHAR(200)     NOT NULL,
    scenario       VARCHAR(40)      NOT NULL,
    measured_at    TIMESTAMPTZ      NOT NULL
);
CREATE INDEX idx_brake_test_appointment ON brake_test (appointment_id);

CREATE TABLE damage_check (
    id             BIGSERIAL   PRIMARY KEY,
    appointment_id BIGINT      NOT NULL REFERENCES appointment (id),
    checked_by_id  BIGINT      NOT NULL REFERENCES app_user (id),
    checked_at     TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_damage_check_appointment ON damage_check (appointment_id);

CREATE TABLE damage_finding (
    damage_check_id BIGINT           NOT NULL REFERENCES damage_check (id),
    position        INTEGER          NOT NULL,
    label           VARCHAR(40)      NOT NULL,
    confidence      DOUBLE PRECISION NOT NULL CHECK (confidence BETWEEN 0 AND 1),
    PRIMARY KEY (damage_check_id, position)
);

-- In its own table so that listing the checks never loads the image bytes.
CREATE TABLE damage_photo (
    damage_check_id BIGINT PRIMARY KEY REFERENCES damage_check (id),
    jpeg            BYTEA  NOT NULL
);
