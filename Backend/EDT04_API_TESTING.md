# EDT-04 API and verification guide

EDT-04 saves private proposals for existing published villages. It does not publish
content, submit requests, delete whole drafts, create villages, or perform review.

## Prerequisites

- Java 25.
- An application datasource that you have independently verified points to an
  isolated testing database with the existing V1-V7 migrations applied.
- Two active Editor accounts, an Admin/Revisor account for negative tests, and
  an existing published village.
- Do not point this workflow at the shared develop or production database.
- No migration or credential change is needed by this feature.

From the Backend directory, run the application only after configuring and
verifying an isolated testing datasource. Keep Flyway, security, and validation
enabled. Applying existing migrations to that isolated database requires the
operator's authorization; HATEOAS adds no migrations.

```powershell
.\mvnw.cmd spring-boot:run
```

Do not print datasource credentials or JWT signing keys.

## Manual requests in Apidog, Postman, or another HTTP client

Set `{{baseUrl}}` to the isolated application URL (including any context path). Send `Content-Type: application/json`
on PATCH/POST. For every editor route use
`Authorization: Bearer <accessToken>`. An optional `X-Correlation-ID` header
is returned and used in the audit records.

1. POST `/api/v1/auth/login` with
   `{"email":"<Editor email>","password":"<Editor password>"}`.
   Save the returned `accessToken` privately.
2. GET `/api/v1/geography/villages?page=0&size=20`, choose a published
   village ID, then GET `/api/v1/geography/villages/<villageId>`.
   Save the public response for comparison after every draft mutation.
3. GET `/api/v1/reference/sources`, and choose two source IDs.
   Sources may also be created through the existing Source API separately.
4. PATCH `/api/v1/editor/villages/<villageId>` with `{}`.
   Expect 201, a Location header, status DRAFT, version 0, and empty changes.
   Save `requestId`. Repeating this creation request returns 409; use GET
   to resume the existing draft.
5. PATCH the same village URL using the returned request ID and version:

```json
{
  "requestId": "<requestId>",
  "expectedVersion": 0,
  "changes": [
    {
      "targetType": "VILLAGE",
      "targetId": "<villageId>",
      "fieldName": "historicalOverview",
      "newValue": "Proposed historical information",
      "citations": [
        {"sourceId": "<sourceId1>"},
        {"sourceId": "<sourceId2>", "referenceNote": null}
      ]
    }
  ]
}
```

Expect 200 and version 1. Save the returned changeId and citation IDs.
The reason and citation notes can be null. Public data must match step 2.

6. Repeat step 5 with expectedVersion 1 and a different newValue.
   Omit citations. Expect version 2, the same request/change IDs, original
   oldValue, and both citations preserved. Omitted changes also remain.
7. Change the citations list to contain only sourceId2; use the latest version.
   Expect one citation, retaining its ID when source/page/section match.
   Send `"citations":[]` in another update to remove all citations.
   A metadata-only change can omit newValue when that change already exists.
   Omitted changeReason preserves it; explicit null/blank clears the optional reason.
8. Generate a UUID on your machine (PowerShell: `[guid]::NewGuid()`).
   Add an incomplete child record using that UUID:

```json
{
  "requestId": "<requestId>",
  "expectedVersion": 4,
  "changes": [
    {
      "operation": "ADD",
      "targetType": "POPULATION_RECORD",
      "targetId": "<new UUID>",
      "newValue": {"referenceYear": 2017}
    }
  ]
}
```

Use the actual latest version instead of 4 if your sequence differs.
Expect success without populationValue, recordType, sources, or reason.
Resend ADD with the same targetId and `{"populationValue":5350}`.
Expect the same changeId and both object properties preserved. An empty
ADD object and null/blank placeholders are permitted while drafting.
No published child row is created.

9. GET `/api/v1/editor/drafts?villageId=<villageId>&page=0&size=20`.
   Expect `content/page/size/totalElements/totalPages`, containing only
   your drafts. GET `/api/v1/editor/drafts/<requestId>` to resume with
   the current version and full proposal.
10. DELETE
    `/api/v1/editor/drafts/<requestId>/changes/<changeId>?expectedVersion=<latestVersion>`.
    Expect 200 and an incremented version. Only that proposal and its
    citations disappear. The request remains, even when empty.
