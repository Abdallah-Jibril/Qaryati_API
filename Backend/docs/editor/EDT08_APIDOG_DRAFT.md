# EDT-08 — Correct and Resubmit Rejected Changes (APIDOG contract)

Published in Qaryati APIDOG project 1400042 under Editor / EDT-08, endpoint 47915454. The saved endpoint has six response schemas, nine schema-validated examples, and nine conditional mock expectations. The current Local Mock URL returned HTTP 200 for this route on 2026-12-02; see `EDT08_MANUAL_TESTING.md` for the exact verification sequence.

## Workflow

1. `GET /api/v1/editor/submissions/{submissionId}/review` to read the rejected decision, historical cycles, and persisted citation assessments. Cycles predating V13 may report `assessmentHistoryComplete=false`.
2. Correct the same request by using `PATCH /api/v1/editor/villages/{villageId}` with `requestId` and `expectedVersion` for `UPDATE_VILLAGE`, or `PATCH /api/v1/editor/new-village-assignments/{requestId}` for assigned `NEW_VILLAGE`.
3. `POST /api/v1/editor/submissions/{submissionId}/resubmit` to create the next review cycle.

## Resubmit endpoint

| Property | Value |
| --- | --- |
| Method | `POST` |
| Path | `/api/v1/editor/submissions/{submissionId}/resubmit` |
| Authentication | Bearer JWT with `EDITOR` role |
| `submissionId` | Required UUID path parameter; original content request ID |
| `Content-Type` | `application/json` |
| `X-Correlation-ID` | Optional request tracing header |
| Cache policy | `Cache-Control: no-store` |

### Request

```json
{
  "expectedVersion": 3,
  "revisorId": "c4304a2e-516a-4c9d-8b3e-8f850d90be19"
}
```

`expectedVersion` is required and nonnegative. `revisorId` is a required UUID identifying an eligible active, unlocked Revisor. The caller's Editor identity comes only from the JWT. The corrected changes and citations are saved through the existing PATCH endpoints before resubmission.
Unknown fields are rejected with `400`; the preliminary PDF's `editorNote` and `sourceId` cannot be sent to this endpoint until an agreed persistence contract exists. Sources are supplied on the correction PATCH request.

### `200 OK`

```json
{
  "submissionId": "78caa3a2-0c8f-4aa9-8986-bffda7201a48",
  "status": "PENDING_REVIEW",
  "revision": 2,
  "version": 4,
  "submittedAt": "2026-12-01T10:20:00Z",
  "_links": {
    "review": {
      "href": "/api/v1/editor/submissions/78caa3a2-0c8f-4aa9-8986-bffda7201a48/review",
      "method": "GET"
    },
    "withdraw": {
      "href": "/api/v1/editor/submissions/78caa3a2-0c8f-4aa9-8986-bffda7201a48/withdraw",
      "method": "POST"
    }
  }
}
```

The original `submissionId` remains unchanged. `revision` is the new `review_cycles.cycle_number`. The new cycle receives a frozen snapshot. Previous cycles and their snapshots are retained. A `resubmit` link is absent while the request is pending.

### Errors to document with the shared `QaryatiProblem` schema

| Status | Condition |
| --- | --- |
| `400` | Invalid UUID, missing/invalid body fields, incomplete corrected content or citations, or no actual correction since rejection |
| `401` | Missing or invalid Bearer token |
| `403` | Authenticated user lacks the `EDITOR` role |
| `404` | Request is absent or not owned by the authenticated Editor |
| `409` | Wrong lifecycle state, duplicate resubmission, stale `expectedVersion`, or conflicting concurrent transition |

V13 stores each new citation assessment with its review cycle and immutable citation/source snapshot. Assessed citations may be corrected and resubmitted after their history is durably recorded; current assessment fields reset to PENDING for the new cycle. A legacy assessed citation with no corresponding durable history row still returns `409 QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION` to prevent data loss. Sending the preliminary `editorNote` field returns `400` as an unknown field.

Example `409` body (timestamp and correlation ID are dynamic):

```json
{
  "type": "https://api.qaryati.ps/problems/conflict",
  "title": "Conflict",
  "status": 409,
  "detail": "The draft cannot be modified with this state or version.",
  "instance": "/api/v1/editor/submissions/78caa3a2-0c8f-4aa9-8986-bffda7201a48/resubmit",
  "errorCode": "QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION",
  "timestamp": "2026-12-01T10:21:00Z",
  "correlationId": "edt08-manual-1"
}
```

The error example's exact `type` and `title` must be checked against a saved backend response before publication.

The published endpoint documents `QRY-EDT-STALE-VERSION`, `QRY-EDT-NOT-REJECTED`, `QRY-EDT-ALREADY-SUBMITTED`, and the legacy history-preservation conflict. The preliminary PDF `editorNote` has no established persistence contract; the implemented request accepts `expectedVersion` and `revisorId` only. The saved APIDOG examples were validated against the saved response schemas. Manual backend testing remains separate.

## Manual integration sequence (isolated database only)

Use an isolated test backend and database. Set APIDOG variables `baseUrl`, `editorToken`, `revisorToken`, `villageId`, `submissionId`, `sourceId`, `revisorId`, `reviewCycleId`, and `expectedVersion`. Never store real tokens in the guide. Do not use the EDT-10 backend or its database.

