CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- =====================================================
-- 1. GOVERNORATES
-- =====================================================

CREATE TABLE governorates
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    arabic_name  VARCHAR(50) NOT NULL UNIQUE
        CHECK (BTRIM(arabic_name) <> ''),

    english_name VARCHAR(50) NOT NULL UNIQUE
        CHECK (BTRIM(english_name) <> ''),

    code VARCHAR(10) NOT NULL UNIQUE
        CHECK (
                (BTRIM(code) <> '')
                AND
                (code = UPPER(code))
              )
);

-- =====================================================
-- 2. VILLAGES
-- =====================================================

CREATE TABLE villages
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    governorate_id UUID NOT NULL REFERENCES governorates(id) ON DELETE RESTRICT,

    arabic_name VARCHAR(50) NOT NULL
        CHECK (BTRIM(arabic_name) <> ''),

    english_name VARCHAR(50) NOT NULL
        CHECK (BTRIM(english_name) <> ''),

    latitude NUMERIC(9, 6)
        CHECK (
                (latitude IS NULL)
                OR
                (latitude BETWEEN -90 AND 90)
              ),

    longitude NUMERIC(9, 6)
        CHECK (
                (longitude IS NULL)
                OR
                (longitude BETWEEN -180 AND 180)
              ),

    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'PUBLISHED', 'ARCHIVED')),

    name_origin TEXT,
    location_description TEXT,

    elevation_meters NUMERIC(8, 2)
        CHECK (
                (elevation_meters IS NULL)
                OR
                (elevation_meters BETWEEN -500 AND 10000)
              ),

    land_area_dunams NUMERIC(14, 2)
        CHECK (
                (land_area_dunams IS NULL)
                OR
                (land_area_dunams > 0)
              ),

    historical_overview TEXT,
    local_authority_name VARCHAR(50),

    local_authority_type  VARCHAR(30)
        CHECK (
                (local_authority_type IS NULL)
                OR
                (local_authority_type IN('VILLAGE_COUNCIL', 'MUNICIPALITY', 'JOINT_COUNCIL', 'OTHER'))
              ),

    CHECK ((latitude IS NULL) = (longitude IS NULL))
);

-- =====================================================
-- 3. VILLAGE NAMES
-- =====================================================

CREATE TABLE village_names
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    name VARCHAR(50) NOT NULL
        CHECK (BTRIM(name) <> ''),

    language VARCHAR(5) NOT NULL
        CHECK (language IN ('AR', 'EN')),

    type VARCHAR(30) NOT NULL
    CHECK (type IN ('ALTERNATIVE', 'HISTORICAL', 'FORMER', 'TRANSLITERATION')),

    from_year INTEGER,
    to_year INTEGER,
    note TEXT,

    UNIQUE (village_id, name, language, type),

    CHECK (
            (from_year IS NULL)
            OR
            (to_year IS NULL)
            OR
            (from_year <= to_year)
          )
);

-- =====================================================
-- 4. POPULATION RECORDS
-- =====================================================

CREATE TABLE population_records
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    conflict_case_id UUID,

    population_value BIGINT NOT NULL
        CHECK (population_value > 0),

    reference_year INTEGER NOT NULL
        CHECK (reference_year BETWEEN 1000 AND 2200),

    record_type VARCHAR(30) NOT NULL
        CHECK (record_type IN ('CENSUS', 'OFFICIAL_ESTIMATE',
                               'RESEARCH_ESTIMATE', 'OTHER')),

    notes TEXT
);

-- =====================================================
-- 5. HISTORICAL EVENTS
-- =====================================================

CREATE TABLE historical_events
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    title VARCHAR(100) NOT NULL
        CHECK (BTRIM(title) <> ''),

    description TEXT NOT NULL
        CHECK (BTRIM(description) <> ''),

    start_year INTEGER NOT NULL,
    end_year INTEGER,

    date_precision VARCHAR(30) NOT NULL
        CHECK (date_precision IN ('EXACT_YEAR', 'APPROXIMATE_YEAR',
                                  'YEAR_RANGE', 'UNKNOWN')),

    notes TEXT,

    CHECK (
            (end_year IS NULL)
            OR
            (start_year <= end_year)
          ),

    CHECK (
            (date_precision <> 'YEAR_RANGE')
            OR
            (end_year IS NOT NULL)
          )
);

-- =====================================================
-- 6. LANDMARKS
-- =====================================================