11. Propose the exact published value for an existing UPDATE.
    Expect that change and its citations to disappear automatically.
    Its original oldValue is retained across revisions until removal.
12. Repeat any update/delete with an old version: expect 409 with no mutation.
    Missing one of requestId/expectedVersion on PATCH yields 400.
    Missing expectedVersion on DELETE yields 400.
13. Try null/blank newValue for a published field, a negative population,
    an invalid enum, an unknown field, a missing source UUID, duplicate
    changes, and duplicate citations: expect 400 and no partial save.
    Nonexistent villages/drafts yield 404. Existing nonpublished villages
    and owned non-DRAFT requests reject mutations with 409.
14. Log in as the second Editor. GET/PATCH/DELETE against the first Editor's
    request must return 404. Creating an independent draft for the same
    village must succeed. Admin/Revisor tokens return 403 on editor routes;
    missing/invalid tokens return 401. Supplying editorId/status/oldValue
    in the body returns 400.
15. Compare the public village response with step 2. Published data must
    be unchanged. In the isolated testing database only, inspect audit_logs
    for this requestId: actor_role EDITOR, authenticated actor_user_id,
    correlation_id, root/change/citation events, and before/after snapshots.

## Editable fields

| targetType | Fields |
|---|---|
| VILLAGE | governorateId, arabicName, englishName, latitude, longitude, nameOrigin, locationDescription, elevationMeters, landAreaDunams, historicalOverview, localAuthorityName, localAuthorityType |
| VILLAGE_NAME | name, language, type, fromYear, toYear, note |
| POPULATION_RECORD | populationValue, referenceYear, recordType, notes |
| HISTORICAL_EVENT | title, description, startYear, endYear, datePrecision, notes |
| LANDMARK | arabicName, englishName, type, description, latitude, longitude, establishedYear, notes |
| HERITAGE_ITEM | arabicName, englishName, type, description, historicalPeriod, notes |
| ECONOMIC_ACTIVITY | arabicName, englishName, type, description, notes |
| PUBLIC_FACILITY | arabicName, englishName, type, description, establishedYear, notes |

UPDATE is the default operation. It edits one field on an existing record
belonging to the path village. ADD uses no fieldName and merges a partial object.
ADD is not available for VILLAGE. Omitted newValue is supported for metadata-only
updates and an empty new ADD. New UPDATE proposals require a non-null, nonblank value.
Limits: 500 changes per PATCH, 100 citations per change, page 0–10000, size 1–100.
Missing paired coordinates and missing range endpoints remain draft completeness
concerns; supplied values and available year pairs are validated at save time.

## HATEOAS contract (EDT-04 only)

Successful responses remain `application/json`, with the same HTTP codes, fields,
JSON types, and pagination envelope. `_links` is additive. This is a lightweight
hypermedia representation, not HAL: every link has `href` and HTTP `method`.
No Spring HATEOAS dependency or global serialization configuration is added.
Links are serialized from the team's shared `ps.qaryati.api.shared.web.ApiLink`
record, matching `NAVIGATION_LINKS.md` and the existing staff/authentication APIs.
The HTTP assembler leaves service DTOs and audit snapshots unchanged.

| Response | Links |
|---|---|
| PATCH save/create, GET draft, DELETE change | `self`, `drafts`; `village` when published; `update` when editable |
| Each returned change | `removeChange` when removable, including current `expectedVersion` |
| GET draft collection | Top-level `self`, applicable `prev`/`next`; each summary has draft links |

All resource links require an owned `DRAFT` of type `UPDATE_VILLAGE`. Controller
JWT checks and service ownership checks still apply. The batched eligibility query
also scopes by authenticated owner and request type/status. `village`, `update`,
and `removeChange` require a currently published village. `update` is omitted if
any draft change is already applied; `removeChange` is omitted on each applied
change. Mutation links are omitted if the eligibility snapshot has a different
version from the returned draft. Archived villages retain private read links only.
A missing eligible resource produces an empty `_links` object; error responses
are unchanged and do not contain hypermedia.

