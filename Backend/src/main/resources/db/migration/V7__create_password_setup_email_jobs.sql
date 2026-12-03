CREATE TABLE password_setup_email_jobs
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    password_reset_code_id UUID NOT NULL UNIQUE
        REFERENCES password_reset_codes(id) ON DELETE CASCADE,

    encrypted_code BYTEA,
    encryption_nonce BYTEA,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED', 'CANCELLED')),

    attempt_count INTEGER NOT NULL DEFAULT 0
        CHECK (attempt_count BETWEEN 0 AND 4),

    first_attempt_at TIMESTAMPTZ,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    lease_until TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,

    CHECK (
        (encrypted_code IS NULL AND encryption_nonce IS NULL)
            OR
        (encrypted_code IS NOT NULL AND encryption_nonce IS NOT NULL)
        )
);

CREATE INDEX ix_password_setup_email_jobs_pending
    ON password_setup_email_jobs (next_attempt_at)
    WHERE status = 'PENDING';