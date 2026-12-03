-- Synthetic fixture for the isolated qaryati_k6 database.
BEGIN;

DO $$
BEGIN
    IF current_database() <> 'qaryati_k6' THEN
        RAISE EXCEPTION 'The k6 fixture requires the disposable qaryati_k6 database';
    END IF;
END
$$;

WITH accounts AS (
    SELECT '33333333-3333-4333-8333-333333333333'::uuid AS id,
           'K6 Admin' AS full_name, 'admin@example.test' AS email, 'ADMIN' AS role
    UNION ALL
    SELECT md5('qaryati-k6-editor-' || editor_number)::uuid,
           'K6 Editor ' || editor_number, 'editor' || editor_number || '@example.test', 'EDITOR'
    FROM generate_series(1, 12) AS editors(editor_number)
),
password AS (
    SELECT '{bcrypt}' || crypt('K6-Local-Only-2026!', gen_salt('bf', 10)) AS hash
)
INSERT INTO staff_users (id, created_by_admin_id, full_name, email, password_hash, role, password_set)
SELECT id, '33333333-3333-4333-8333-333333333333', full_name, email, hash, role, TRUE
FROM accounts CROSS JOIN password
ON CONFLICT (id) DO UPDATE SET password_set = EXCLUDED.password_set;

INSERT INTO sources (id, type, title, authority_type)
VALUES ('44444444-4444-4444-8444-444444444444', 'OTHER', 'Synthetic performance fixture', 'UNKNOWN')
ON CONFLICT (id) DO NOTHING;

INSERT INTO audit_logs (id, actor_user_id, actor_type, actor_role, action, outcome, entity_type,
                        entity_id, occurred_at, correlation_id)
SELECT md5('qaryati-k6-audit-' || n)::uuid,
       '33333333-3333-4333-8333-333333333333', 'STAFF_USER', 'ADMIN', 'STAFF_USER_UPDATED',
       'SUCCESS', 'STAFF_USER', md5('qaryati-k6-subject-' || n)::uuid,
       TIMESTAMPTZ '2026-01-01 00:00:00+00' + n * INTERVAL '1 second', 'qaryati-k6-' || n
FROM generate_series(1, 8000) AS log_rows(n)
ON CONFLICT (id) DO NOTHING;

COMMIT;