CREATE TABLE landmarks
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    arabic_name VARCHAR(70) NOT NULL
        CHECK (BTRIM(arabic_name) <> ''),

    english_name VARCHAR(70),

    type VARCHAR(40) NOT NULL
        CHECK (type IN ('ARCHAEOLOGICAL_SITE', 'HERITAGE_SITE',
                        'RELIGIOUS_SITE', 'TRADITIONAL_BUILDING',
                        'SPRING', 'VIEWPOINT',
                        'NATURAL_SITE', 'OTHER')),

    description TEXT NOT NULL
        CHECK (BTRIM(description) <> ''),

    latitude NUMERIC(9, 6)
        CHECK (
                (latitude IS NULL)
                OR
                (latitude BETWEEN -90 AND 90)
              ),

    longitude NUMERIC(9, 6)
        CHECK (
                (longitude IS NULL)
                OR
                (longitude BETWEEN -180 AND 180)
              ),

    established_year INTEGER,
    notes TEXT,

    CHECK ((latitude IS NULL) = (longitude IS NULL))
);

-- =====================================================
-- 7. HERITAGE ITEMS
-- =====================================================

CREATE TABLE heritage_items
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    arabic_name VARCHAR(70) NOT NULL
        CHECK (BTRIM(arabic_name) <> ''),

    english_name VARCHAR(70),

    type VARCHAR(50) NOT NULL
        CHECK (type IN ('TRADITIONAL_CRAFT', 'TRADITIONAL_FOOD',
                        'TRADITIONAL_CLOTHING', 'AGRICULTURAL_PRACTICE',
                        'CUSTOM_OR_TRADITION', 'ORAL_HERITAGE',
                        'FESTIVAL_OR_CELEBRATION', 'OTHER')),

    description TEXT NOT NULL
        CHECK (BTRIM(description) <> ''),

    historical_period VARCHAR(150),
    notes TEXT
);

-- =====================================================
-- 8. ECONOMIC ACTIVITIES
-- =====================================================

CREATE TABLE economic_activities
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    arabic_name VARCHAR(100) NOT NULL
        CHECK (BTRIM(arabic_name) <> ''),

    english_name VARCHAR(100),

    type VARCHAR(30) NOT NULL
        CHECK (type IN ('AGRICULTURE', 'LIVESTOCK', 'CRAFT',
                        'INDUSTRY', 'TRADE', 'SERVICES',
                        'TOURISM', 'OTHER')),

    description TEXT NOT NULL
        CHECK (BTRIM(description) <> ''),

    notes TEXT
);

-- =====================================================
-- 9. PUBLIC FACILITIES
-- =====================================================

CREATE TABLE public_facilities
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE CASCADE,

    arabic_name VARCHAR(70) NOT NULL
        CHECK (BTRIM(arabic_name) <> ''),

    english_name VARCHAR(70),

    type VARCHAR(40) NOT NULL
        CHECK (type IN ('SCHOOL', 'KINDERGARTEN', 'CLINIC',
                        'HOSPITAL', 'MOSQUE', 'CHURCH',
                        'MUNICIPALITY', 'VILLAGE_COUNCIL',
                        'COMMUNITY_CENTER', 'OTHER')),

    description TEXT,
    established_year INTEGER,
    notes TEXT
);

-- =====================================================
-- 10. STAFF USERS
-- =====================================================

CREATE TABLE staff_users
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    created_by_admin_id UUID NOT NULL REFERENCES staff_users(id)
        ON DELETE RESTRICT DEFERRABLE INITIALLY DEFERRED,

    full_name VARCHAR(70) NOT NULL
        CHECK (BTRIM(full_name) <> ''),

    email VARCHAR(100) NOT NULL UNIQUE
        CHECK (email = LOWER(BTRIM(email))),

    password_hash VARCHAR(255) NOT NULL,

    role VARCHAR(20) NOT NULL
        CHECK (role IN ('EDITOR', 'REVISOR', 'ADMIN')),

    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (account_status IN ('ACTIVE', 'SUSPENDED', 'DISABLED')),

    account_locked BOOLEAN NOT NULL DEFAULT FALSE,

    failed_login_attempts INTEGER NOT NULL DEFAULT 0
        CHECK (failed_login_attempts BETWEEN 0 AND 5),

    rejected_submission_count INTEGER NOT NULL DEFAULT 0
        CHECK (rejected_submission_count >= 0),

    token_version BIGINT NOT NULL DEFAULT 0
        CHECK (token_version >= 0),

    locked_at TIMESTAMPTZ,
    password_changed_at TIMESTAMPTZ,
    last_login_at TIMESTAMPTZ,

    CHECK (
            (account_locked = TRUE AND locked_at IS NOT NULL)
            OR
            (account_locked = FALSE AND locked_at IS NULL)
          )
);

