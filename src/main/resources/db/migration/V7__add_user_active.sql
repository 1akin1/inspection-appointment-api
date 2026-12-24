-- Staff who recorded results cannot be deleted (the results refer to them), but must lose access.
ALTER TABLE app_user ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
