-- Fixes for the race reproduced in BookingConcurrencyTest.

-- 1) Optimistic locking: Hibernate adds "AND version = ?" to every UPDATE of a slot. If another
--    transaction changed the row first, 0 rows match and the losing transaction is rolled back.
ALTER TABLE slot ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- 2) Last line of defence in the database itself, whatever the application code does.
ALTER TABLE slot ADD CONSTRAINT chk_slot_not_overbooked CHECK (booked_count <= capacity);

-- 3) A vehicle may hold only one active booking. The service checks this too, but two parallel
--    requests (a double click) can both pass that check; this partial unique index cannot be fooled.
CREATE UNIQUE INDEX uq_appointment_one_active_per_vehicle ON appointment (vehicle_id) WHERE status = 'BOOKED';