-- =====================================================
-- 11. PASSWORD RESET CODES
-- =====================================================

CREATE TABLE password_reset_codes
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    user_id UUID NOT NULL REFERENCES staff_users(id) ON DELETE CASCADE,

    code_hash VARCHAR(255) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'USED', 'EXPIRED', 'REVOKED')),

    expires_at TIMESTAMPTZ NOT NULL,

    failed_verification_attempts INTEGER NOT NULL DEFAULT 0
        CHECK (failed_verification_attempts >= 0),

    used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,

    CHECK (
            (expires_at > created_at)
            AND
            (expires_at <= created_at + INTERVAL '20 minutes')
          ),

    CHECK (
           (status = 'ACTIVE'
            AND used_at IS NULL
            AND revoked_at IS NULL)

        OR
           (status = 'EXPIRED'
            AND used_at IS NULL
            AND revoked_at IS NULL)

        OR
           (status = 'USED'
            AND used_at IS NOT NULL
            AND revoked_at IS NULL)

        OR
           (status = 'REVOKED'
            AND revoked_at IS NOT NULL
            AND used_at IS NULL)
    )
);

CREATE UNIQUE INDEX uq_password_reset_codes_active_user
    ON password_reset_codes(user_id)
    WHERE status = 'ACTIVE';

-- =====================================================
-- 12. SOURCES
-- =====================================================

CREATE TABLE sources
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    type VARCHAR(30) NOT NULL
        CHECK (type IN ('BOOK', 'OFFICIAL_REPORT', 'RESEARCH_PAPER',
                        'ARCHIVE', 'WEBSITE', 'NEWS_ARTICLE',
                        'ORAL_HISTORY', 'OTHER')),

    title VARCHAR(100) NOT NULL
        CHECK (BTRIM(title) <> ''),

    authority_type VARCHAR(30) NOT NULL
        CHECK (authority_type IN ('OFFICIAL', 'ACADEMIC', 'LOCAL_INSTITUTION',
                                  'NEWS', 'COMMUNITY', 'PERSONAL', 'UNKNOWN')),

    author VARCHAR(100),
    publisher VARCHAR(100),

    publication_year  INTEGER
        CHECK (
                (publication_year IS NULL)
                OR
                (publication_year BETWEEN 1000 AND 2200)
              ),

    url VARCHAR(2048),
    notes TEXT
);

-- =====================================================
-- 13. VISITOR SUGGESTIONS
-- =====================================================

CREATE TABLE visitor_suggestions
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    governorate_id UUID REFERENCES governorates(id) ON DELETE RESTRICT,

    village_id UUID REFERENCES villages(id) ON DELETE RESTRICT,

    type VARCHAR(20) NOT NULL
        CHECK (type IN ('NEW_VILLAGE', 'CORRECTION')),

    status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED'
        CHECK (status IN ('SUBMITTED', 'ACCEPTED', 'REJECTED')),

    source_type VARCHAR(20) NOT NULL
        CHECK (source_type IN ('URL', 'BOOK', 'DOCUMENT', 'OTHER')),

    source_value TEXT NOT NULL
        CHECK (BTRIM(source_value) <> ''),

    source_title VARCHAR(100),
    suggested_arabic_name VARCHAR(100),
    suggested_english_name VARCHAR(100),
    location_description TEXT,

    latitude NUMERIC(9, 6)
        CHECK (
                (latitude IS NULL)
                OR
                (latitude BETWEEN -90 AND 90)
              ),

    longitude NUMERIC(9, 6)
        CHECK (
                (longitude IS NULL)
                OR
                (longitude BETWEEN -180 AND 180)
              ),

    field_name VARCHAR(60),
    proposed_value TEXT,
    explanation TEXT,
    rejection_reason TEXT,

    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMPTZ,

    CHECK ((latitude IS NULL) = (longitude IS NULL)),

    CHECK (
            (type <> 'NEW_VILLAGE')
            OR
            (
                governorate_id IS NOT NULL
                AND suggested_arabic_name IS NOT NULL
                AND BTRIM(suggested_arabic_name) <> ''
                AND suggested_english_name IS NOT NULL
                AND BTRIM(suggested_english_name) <> ''
                AND village_id IS NULL
                AND field_name IS NULL
                AND proposed_value IS NULL
            )
          ),

    CHECK (
            (type <> 'CORRECTION')
            OR
            (
                village_id IS NOT NULL
                AND field_name IS NOT NULL
                AND proposed_value IS NOT NULL
                AND BTRIM(proposed_value) <> ''
                AND governorate_id IS NULL
                AND suggested_arabic_name IS NULL
                AND suggested_english_name IS NULL
            )
          ),

    CHECK (
            (status <> 'REJECTED')
            OR
            (rejection_reason IS NOT NULL)
          ),

    CHECK (
            (status = 'SUBMITTED')
            OR
            (reviewed_at IS NOT NULL)
          )
);

