# Navigation links

Successful responses from the staff authentication and administration endpoints include a `_links` object. Each link has a relative `href` and the HTTP `method` used to follow it. These additions preserve the existing response fields and status codes. Links do not replace authorization: protected endpoints still require the correct access token and role.

- `GET /api/v1/geography/governorates`: each governorate includes `villages`, a link to the published village list filtered by its ID. The response remains an array, including when it is empty.
- `GET /api/v1/geography/villages` returns `self`, `prev`, and `next` with the current name and governorate filters and pagination. Each village has a `self` link to its details.
- `GET /api/v1/geography/villages/{id}` includes `self`, `timeline`, and, when coordinates are available, `nearby` centered on that village by ID.
- `GET /api/v1/geography/villages/{villageId}/timeline` returns `self` and `village` to navigate between the chronological events and the village details.
- `GET /api/v1/geography/villages/nearby` accepts either `villageId` or both `latitude` and `longitude`. A village-centered search excludes the selected village. `self`, `prev`, and `next` preserve the selected search center, radius, and page size. Each result links to its published village details. The response includes `Cache-Control: no-store`.
- `POST /api/v1/auth/login`: an admin receives a `staffUsers` link; editors and revisors receive a `governorates` link. The credentials and token are never included in link URLs.
- `POST /api/v1/auth/password-reset/request`: `confirm` points to the code confirmation endpoint using `POST`. The response is generic and must not be cached.
- `POST /api/v1/auth/password-reset/confirm`: `login` points to the login endpoint using `POST`.
- `PATCH /api/v1/admin/users/{userId}/unlock`: `self` points to the unlocked staff member's details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `GET /api/v1/admin/users`: `_links.self` preserves the current filters and pagination. `prev` and `next` appear when those pages are available; each user's `self` points to their details.
- `GET /api/v1/admin/users/{userId}` and `POST /api/v1/admin/users`: `self` points to that user's details and `staffUsers` points to the staff list. The create response retains its existing `Location` header.
- `PATCH /api/v1/admin/users/{userId}`: `self` points to the updated user's details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `PATCH /api/v1/admin/users/{userId}/status`: `self` points to the updated account details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `PATCH /api/v1/admin/users/{userId}/role`: `self` points to the staff member's details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `GET /api/v1/admin/dashboard` includes `self` and links to submitted new village suggestions and open system alerts. Each filtered list matches the corresponding dashboard count. The response includes `Cache-Control: no-store`.

This is a project-specific JSON representation using `_links`, not a HAL media type. Consumers should update their response schemas to allow these links. Error responses remain unchanged.

For `GET /api/v1/admin/alerts`, page links preserve the current filters. Each alert links to the affected staff account. An unresolved account-lock alert also includes `unlock` while the account is locked.

For `GET /api/v1/audit-logs`, `self`, `prev`, and `next` preserve the audit filters. The `export` link downloads the matching Excel workbook within the caller's audit scope. The workbook response's `Link` header points back to the filtered JSON listing.

## EDT-04: edit village information and attach sources

EDT-04 uses the shared `ps.qaryati.api.shared.web.ApiLink` representation. Existing
response fields, JSON types, status codes, authorization and error responses are
preserved. Service DTOs and audit snapshots do not contain navigation metadata.

| Endpoint | Successful response navigation |
|---|---|
| `PATCH /api/v1/editor/villages/{villageId}` | Draft links and per-change links; existing 201/Location on creation or 200 on update |
| `GET /api/v1/editor/drafts` | Collection `self`, applicable `prev`/`next`, and draft links on each summary |
| `GET /api/v1/editor/drafts/{requestId}` | Draft links and per-change links; 200 |
| `DELETE /api/v1/editor/drafts/{requestId}/changes/{changeId}?expectedVersion={version}` | Updated draft and remaining change links; 200 |

| Relation | Method | Availability and destination |
|---|---|---|
| Draft `self` | GET | Owned `DRAFT` of type `UPDATE_VILLAGE`; `/api/v1/editor/drafts/{requestId}` |
| `drafts` | GET | Same eligibility; `/api/v1/editor/drafts` |
| `village` | GET | Same eligibility and published village; existing `/api/v1/geography/villages/{villageId}` |
| `update` | PATCH | Same eligibility, published village, matching returned/database version, and no applied changes; `/api/v1/editor/villages/{villageId}` |
| Draft `delete` | DELETE | Owned and editor-created, never-submitted `DRAFT` of type `UPDATE_VILLAGE`, zero review-cycle counter, no review-cycle rows or applied changes, matching returned/database version; includes current `expectedVersion` |
| Change `removeChange` | DELETE | Same eligibility, published village, matching version, and this change is not applied; includes requestId, changeId and current expectedVersion |
| Collection `self`, `prev`, `next` | GET | Preserve `villageId`, `size` and the appropriate `page`; omit unavailable neighbors and pages beyond 10000 |

Eligibility is read in one batched query per nonempty response, scoped to the
authenticated owner. Empty pages need no eligibility query. Archived villages
retain private read links only. Missing eligibility yields an empty `_links`.
Links include the servlet context path and remain relative to the origin.

PATCH retains `requestId` and `expectedVersion` in its JSON body. DELETE retains
`expectedVersion` in its query string. Successful updates/removals refresh the
version in every remaining `removeChange` link. Removed changes and their links
disappear; other proposals and citations remain. A stale version still returns
409 (`QRY-EDT-STALE-VERSION`). Links are snapshots; clients must handle later
ownership/workflow/version changes and reload `self` before retrying.

No submission, review, withdrawal or resubmission links are introduced. See [EDT04_API_TESTING.md](EDT04_API_TESTING.md) for exact Apidog
requests, bodies, expected responses and safe isolated test instructions.

## EDT-05: delete draft

`DELETE /api/v1/editor/drafts/{requestId}?expectedVersion={version}` returns HTTP 204 with an empty body and a `Link` header with relation `drafts`. The integrated draft assembler adds `delete` to eligible detail and list items and refreshes its version after saves and change removals. The service independently enforces ownership, never-submitted status, optimistic locking and audit preservation. See [EDT05_API_TESTING.md](EDT05_API_TESTING.md).

## Sources, suggestions, and reviews

| Successful operation | Navigation |
| --- | --- |
| List sources | Each source links to its details. The collection `Link` header points to itself. |
| Get, create, or update a source | `self` points to the resource, and `sources` points to the collection. Creation also returns `Location`. |
| Suggest a new village | `villages` opens the published catalog. |
| Suggest a village correction | `village` opens the public record for the submitted correction. |
| List assigned review requests | Page links preserve `page`, `size`, and `sort`. Each item links to the assigned review's details. |
| Get an assigned review request | `self` opens the snapshot and `queue` opens the revisor's review list. |
| List source citations for assessment | Page links preserve the evidence status and pagination. Each citation links to its detail, and its source links to the staff catalog. |
| Get or assess a citation | `self`, `citations`, and `reviewRequest` link to the related records. `assess` points to the `PUT` action while the assigned citation is pending and disappears once a decision is saved. |
