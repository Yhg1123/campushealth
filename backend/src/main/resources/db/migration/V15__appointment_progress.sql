-- Existing records have no reliable transition timestamps. Keep those values NULL.
ALTER TABLE appointments
    ADD COLUMN confirmed_at TIMESTAMP NULL,
    ADD COLUMN cancelled_at TIMESTAMP NULL,
    ADD COLUMN completed_at TIMESTAMP NULL;