-- =====================================================
-- 14. VILLAGE CONTENT REQUESTS
-- =====================================================

CREATE TABLE village_content_requests
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE RESTRICT,

    origin_suggestion_id UUID REFERENCES visitor_suggestions(id) ON DELETE SET NULL,

    created_by_staff_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    assigned_editor_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    type VARCHAR(30) NOT NULL
        CHECK (type IN ('NEW_VILLAGE', 'UPDATE_VILLAGE')),

    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'REJECTED',
                          'APPROVED', 'WITHDRAWN', 'CLOSED')),

    current_review_cycle INTEGER NOT NULL DEFAULT 0
        CHECK (current_review_cycle >= 0),

    title VARCHAR(100) NOT NULL CHECK (BTRIM(title) <> ''),

    submitted_at TIMESTAMPTZ,
    approved_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ,

    CHECK (
            (status NOT IN ('PENDING_REVIEW', 'REJECTED', 'APPROVED'))
            OR
            (submitted_at IS NOT NULL)
          ),

    CHECK (
            (status <> 'APPROVED')
            OR
            (approved_at IS NOT NULL)
        ),

    CHECK (
            (status <> 'CLOSED')
            OR
            (closed_at IS NOT NULL)
          )
);

CREATE UNIQUE INDEX uq_content_requests_origin_suggestion
    ON village_content_requests(origin_suggestion_id)
    WHERE origin_suggestion_id IS NOT NULL;

-- =====================================================
-- 15. CONTENT CHANGES
-- =====================================================

CREATE TABLE content_changes
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    request_id UUID NOT NULL REFERENCES village_content_requests(id) ON DELETE CASCADE,

    operation VARCHAR(10) NOT NULL
        CHECK (operation IN ('ADD', 'UPDATE', 'DELETE')),

    target_type VARCHAR(40) NOT NULL
        CHECK (target_type IN ('VILLAGE', 'VILLAGE_NAME', 'POPULATION_RECORD',
                               'HISTORICAL_EVENT', 'LANDMARK', 'HERITAGE_ITEM',
                               'ECONOMIC_ACTIVITY', 'PUBLIC_FACILITY')),

    target_record_id UUID,
    field_name VARCHAR(60),

    old_value JSONB,
    new_value JSONB,

    change_reason TEXT NOT NULL
        CHECK (BTRIM(change_reason) <> ''),

    conflict_key VARCHAR(500) NOT NULL
        CHECK (BTRIM(conflict_key) <> ''),

    applied_at TIMESTAMPTZ,

    CHECK (
               (operation = 'ADD'
                AND new_value IS NOT NULL)

            OR (operation = 'UPDATE'
                AND old_value IS NOT NULL
                AND new_value IS NOT NULL)

            OR (operation = 'DELETE'
                AND old_value IS NOT NULL)
          ),

    CHECK (
            (operation = 'ADD')
            OR
            (target_record_id IS NOT NULL)
          )
);

-- =====================================================
-- 16. SOURCE CITATIONS
-- =====================================================