1. Prepare a valid `UPDATE_VILLAGE` draft with a cited change using the existing PATCH endpoint. Capture `requestId` as `submissionId` and its `version` as `expectedVersion`.
2. Submit it with `POST /api/v1/editor/drafts/{{submissionId}}/submit` and body `{"expectedVersion":{{expectedVersion}},"revisorId":"{{revisorId}}"}`. Capture the resulting version and first review-cycle ID through the Revisor review API.
3. As the assigned Revisor, reject the first cycle with a nonblank review comment. Expect request and cycle `REJECTED`, with a decision timestamp.
4. As the owning Editor, call `GET /api/v1/editor/submissions/{{submissionId}}/review`. Record the feedback and latest request version. Confirm the correction link appears only for the rejected request.
5. Correct the same request through `PATCH /api/v1/editor/villages/{{villageId}}` with `requestId`, current `expectedVersion`, and a changed `changes` array with valid citations. For an assigned `NEW_VILLAGE` request, first verify `GET /api/v1/editor/new-village-assignments` lists its `REJECTED` item with `review` and `update` links for the owner but not another Editor; verify its detail retains `suggestionEvidence` when an origin suggestion has evidence. Then use `PATCH /api/v1/editor/new-village-assignments/{{submissionId}}` and capture the new version.

   Example correction body for an existing village (replace dynamic values):

   ```json
   {
     "requestId": "{{submissionId}}",
     "expectedVersion": {{expectedVersion}},
     "changes": [
       {
         "targetType": "VILLAGE",
         "targetId": "{{villageId}}",
         "fieldName": "englishName",
         "newValue": "Corrected village name",
         "citations": [{"sourceId": "{{sourceId}}", "referenceNote": "Publisher, page 12"}]
       }
     ]
   }
   ```

   For the assigned `NEW_VILLAGE` PATCH, use the same `expectedVersion` and `changes` values at its route. The request ID can be included if it matches the path.
6. Call `POST /api/v1/editor/submissions/{{submissionId}}/resubmit` with `{"expectedVersion":{{expectedVersion}},"revisorId":"{{revisorId}}"}`. Expect `200`, the same `submissionId`, `PENDING_REVIEW`, incremented `revision`, incremented `version`, `submittedAt`, and `review`/`withdraw` links.
7. Check review history: the first cycle remains `REJECTED` with its original comment, decision time, frozen content/source snapshots, and persisted citation assessments; the new cycle is `IN_REVIEW` with a different snapshot hash. Check a `CONTENT_REQUEST_SUBMITTED` audit record for the resubmission and current citations reset to PENDING. Confirm published village rows did not change.
8. Retry the resubmit request without a new rejection. Expect `409`. Try an old `expectedVersion`; expect `409`. Try another Editor's token; expect `404`. Try a Revisor token; expect `403`. Try no token; expect `401`. Try no correction after a fresh rejection; expect `400`. Check that all failed calls leave cycle count and audit count unchanged.

`NEW_VILLAGE` rejection produces `REJECTED` in the current Revisor implementation; the PDF's EDT-10 `DRAFT` wording conflicts with that team implementation. The combined implementation follows `REJECTED`, retains the request ID, and preserves assessed citations in V13 history before correction and resubmission. The team should review this specification discrepancy during PR review.

EDT-08 extends the owner-scoped assignments list and detail query to include rejected `NEW_VILLAGE` requests. The combined integration overlay preserves EDT-10 `suggestionEvidence`; origin/develop is at the integration baseline. APIDOG publication and current Local Mock HTTP verification are complete. Dynamic request-body version extraction has not been observed over HTTP.

### Local Mock scenario plan

| Scenario | Status | Expected body/links | Verification |
| --- | --- | --- | --- |
| Corrected rejected request, UUID A | `200` | Echo UUID A, `revision: 2`, version advanced from request body, `review` GET and `withdraw` POST | Call active Local Mock URL and validate saved schema |
| Corrected rejected request, UUID B | `200` | Echo UUID B in response and both links | Repeat with distinct UUID to catch hardcoded identifiers |
| Missing correction or invalid `editorNote` | `400` | Shared problem schema, no success links | Select dedicated error expectation; verify response body |
| Missing/invalid authentication | `401` | Shared problem schema | Select dedicated error expectation; Local Mock does not prove backend security |
| Wrong role | `403` | Shared problem schema | Select dedicated error expectation |
| Missing/unowned request | `404` | Shared problem schema | Select dedicated error expectation |
| Stale/repeated or legacy history conflict | `409` | Shared problem schema; separate `QRY-EDT-STALE-VERSION`, `QRY-EDT-NOT-REJECTED`, `QRY-EDT-ALREADY-SUBMITTED`, and history-preservation examples | Select dedicated error expectation |

The published `200` mock script runs only for success responses. Nine separate query-conditioned expectations are saved, including four 409 variants. The success route returned HTTP 200 at the current Local Mock URL; individual error expectations were not all exercised. Its URL is `http://127.0.0.1:3658/mock/1400042` for existing cached routes; no restart was performed during EDT-10 testing.
