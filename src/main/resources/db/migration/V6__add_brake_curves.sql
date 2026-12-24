-- The force over time of a brake test, for graphs. Null for tests made before this migration.
-- Arrays, not a row per point: a curve is always read and written as a whole.
ALTER TABLE brake_test
    ADD COLUMN curve_step_ms INTEGER,
    ADD COLUMN left_curve_n  DOUBLE PRECISION[],
    ADD COLUMN right_curve_n DOUBLE PRECISION[];