CREATE TABLE source_citations
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    source_id UUID NOT NULL REFERENCES sources(id) ON DELETE RESTRICT,

    content_change_id UUID NOT NULL
        REFERENCES content_changes(id) ON DELETE CASCADE,

    assessed_by UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    page_number VARCHAR(50),
    section_name VARCHAR(200),

    reference_note TEXT NOT NULL
        CHECK (BTRIM(reference_note) <> ''),

    evidence_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (evidence_status IN ('PENDING', 'ACCEPTED', 'REJECTED')),

    assessment_note TEXT,
    assessed_at TIMESTAMPTZ,

    CHECK (
            (evidence_status = 'PENDING'
            AND assessed_by IS NULL
            AND assessed_at IS NULL)

            OR

            (evidence_status IN ('ACCEPTED', 'REJECTED')
            AND assessed_by IS NOT NULL
            AND assessed_at IS NOT NULL)
          )
);

CREATE UNIQUE INDEX uq_source_citations_reference
    ON source_citations
        (
         source_id,
         content_change_id,
         COALESCE(page_number, ''),
         COALESCE(section_name, '')
        );

-- =====================================================
-- 17. REVIEW CYCLES
-- =====================================================

CREATE TABLE review_cycles
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    request_id UUID NOT NULL REFERENCES village_content_requests(id) ON DELETE CASCADE,

    reviewer_id UUID NOT NULL REFERENCES staff_users(id) ON DELETE RESTRICT,

    cycle_number INTEGER NOT NULL
        CHECK (cycle_number > 0),

    status VARCHAR(20) NOT NULL DEFAULT 'IN_REVIEW'
        CHECK (status IN ('IN_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN')),

    submitted_at TIMESTAMPTZ NOT NULL,

    decision VARCHAR(20)
        CHECK (
                (decision IS NULL)
                OR
                (decision IN ('APPROVED', 'REJECTED'))
              ),

    decision_reason TEXT,
    decided_at TIMESTAMPTZ,

    content_snapshot JSONB NOT NULL,
    source_snapshot JSONB NOT NULL,

    snapshot_hash VARCHAR(128) NOT NULL
        CHECK (BTRIM(snapshot_hash) <> ''),

    withdrawn_at TIMESTAMPTZ,

    UNIQUE (request_id, cycle_number),

    CHECK (
            (status = 'IN_REVIEW'
            AND decision IS NULL
            AND decided_at IS NULL
            AND withdrawn_at IS NULL)

            OR (status = 'APPROVED'
            AND decision = 'APPROVED'
            AND decided_at IS NOT NULL
            AND withdrawn_at IS NULL)

            OR (status = 'REJECTED'
            AND decision = 'REJECTED'
            AND decision_reason IS NOT NULL
            AND BTRIM(decision_reason) <> ''
            AND decided_at IS NOT NULL
            AND withdrawn_at IS NULL)

            OR (status = 'WITHDRAWN'
            AND decision IS NULL
            AND decided_at IS NULL
            AND withdrawn_at IS NOT NULL)
          )
);

-- =====================================================
-- 18. CONFLICT CASES
-- =====================================================

CREATE TABLE conflict_cases
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE RESTRICT,

    resolved_by UUID REFERENCES staff_users(id) ON DELETE RESTRICT,

    conflict_key VARCHAR(500) NOT NULL
        CHECK (BTRIM(conflict_key) <> ''),

    status VARCHAR(30) NOT NULL DEFAULT 'POTENTIAL'
        CHECK (status IN ('POTENTIAL', 'CONFIRMED', 'RESOLVED', 'NOT_A_CONFLICT')),

    resolution_type VARCHAR(40)
        CHECK (
                (resolution_type IS NULL)
                OR
                (resolution_type IN ('PREFER_STRONGER_EVIDENCE',
                                     'KEEP_BOTH_SOURCED_VALUES',
                                     'NOT_A_CONFLICT'))
              ),

    resolution_reason TEXT,
    detected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMPTZ,

    CHECK (
            (status IN ('POTENTIAL', 'CONFIRMED')
            AND resolved_by IS NULL
            AND resolution_type IS NULL
            AND resolved_at IS NULL)

            OR (status = 'RESOLVED'
            AND resolved_by IS NOT NULL
            AND resolution_type IS NOT NULL
            AND resolution_type <> 'NOT_A_CONFLICT'
            AND resolved_at IS NOT NULL)

            OR (status = 'NOT_A_CONFLICT'
            AND resolved_by IS NOT NULL
            AND resolution_type = 'NOT_A_CONFLICT'
            AND resolved_at IS NOT NULL)
          )
);

CREATE TABLE conflict_case_changes
(
    conflict_case_id  UUID NOT NULL
        REFERENCES conflict_cases(id) ON DELETE CASCADE,

    content_change_id UUID NOT NULL
        REFERENCES content_changes(id) ON DELETE CASCADE,

    PRIMARY KEY (conflict_case_id, content_change_id)
);


