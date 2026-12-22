-- "user" is a reserved word in PostgreSQL, hence app_user.
CREATE TABLE app_user (
    id            BIGSERIAL    PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,  -- stored lower-case by the application
    password_hash VARCHAR(100) NOT NULL,         -- BCrypt hash, never the password itself
    full_name     VARCHAR(120) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('OWNER', 'STAFF', 'ADMIN')),
    station_id    BIGINT       REFERENCES station (id),  -- the station a STAFF member works at
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_staff_has_station CHECK (role <> 'STAFF' OR station_id IS NOT NULL)
);

-- One user owns many vehicles (one-to-many). The foreign key lives on the "many" side.
CREATE TABLE vehicle (
    id                     BIGSERIAL   PRIMARY KEY,
    owner_id               BIGINT      NOT NULL REFERENCES app_user (id),
    plate                  VARCHAR(16) NOT NULL UNIQUE,  -- normalized: upper-case, no spaces
    brand                  VARCHAR(60),
    model                  VARCHAR(60),
    model_year             INTEGER,
    inspection_expiry_date DATE        NOT NULL,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- PostgreSQL does not index foreign keys automatically; "my vehicles" queries filter by owner.
CREATE INDEX idx_vehicle_owner ON vehicle (owner_id);
CREATE INDEX idx_user_station ON app_user (station_id);
