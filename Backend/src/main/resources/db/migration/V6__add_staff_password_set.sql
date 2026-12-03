-- Existing staff accounts already have a password.
ALTER TABLE staff_users
    ADD COLUMN password_set BOOLEAN NOT NULL DEFAULT TRUE;

-- New accounts must set their own password before signing in.
ALTER TABLE staff_users
    ALTER COLUMN password_set SET DEFAULT FALSE;