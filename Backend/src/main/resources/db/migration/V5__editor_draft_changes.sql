-- 1. Track the version of each content request.
ALTER TABLE village_content_requests
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0
        CHECK (version >= 0);


-- 2. Allow only one draft per editor for the same village.
CREATE UNIQUE INDEX uq_content_requests_editor_village_draft
    ON village_content_requests (assigned_editor_id, village_id)
    WHERE status = 'DRAFT'
      AND assigned_editor_id IS NOT NULL;


-- 3. Prevent duplicate unapplied updates to the same field.
CREATE UNIQUE INDEX uq_content_changes_unapplied_field
    ON content_changes (request_id, target_type, target_record_id, field_name)
    WHERE operation = 'UPDATE'
      AND applied_at IS NULL
      AND field_name IS NOT NULL;


-- 4. Allow a citation without a reference note while drafting.
ALTER TABLE source_citations
    ALTER COLUMN reference_note DROP NOT NULL;


-- 5. Allow a content change without a reason while drafting.
ALTER TABLE content_changes
    ALTER COLUMN change_reason DROP NOT NULL;