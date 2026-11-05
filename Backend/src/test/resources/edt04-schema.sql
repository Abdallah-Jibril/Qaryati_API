-- Final EDT-04 test schema fixture. Used only by an ephemeral PostgreSQL container, with Flyway disabled.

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

CREATE TABLE village_content_requests
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    village_id UUID NOT NULL REFERENCES villages(id) ON DELETE RESTRICT,

    origin_suggestion_id UUID,

    created_by_staff_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    assigned_editor_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    type VARCHAR(30) NOT NULL
        CHECK (type IN ('NEW_VILLAGE', 'UPDATE_VILLAGE')),

    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'REJECTED',
                          'APPROVED', 'WITHDRAWN', 'CLOSED')),

    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0), current_review_cycle INTEGER NOT NULL DEFAULT 0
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

    change_reason TEXT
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

    reference_note TEXT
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

CREATE TABLE audit_logs
(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    actor_user_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    subject_user_id UUID REFERENCES staff_users(id) ON DELETE SET NULL,

    village_id UUID REFERENCES villages(id) ON DELETE SET NULL,

    request_id UUID REFERENCES village_content_requests(id) ON DELETE SET NULL,

    suggestion_id UUID,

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

CREATE UNIQUE INDEX uq_content_requests_editor_village_draft
    ON village_content_requests (assigned_editor_id, village_id)
    WHERE status = 'DRAFT'
      AND assigned_editor_id IS NOT NULL;

CREATE UNIQUE INDEX uq_content_changes_unapplied_field
    ON content_changes (request_id, target_type, target_record_id, field_name)
    WHERE operation = 'UPDATE'
      AND applied_at IS NULL
      AND field_name IS NOT NULL;

CREATE UNIQUE INDEX uq_source_citations_reference
    ON source_citations
        (
         source_id,
         content_change_id,
         COALESCE(page_number, ''),
         COALESCE(section_name, '')
        );