ALTER TABLE population_records
    ADD FOREIGN KEY (conflict_case_id)
        REFERENCES conflict_cases(id)
        ON DELETE SET NULL;

-- =====================================================
-- 19. SYSTEM ALERTS
-- =====================================================

CREATE TABLE system_alerts
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    target_user_id UUID NOT NULL REFERENCES staff_users(id) ON DELETE RESTRICT,

    triggering_request_id UUID REFERENCES village_content_requests(id) ON DELETE SET NULL,

    reviewed_by_admin_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    type VARCHAR(40) NOT NULL
        CHECK (type IN ('ACCOUNT_LOCKED', 'EDITOR_REJECTION_THRESHOLD')),

    status VARCHAR(20) NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN', 'UNDER_REVIEW', 'CLOSED')),

    severity VARCHAR(10) NOT NULL
        CHECK (severity IN ('MEDIUM', 'HIGH')),

    trigger_count INTEGER NOT NULL
        CHECK (trigger_count > 0),

    resolution_action VARCHAR(40)
        CHECK (
                (resolution_action IS NULL)
                OR
                (resolution_action IN ('NO_ACTION', 'PASSWORD_RESET_COMPLETED', 'ACCOUNT_UNLOCKED',
                                       'WARNING_ISSUED', 'ACCOUNT_SUSPENDED'))
              ),

    resolution_note TEXT,
    reviewed_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ,

    CHECK (
            (status = 'OPEN')
            OR
            ((reviewed_by_admin_id IS NOT NULL) AND (reviewed_at IS NOT NULL))
        ),

    CHECK (
            (status <> 'CLOSED')
            OR
            ((closed_at IS NOT NULL) AND (resolution_action IS NOT NULL))
          )
);

-- =====================================================
-- 20. AUDIT LOGS
-- =====================================================

CREATE TABLE audit_logs
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    actor_user_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    subject_user_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    village_id UUID REFERENCES villages(id) ON DELETE SET NULL,

    request_id UUID REFERENCES village_content_requests(id) ON DELETE SET NULL,

    suggestion_id UUID REFERENCES visitor_suggestions(id) ON DELETE SET NULL,

    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    actor_type VARCHAR(30) NOT NULL
        CHECK (actor_type IN ('STAFF_USER', 'ANONYMOUS_VISITOR', 'SYSTEM')),

    actor_role VARCHAR(20)
        CHECK (
                (actor_role IS NULL)
                OR
                (actor_role IN ('EDITOR', 'REVISOR', 'ADMIN'))
              ),

    action VARCHAR(60) NOT NULL
        CHECK (action IN ('STAFF_LOGIN_SUCCEEDED', 'STAFF_LOGIN_FAILED', 'PASSWORD_RESET_REQUESTED',
                          'PASSWORD_RESET_COMPLETED', 'STAFF_USER_CREATED', 'STAFF_USER_UPDATED',
                          'STAFF_ROLE_CHANGED', 'STAFF_STATUS_CHANGED', 'STAFF_ACCOUNT_UNLOCKED',
                          'SUGGESTION_SUBMITTED', 'SUGGESTION_ACCEPTED', 'SUGGESTION_REJECTED',
                          'CONTENT_REQUEST_CREATED', 'CONTENT_REQUEST_ASSIGNED', 'CONTENT_REQUEST_UPDATED',
                          'CONTENT_REQUEST_SUBMITTED', 'CONTENT_REQUEST_WITHDRAWN', 'CONTENT_REQUEST_APPROVED',
                          'CONTENT_REQUEST_REJECTED', 'REVIEW_STARTED', 'REVIEW_APPROVED',
                          'REVIEW_REJECTED', 'CONFLICT_DETECTED', 'CONFLICT_RESOLVED',
                          'VILLAGE_ARCHIVED', 'VILLAGE_RESTORED', 'SYSTEM_ALERT_REVIEWED',
                          'SYSTEM_ALERT_CLOSED')),

    outcome VARCHAR(10) NOT NULL
        CHECK (outcome IN ('SUCCESS', 'FAILURE', 'DENIED')),

    entity_type VARCHAR(40) NOT NULL
        CHECK (entity_type IN ('VILLAGE', 'VILLAGE_NAME', 'GOVERNORATE', 'POPULATION_RECORD',
                               'HISTORICAL_EVENT', 'LANDMARK', 'HERITAGE_ITEM', 'ECONOMIC_ACTIVITY',
                               'PUBLIC_FACILITY', 'SOURCE', 'SOURCE_CITATION', 'VISITOR_SUGGESTION',
                               'VILLAGE_CONTENT_REQUEST', 'CONTENT_CHANGE', 'REVIEW_CYCLE', 'CONFLICT_CASE',
                               'STAFF_USER', 'PASSWORD_RESET_CODE', 'SYSTEM_ALERT', 'AUDIT_LOG')),

    entity_id UUID,
    before_data JSONB,
    after_data JSONB,
    metadata JSONB,

    correlation_id VARCHAR(100) NOT NULL
        CHECK (BTRIM(correlation_id) <> ''),

    CHECK (
            (actor_type <> 'STAFF_USER')
            OR
            (actor_user_id IS NOT NULL)
          ),

    CHECK (
            (actor_type = 'STAFF_USER')
            OR
            (actor_user_id IS NULL)
          )
);

