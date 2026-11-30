CREATE TABLE audit_log_saved_views
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    owner_revisor_id UUID NOT NULL
        REFERENCES staff_users(id) ON DELETE CASCADE,

    name VARCHAR(100) NOT NULL
        CHECK (BTRIM(name) <> ''),

    action VARCHAR(60)
        CHECK (action IS NULL OR action ~ '^[A-Z][A-Z0-9_]{0,59}$'),

    village_id UUID,
    from_timestamp TIMESTAMPTZ,
    to_timestamp TIMESTAMPTZ,

    CHECK (from_timestamp IS NULL OR to_timestamp IS NULL OR from_timestamp <= to_timestamp)
);

CREATE UNIQUE INDEX uq_audit_log_saved_views_owner_name
    ON audit_log_saved_views(owner_revisor_id, LOWER(name));

CREATE INDEX ix_audit_log_saved_views_owner_name
    ON audit_log_saved_views(owner_revisor_id, name, id);
