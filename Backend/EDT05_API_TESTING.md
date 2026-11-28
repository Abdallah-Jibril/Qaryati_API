# EDT-05 â€” Delete Draft

## Contract

`DELETE /api/v1/editor/drafts/{requestId}?expectedVersion={version}` requires an EDITOR Bearer token. A successful request returns `204 No Content` with an empty body. `requestId` must be a UUID; `expectedVersion` must be a nonnegative integer.

Only the assigned Editor who created the request may delete a never-submitted `UPDATE_VILLAGE` request in `DRAFT`, with `current_review_cycle = 0` and no `review_cycles` rows. `PENDING_REVIEW`, `APPROVED`, `CLOSED`, `REJECTED`, and `WITHDRAWN` are rejected. Applied changes are rejected. Deletion cascades through `content_changes` and `source_citations`; it does not delete `sources`, villages, published content, or other requests.

EDT-05 deliberately returns `403` for a draft owned by another Editor. Existing EDT-04 read and edit endpoints retain their `404` ownership policy.

## Apidog checks

1. Set the base URL to the isolated local backend and obtain an EDITOR token through the existing login workflow. Do not save a live token in a shared collection.
2. Create a draft with `PATCH /api/v1/editor/villages/{villageId}` and record `requestId` and `version`. Optionally add a change with a citation.
3. Send `DELETE /api/v1/editor/drafts/{requestId}?expectedVersion=0` with `Authorization: Bearer <editor-token>` and `X-Correlation-ID: edt05-manual-1`. Expect `204` and no JSON body.
4. Repeat the request: expect `404 QRY-EDT-404`. Use a stale version on an existing draft: expect `409 QRY-EDT-STALE-VERSION`.
5. Omit or invalidate `expectedVersion`: expect `400`. Omit or invalidate authentication: expect `401`. Use ADMIN or REVISOR: expect `403`. Use a second EDITOR on the first Editor's draft: expect `403 QRY-EDT-FORBIDDEN`.
6. Set up requests in prohibited statuses and with review history only in an isolated test database. Expect `409 QRY-EDT-NOT-DRAFT` or `409 QRY-EDT-REVIEW-HISTORY`.

Errors use the existing `QaryatiProblem` JSON shape and correlation ID. Negative versions use `400 QRY-VAL-001`; applied changes use `409 QRY-EDT-CHANGE-APPLIED`.

## Database verification (isolated PostgreSQL only)

Use the captured UUID as `:request_id` and check the related rows before and after deletion:

```sql
SELECT id, status, version FROM village_content_requests WHERE id = :request_id;
SELECT id FROM content_changes WHERE request_id = :request_id;
SELECT sc.id, sc.source_id FROM source_citations sc
JOIN content_changes cc ON cc.id = sc.content_change_id WHERE cc.request_id = :request_id;
SELECT id, actor_user_id, actor_role, correlation_id, before_data
FROM audit_logs WHERE action = 'CONTENT_REQUEST_DELETED' AND entity_id = :request_id;
```

After deletion the request, changes, and citations are absent. Referenced `sources` and published village rows remain. Audit history remains; `audit_logs.request_id` becomes NULL under `ON DELETE SET NULL`, while `entity_id` retains the deleted UUID. The deletion event stores the pre-deletion draft snapshot without links, credentials, or tokens. Audit insertion and deletion share one transaction; an audit failure rolls the deletion back.

## HATEOAS status

Eligible draft detail and list items expose `_links.delete` with the shared `ApiLink` shape: `{"href":"/api/v1/editor/drafts/{requestId}?expectedVersion={version}","method":"DELETE"}`. The URL uses the version returned in that response. Save and remove-change responses also expose it when eligible. Ineligible drafts have no `delete` link. The policy checks authenticated ownership, creator, `DRAFT` and `UPDATE_VILLAGE`, zero review-cycle counter, absence of review rows, and absence of applied changes. The DELETE response remains 204 with no body.

The official `DraftHypermediaAssembler` adds `delete` to EDT-04 draft links on
create, update, detail, list items and change-removal responses. Its
`DraftLinkPolicy` uses the owner-scoped, batched
`DraftLinkAvailabilityRepository` snapshot. The link includes the response's
current `expectedVersion` and refreshes after updates and change removals.
Existing `self`, `drafts`, `village`, `update`, `removeChange`, and collection
pagination links remain available under their EDT-04 rules. Eligibility is
advisory navigation; DELETE repeats authorization, workflow and version checks.

## Official migration status

Abdullah exclusively manages database schema changes and Flyway migrations. The branch contains the official V1 through V9 migrations. Abdullah's official `V9__allow_content_request_deleted_audit_action.sql` permits `CONTENT_REQUEST_DELETED`. Flyway runs these migrations only inside isolated PostgreSQL Testcontainers during automated verification. No migration was created or changed for EDT-05.
