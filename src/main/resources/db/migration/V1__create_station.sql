-- Written by hand on purpose: ddl-auto is "validate", so Hibernate only checks
-- that the entities match this schema and never changes it.
CREATE TABLE station (
    id       BIGSERIAL    PRIMARY KEY,
    name     VARCHAR(120) NOT NULL,
    city     VARCHAR(60)  NOT NULL,
    address  VARCHAR(255) NOT NULL,
    capacity INTEGER      NOT NULL CHECK (capacity > 0)
);

-- Stations are listed by province (81 provinces, hundreds of stations).
CREATE INDEX idx_station_city ON station (city);