Links are relative to the application origin and include its context path. Resolve
an emitted href against the application's origin; do not prepend the context path
twice. No host, port, UUID, or version is hardcoded. Collection links preserve
`villageId`, page size, and the validated page range (0-10000).
No submit, approve, reject, withdraw, resubmit, or whole-draft-delete link exists.

`update` points to PATCH `/api/v1/editor/villages/{villageId}`. It requires JSON
body `{"requestId":"<returned requestId>","expectedVersion":<returned version>,
"changes":[...]}`. These fields remain in the body. `changes` uses the existing
`VillageChangeRequest` contract shown above. Never put requestId/expectedVersion
in the PATCH URL. DELETE instead requires `expectedVersion` in its query string.
Links describe availability at response time; subsequent concurrent changes can
still cause 404/409, so reload `self` before retrying.

Before (empty draft; illustrative identifiers/timestamps):

```json
{
  "requestId": "<requestId>", "villageId": "<villageId>", "status": "DRAFT",
  "version": 0, "changes": [], "createdAt": "<timestamp>", "updatedAt": "<timestamp>"
}
```

After (same fields and types):

```json
{
  "requestId": "<requestId>", "villageId": "<villageId>", "status": "DRAFT",
  "version": 0, "changes": [], "createdAt": "<timestamp>", "updatedAt": "<timestamp>",
  "_links": {
    "self": {"href": "/api/v1/editor/drafts/<requestId>", "method": "GET"},
    "drafts": {"href": "/api/v1/editor/drafts", "method": "GET"},
    "village": {"href": "/api/v1/geography/villages/<villageId>", "method": "GET"},
    "update": {"href": "/api/v1/editor/villages/<villageId>", "method": "PATCH"}
  }
}
```

## Complete Apidog HATEOAS scenario

Run only on an isolated test instance. All placeholders below are variables,
not real credentials. Set `{{baseUrl}}`, `{{editorEmail}}`, `{{editorPassword}}`,
`{{accessToken}}`, `{{villageId}}`, `{{requestId}}`, and `{{version}}` in a private
Apidog environment. Use `Content-Type: application/json` for POST/PATCH and
`Authorization: Bearer {{accessToken}}` for every Editor request.

1. POST `{{baseUrl}}/api/v1/auth/login`:

   ```json
   {"email":"{{editorEmail}}","password":"{{editorPassword}}"}
   ```

   Expect 200 with `accessToken`, `role: "EDITOR"`, and `expiresIn`.
2. GET `{{baseUrl}}/api/v1/geography/villages?page=0&size=20`. Select a published
   village. GET `{{baseUrl}}/api/v1/geography/villages/{{villageId}}` (200) and
   store the full published response as the baseline.
3. GET `{{baseUrl}}/api/v1/editor/drafts?villageId={{villageId}}&page=0&size=20`
   (200). Inspect the unchanged `content/page/size/totalElements/totalPages` and
   new `_links.self`; follow each summary's `_links.self.href` to retrieve it.
   If no draft exists, PATCH `{{baseUrl}}/api/v1/editor/villages/{{villageId}}`
   with `{}`: expect 201, Location header, DRAFT, version 0, and the after example
   above. Otherwise GET the existing draft (200). Store its current version,
   changes, citation IDs, and requestId. Do not send a creation request twice:
   that retains its existing 409 behavior.
4. Choose a field without a pre-existing draft proposal, such as
   `locationDescription`. Use a unique nonblank temporary value different from
   its published value. If already proposed, choose another editable text field
   from the table. PATCH the returned `_links.update.href` with:

   ```json
   {
     "requestId":"{{requestId}}",
     "expectedVersion": {{version}},
     "changes":[{
       "operation":"UPDATE", "targetType":"VILLAGE", "targetId":"{{villageId}}",
       "fieldName":"locationDescription", "newValue":"Temporary HATEOAS test proposal"
     }]
   }
   ```

   Expect 200, current version incremented by one, all previous proposals and
   citations preserved, and one temporary change. Save its `changeId` and the
   entire emitted `_links.removeChange.href` as `removeHref`. Its shape is:
   `/api/v1/editor/drafts/{requestId}/changes/{changeId}?expectedVersion={returnedVersion}`.
   The change retains `operation/targetType/targetId/fieldName/oldValue/newValue/
   changeReason/citations` and adds:

   ```json
   {"_links":{"removeChange":{"href":"/api/v1/editor/drafts/<requestId>/changes/<changeId>?expectedVersion=<currentVersion>","method":"DELETE"}}}
   ```
