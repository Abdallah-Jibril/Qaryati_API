ALTER TABLE visitor_suggestions
    ADD COLUMN visitor_details JSONB,
    ADD COLUMN wikidata_evidence JSONB,
    ADD CONSTRAINT visitor_suggestion_details_scope CHECK (
        (visitor_details IS NULL OR (type = 'NEW_VILLAGE' AND jsonb_typeof(visitor_details) = 'object'))
        AND (wikidata_evidence IS NULL OR (type = 'NEW_VILLAGE' AND jsonb_typeof(wikidata_evidence) = 'object'))
    );
