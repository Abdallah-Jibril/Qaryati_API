# EDT-06 — Submit Changes for Review

## API contract

`POST /api/v1/editor/drafts/{draftId}/submit` requires an authenticated `EDITOR` JWT and `Content-Type: application/json`.

Request: `{"expectedVersion":3,"revisorId":"11111111-1111-1111-1111-111111111111"}`. Both fields are mandatory; the version is non-negative and the Revisor must have an active, unlocked account. The response is `200 OK` with `submissionId` (the existing content request ID), `status: "PENDING_REVIEW"`, incremented `version`, and `submittedAt`.

Errors use `QaryatiProblem`: `400` for malformed requests or incomplete proposals, `401` for missing/invalid JWT, `403` for another role, `404` for missing or unowned drafts, and `409` for already submitted, other workflow states, or stale versions. `X-Correlation-ID` is accepted and returned through the shared filter.

## Apidog checks

1. Authenticate as `EDITOR` and save a draft through EDT-04. Record `requestId` and `version`.
2. Follow `_links.revisors` to select an active, unlocked Revisor ID. Send the POST above with that version and ID. Confirm `200`, unchanged request ID, `PENDING_REVIEW`, version increased by one, and `submittedAt` present.
3. Repeat the POST; expect `409`. Try editing the submitted draft through EDT-04; expect `409`.
4. Try an empty draft and an incomplete child `ADD`; expect `400` with `fieldErrors`.
5. Try an unrelated Editor, another staff role, and no token; expect `404`, `403`, and `401`, respectively.
6. Try a stale, negative, or missing `expectedVersion`; expect `409`, `400`, or `400`.

## Read-only verification queries

Replace the UUID literal locally. These queries do not mutate data.

```sql
SELECT id, village_id, assigned_editor_id, type, status, version,
       submitted_at, current_review_cycle
FROM village_content_requests WHERE id = '<request-uuid>';

SELECT id, operation, target_type, target_record_id, field_name,
       old_value, new_value, applied_at
FROM content_changes WHERE request_id = '<request-uuid>' ORDER BY created_at, id;

SELECT sc.id, sc.source_id, sc.content_change_id, sc.reference_note
FROM source_citations sc JOIN content_changes cc ON cc.id = sc.content_change_id
WHERE cc.request_id = '<request-uuid>' ORDER BY sc.created_at, sc.id;

SELECT id, action, actor_user_id, actor_role, request_id, correlation_id,
       before_data->>'status' AS before_status,
       after_data->>'status' AS after_status
FROM audit_logs WHERE request_id = '<request-uuid>' AND action = 'CONTENT_REQUEST_SUBMITTED';

SELECT id, reviewer_id, cycle_number, status, submitted_at, snapshot_hash
FROM review_cycles WHERE request_id = '<request-uuid>';
```

## Implemented rules

Only an owned `UPDATE_VILLAGE` request in `DRAFT` can be submitted through this route. The persisted proposal must contain at least one change and a valid supporting citation for every individual change. The submission validator checks value rules already used by EDT-04, mandatory child `ADD` fields reflected by the existing database schema, coordinate pairing, target ownership/existence, and the existence of attached sources. The transaction updates status, `submitted_at`, `current_review_cycle`, and version; creates an immutable `IN_REVIEW` ReviewCycle with frozen content/source snapshots and SHA-256 hash; and writes `CONTENT_REQUEST_SUBMITTED`. It does not publish content or set `applied_at`.

## Unresolved business rules

The approved detailed Editor PDF is not in this repository. The team must define which changes require citations, whether `reference_note` or `change_reason` becomes mandatory at submission, whether an unchanged proposed value is accepted, and how baseline conflicts with newly published changes are handled. Every individual change requires a valid supporting citation. Existing citations are checked; the database foreign key also protects source existence.

## Eligible Revisor endpoint

`GET /api/v1/editor/revisors` requires an authenticated `EDITOR` JWT and returns eligible active, unlocked Revisors with IDs and names. It returns `401` for missing authentication and `403` for another role. The submitted `revisorId` is checked again under a database lock.

## Revisor and HATEOAS integration

The Editor selects an eligible Revisor during submission. The same transaction creates review cycle 1 and makes it visible in that Revisor's Review Queue and Citation Assessment queue. Review decisions remain Revisor responsibilities. No schema change is required.

`DraftHypermediaAssembler` adds `submit` for an owned, current, published-village draft with at least one change and a supporting citation for every change. The link uses `POST /api/v1/editor/drafts/{draftId}/submit`; send the current `expectedVersion` and selected `revisorId` in its JSON body. The service rechecks all requirements. Review, withdrawal, and resubmission links are not advertised.