5. GET the draft's generated `self` link (200). Verify its href refers to the
   same requestId, and each removable change has the actual changeId and current
   version in its DELETE link. Verify the only relations are those documented
   above and that `update` has no requestId/version query parameters.
6. Send DELETE to `removeHref`, resolved against the application origin, with
   the same Editor Authorization header. No request body. Expect 200, the same
   requestId/villageId/status/timestamps fields, version incremented by one,
   temporary change absent, and its hyperlink absent. Every remaining removable
   change must contain the new version in its href. Compare all original
   proposals and citations with step 3; they must remain unchanged.
7. GET generated `self` again and confirm the same state. GET the generated
   `village` link and compare the full public response with step 2: unchanged.
   If the temporary change was the only change, expect `changes: []`, DRAFT,
   and private read/update links; the draft is not deleted.
8. To verify stale locking, take a remaining change's current removal URL and
   replace only expectedVersion with the previous version. DELETE returns 409,
   `errorCode: "QRY-EDT-STALE-VERSION"`, with the existing problem shape and no
   `_links`. If empty, re-add the temporary proposal first and perform this
   check on it, then remove it using its latest generated link. Confirm failed
   mutations leave changes, version, citations, and published content untouched.
9. Repeat GET/PATCH/DELETE using another Editor's token against this requestId:
   404 and no `_links`. Missing/invalid token: 401. ADMIN/REVISOR token: 403.
   These failures must not expose draft data or actions.
10. Inspect audit records in the isolated test database: correct Editor actor,
    correlation ID, changes, citations, before/after versions; no `_links` in
    snapshots. Do not archive or modify published data just to test availability
    manually; automated tests cover archived and applied-change conditions.

## Automated tests

Java 25 and a running Docker Linux engine are required. Existing integration
configurations override the datasource with disposable PostgreSQL 18 containers,
apply the real V1-V7 Flyway migrations, and validate Hibernate mappings. They do
not connect to Neon. No security, validation, or Flyway bypass is needed. A missing
Docker engine fails integration tests rather than silently claiming success.

Run from `Backend`:

```powershell
.\mvnw.cmd '-Dtest=ps.qaryati.api.editorial.contentrequest.**.*Test' test
.\mvnw.cmd test
.\mvnw.cmd --batch-mode --no-transfer-progress clean verify
```

The first command includes all EDT-04 unit, real-security MVC, hypermedia, problem
handler, and PostgreSQL integration tests. The remaining commands execute the
complete suite and package/verify the backend, generating JaCoCo output under
`target/site/jacoco`. CI config also defines SonarCloud analysis; a local verify
alone does not establish that the remote SonarCloud quality gate passed.

## Compatibility with develop 744f6e5

- PR #21's anonymous corrections remain independent of private Editor drafts.
- PR #22's shared `ApiLink` is reused without changing the custom JSON contract.
- PR #23's password-reset request endpoint and authentication links are unchanged.
- PR #24 changes account status through `StaffUser.changeAccountStatus`, which
  increments `tokenVersion`. The existing JWT validator rejects old tokens before
  any Editor service or link query runs. EDT-04 MVC tests exercise both SUSPENDED
  and DISABLED transitions using signed tokens and the real security chain.
- The extended `AuditContext` keeps its Editor constructor; `AuditLog` continues
  to record actor role EDITOR. Hypermedia is added after service transactions,
  so audit snapshots keep their original schema. No shared component, security
  rule, role identifier, migration or published-data behavior is changed.

The PostgreSQL hypermedia test uses Spring Security's `jwt()` test principal to
exercise real persistence and HTTP link following; it does not validate a signed
token. Signed-token authorization and invalidation are verified separately in
`EditorVillageDraftControllerTest`. Link availability is a read-only snapshot,
not a guarantee against later concurrent updates; existing command checks remain
authoritative. One extra batched eligibility query is used per nonempty response,
with no per-item database calls.