-- =====================================================
-- INDEXES
-- =====================================================

CREATE INDEX ix_villages_governorate_status
    ON villages(governorate_id, status);

CREATE INDEX ix_villages_arabic_name
    ON villages(LOWER(arabic_name));

CREATE INDEX ix_villages_english_name
    ON villages(LOWER(english_name));

CREATE INDEX ix_village_names_village
    ON village_names(village_id);

CREATE INDEX ix_population_records_village_year
    ON population_records(village_id, reference_year DESC);

CREATE INDEX ix_population_records_conflict
    ON population_records(conflict_case_id)
    WHERE conflict_case_id IS NOT NULL;

CREATE INDEX ix_historical_events_village_year
    ON historical_events(village_id, start_year);

CREATE INDEX ix_landmarks_village_type
    ON landmarks(village_id, type);

CREATE INDEX ix_heritage_items_village_type
    ON heritage_items(village_id, type);

CREATE INDEX ix_economic_activities_village_type
    ON economic_activities(village_id, type);

CREATE INDEX ix_public_facilities_village_type
    ON public_facilities(village_id, type);

CREATE INDEX ix_sources_type_authority
    ON sources(type, authority_type);

CREATE INDEX ix_source_citations_change
    ON source_citations(content_change_id);

CREATE INDEX ix_visitor_suggestions_queue
    ON visitor_suggestions(type, status, submitted_at);

CREATE INDEX ix_content_requests_editor_status
    ON village_content_requests (assigned_editor_id, status, updated_at DESC);

CREATE INDEX ix_content_requests_village
    ON village_content_requests(village_id, status);

CREATE INDEX ix_content_changes_request
    ON content_changes(request_id);

CREATE INDEX ix_content_changes_conflict_key
    ON content_changes(conflict_key);

CREATE INDEX ix_review_cycles_reviewer_status
    ON review_cycles(reviewer_id, status, submitted_at);

CREATE INDEX ix_conflict_cases_village_status
    ON conflict_cases(village_id, status);

CREATE INDEX ix_conflict_case_changes_change
    ON conflict_case_changes(content_change_id);

CREATE INDEX ix_staff_users_role_status
    ON staff_users(role, account_status);

CREATE INDEX ix_password_reset_codes_user
    ON password_reset_codes(user_id, created_at DESC);

CREATE INDEX ix_system_alerts_admin_queue
    ON system_alerts(status, severity, created_at);

CREATE INDEX ix_audit_logs_occurred
    ON audit_logs(occurred_at DESC);

CREATE INDEX ix_audit_logs_actor
    ON audit_logs(actor_user_id, occurred_at DESC);

CREATE INDEX ix_audit_logs_village
    ON audit_logs(village_id, occurred_at DESC);

CREATE INDEX ix_audit_logs_request
    ON audit_logs(request_id, occurred_at DESC);

CREATE INDEX ix_audit_logs_suggestion
    ON audit_logs(suggestion_id, occurred_at DESC);

CREATE INDEX ix_audit_logs_entity
    ON audit_logs(entity_type, entity_id, occurred_at DESC);

CREATE INDEX ix_audit_logs_action_outcome
    ON audit_logs(action, outcome, occurred_at DESC);

CREATE INDEX ix_audit_logs_correlation
    ON audit_logs(correlation_id);
