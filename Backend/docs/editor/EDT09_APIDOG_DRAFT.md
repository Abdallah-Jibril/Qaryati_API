# EDT-09 — APIDOG contract and manual test guide

Published in Qaryati APIDOG project 1400042 under Editor / EDT-09 as endpoint 47915455. Six response schemas, nine schema-validated examples, and eight conditional mock expectations were read back. The active Local Mock server uses `http://127.0.0.1:3658/mock/1400042` and returned HTTP 200 for this route on 2026-12-02. See `EDT09_MANUAL_TESTING.md` for the current backend test sequence.

## Endpoint

| Item | Value |
| --- | --- |
| Folder | Editor / EDT-09 — Withdraw Pending Submission |
| Name | Withdraw pending submission |
| Method and path | `POST /api/v1/editor/submissions/{submissionId}/withdraw` |
| Authentication | Bearer JWT with `EDITOR` role |
| Path parameter | `submissionId`: required UUID of an owned content request |
| Header | `Authorization: Bearer {{editorAccessToken}}`; `Content-Type: application/json`; optional `X-Correlation-ID` |
| Request | `reason`: required nonblank string, at most 2000 characters; `expectedVersion`: required nonnegative integer |

No query parameters are defined. `reason` and `expectedVersion` are non-null. The response fields shown below are all required and non-null. `expectedVersion` is a JSON integer (`int64`); `reason` is UTF-8 text. The `status` enum in the success body has the sole value `DRAFT`. The historical review cycle is `WITHDRAWN` in persistence, not the response's request status.

### APIDOG request schema

```json
{
  "type":"object",
  "required":["reason","expectedVersion"],
  "properties":{
    "reason":{"type":"string","minLength":1,"maxLength":2000,"description":"Must contain a non-whitespace character."},
    "expectedVersion":{"type":"integer","format":"int64","minimum":0}
  }
}
```

### APIDOG success response schema

```json
{
  "type":"object",
  "required":["submissionId","status","version","reviewCycleId","withdrawnAt","_links"],
  "properties":{
    "submissionId":{"type":"string","format":"uuid"},
    "status":{"type":"string","enum":["DRAFT"]},
    "version":{"type":"integer","format":"int64","minimum":1},
    "reviewCycleId":{"type":"string","format":"uuid"},
    "withdrawnAt":{"type":"string","format":"date-time"},
    "_links":{"type":"object","required":["draft","review"],"properties":{
      "draft":{"$ref":"#/components/schemas/ApiLink"},
      "review":{"$ref":"#/components/schemas/ApiLink"}
    }}
  }
}
```

The published endpoint embeds the existing `ApiLink` shape with `href` and `method` under `_links`; it does not use the illustrative `$ref` above. The `draft` link varies by request type, and `review` points to EDT-07.

The request must be owned by the editor, have `PENDING_REVIEW` status, and have a current `IN_REVIEW` cycle with no decision. A stale version or ineligible lifecycle returns `409`. The operation locks the request and cycle, returns the request to `DRAFT`, marks that cycle `WITHDRAWN`, preserves snapshots and history, and records `CONTENT_REQUEST_WITHDRAWN` with the reason. It does not change published village data. A same-editor, same-village existing draft conflicts with the database unique constraint and returns `409`.

### Request example

```json
{"reason":"المصدر المرفق غير صحيح","expectedVersion":4}
```

### Success: `200`

```json
{
  "submissionId":"11111111-1111-4111-8111-111111111111",
  "status":"DRAFT",
  "version":5,
  "reviewCycleId":"22222222-2222-4222-8222-222222222222",
  "withdrawnAt":"2026-12-01T10:00:00Z",
  "_links":{
    "draft":{"href":"/api/v1/editor/drafts/11111111-1111-4111-8111-111111111111","method":"GET"},
    "review":{"href":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/review","method":"GET"}
  }
}
```

For `NEW_VILLAGE`, the `draft` link uses `/api/v1/editor/new-village-assignments/{submissionId}`. Both links use the actual UUID. No `withdraw` action is offered after success.

### Errors

| HTTP | Condition | Error code |
| --- | --- | --- |
| 400 | Invalid UUID, missing body, blank/oversized reason, or missing/negative version | Shared validation problem |
| 401 | Missing or invalid authentication | Shared security problem |
| 403 | Authenticated non-Editor role | Shared security problem |
| 404 | Unknown request or request assigned to another Editor | `QRY-EDT-404` |
| 409 | Stale version | `QRY-EDT-STALE-VERSION` |
| 409 | Request/cycle cannot be withdrawn | `QRY-EDT-CANNOT-WITHDRAW` |
| 409 | Another draft exists for this Editor and village | `QRY-EDT-DRAFT-ALREADY-EXISTS` |

Use the existing shared `QaryatiProblem` schema for all errors. Example `409` body:

```json
{"type":"https://api.qaryati.ps/problems/editor-draft","title":"Conflict","status":409,"detail":"The draft cannot be modified with this state or version.","errorCode":"QRY-EDT-CANNOT-WITHDRAW","timestamp":"2026-12-01T10:00:00Z","instance":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/withdraw","correlationId":"edt09-example"}
```

### APIDOG error response schema

Reuse the existing `QaryatiProblem` schema where available. The effective JSON shape is:

```json
{
  "type":"object",
  "required":["type","title","status","detail","instance","errorCode","timestamp","correlationId"],
  "properties":{
    "type":{"type":"string","format":"uri"},
    "title":{"type":"string"},
    "status":{"type":"integer"},
    "detail":{"type":"string"},
    "instance":{"type":"string","format":"uri-reference"},
    "errorCode":{"type":"string"},
    "timestamp":{"type":"string","format":"date-time"},
    "correlationId":{"type":"string"},
    "fieldErrors":{"type":"array","items":{"type":"object","required":["field","message","code"],
      "properties":{"field":{"type":"string"},"message":{"type":"string"},"code":{"type":"string"}}}}
  }
}
```

`fieldErrors` is omitted when empty. Validation errors use type `https://api.qaryati.ps/problems/validation-error` and code `QRY-VAL-001`. Missing authentication uses `QRY-AUTH-004`; an authenticated wrong role uses `QRY-AUTH-005`. Unknown or unowned submissions use type `https://api.qaryati.ps/problems/editor-draft` and code `QRY-EDT-404`. A malformed UUID is `400`, not `404`. The response content type is `application/json`; the `401` response also carries a `WWW-Authenticate: Bearer` header.

Error examples to save separately in APIDOG (replace UUID and timestamp dynamically):

```json
{"type":"https://api.qaryati.ps/problems/validation-error","title":"Bad Request","status":400,"detail":"Request validation failed.","instance":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/withdraw","errorCode":"QRY-VAL-001","timestamp":"2026-12-01T10:00:00Z","correlationId":"edt09-example","fieldErrors":[{"field":"reason","message":"must not be blank","code":"NotBlank"}]}
```

```json
{"type":"https://api.qaryati.ps/problems/editor-draft","title":"Not Found","status":404,"detail":"The requested resource was not found.","instance":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/withdraw","errorCode":"QRY-EDT-404","timestamp":"2026-12-01T10:00:00Z","correlationId":"edt09-example"}
```

```json
{"type":"https://api.qaryati.ps/problems/editor-draft","title":"Conflict","status":409,"detail":"The draft cannot be modified with this state or version.","instance":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/withdraw","errorCode":"QRY-EDT-STALE-VERSION","timestamp":"2026-12-01T10:00:00Z","correlationId":"edt09-example"}
```

```json
{"type":"https://api.qaryati.ps/problems/authentication-required","title":"Unauthorized","status":401,"detail":"A valid Bearer access token is required.","instance":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/withdraw","errorCode":"QRY-AUTH-004","timestamp":"2026-12-01T10:00:00Z","correlationId":"edt09-example"}
```

```json
{"type":"https://api.qaryati.ps/problems/admin-access-required","title":"Forbidden","status":403,"detail":"You do not have permission to access this resource.","instance":"/api/v1/editor/submissions/11111111-1111-4111-8111-111111111111/withdraw","errorCode":"QRY-AUTH-005","timestamp":"2026-12-01T10:00:00Z","correlationId":"edt09-example"}
```

For the remaining `409` examples, use the same problem shape, replacing `errorCode` with `QRY-EDT-CANNOT-WITHDRAW` or `QRY-EDT-DRAFT-ALREADY-EXISTS`. Their `detail` remains the current `DraftException.conflict` message. Save these as separate APIDOG examples so scenario selection is explicit.

## Published Local Mock scenarios

Configure scenario selection explicitly so a static expectation does not override a dynamic script. Parse `submissionId` from the URL, validate UUID syntax, and echo it into the response and link paths. At least two UUIDs must be requested during verification. Use UTF-8 Arabic strings.

| Scenario selector | HTTP | Body behavior |
| --- | --- | --- |
| `success` | 200 | `DRAFT`, version `expectedVersion + 1` if supplied to script, dynamic request UUID, UPDATE_VILLAGE draft link, review link |
| `success` plus `mockType=NEW_VILLAGE` | 200 | Same response with NEW_VILLAGE assignment draft link |
| `bad-request` | 400 | Shared validation problem for blank reason or invalid version |
| `unauthenticated` | 401 | Shared security problem |
| `wrong-role` | 403 | Shared security problem |
| `missing-or-unowned` | 404 | `QRY-EDT-404` problem |
| `stale`, `ineligible`, `duplicate` | 409 | Corresponding code above |

For success, derive `reviewCycleId` from scenario data; it must be a valid UUID and stay stable within one scenario. `withdrawnAt` is a valid ISO-8601 timestamp. Error responses have no `_links`. The backend state and audit behavior cannot be proved by mocks.

For each mock response, choose the scenario by a dedicated APIDOG scenario condition or test case selector. In a dynamic response script, extract the final UUID before `/withdraw` from the request path, parse `expectedVersion` from JSON, and set `version` to that value plus one. Build each relative `href` using that extracted UUID. Return `Content-Type: application/json; charset=utf-8`. Do not attach an unconditional success expectation that takes precedence over script results. For `401`, include `WWW-Authenticate: Bearer`. For `400` and all errors, include the common problem fields and omit empty `fieldErrors`. For malformed JSON or invalid UUID use the shared validation problem. Save at least one example for every row in the scenario table, with separate `stale`, `ineligible`, and `duplicate-draft` error codes.

Mock verification checklist: discover the current Local Mock base URL in APIDOG; issue real HTTP requests for every scenario; use `11111111-1111-4111-8111-111111111111` and `33333333-3333-4333-8333-333333333333`; compare echoed IDs, paths, version increments, JSON parsing, Arabic text, status, headers, null omission, and schema validation against the saved APIDOG schemas. No Local Mock checks have been executed yet.

The mock script must not infer lifecycle or ownership from the UUID. The named scenario supplies those conditions. It should return a complete problem JSON body for errors, never a Java exception string. On success, it must omit `null` fields because the actual success DTO has none. Check that all response bodies are valid JSON after script interpolation.

## Manual backend integration sequence (requires authorization and isolated database)

Use a disposable environment distinct from EDT-10 and shared Neon. Set `baseUrl`, `editorAccessToken`, `otherEditorAccessToken`, `revisorAccessToken`, `villageId`, `sourceId`, `revisorId`, `submissionId`, `reviewCycleId`, and `expectedVersion` in APIDOG. Never save real token values in examples.

1. Prepare a published `UPDATE_VILLAGE` target and an owned Editor draft with at least one content change and citation through EDT-04. Record the draft UUID and version.
2. Submit through `POST /api/v1/editor/drafts/{{submissionId}}/submit` with `{ "expectedVersion": {{expectedVersion}}, "revisorId": "{{revisorId}}" }`. Expect `200`, `PENDING_REVIEW`; capture returned version and current review cycle UUID from the review detail.
3. Call `POST {{baseUrl}}/api/v1/editor/submissions/{{submissionId}}/withdraw` as the owning Editor with `{ "reason": "المصدر المرفق غير صحيح", "expectedVersion": {{expectedVersion}} }`. Expect `200`, the same `submissionId`, `DRAFT`, incremented version, `withdrawnAt`, and `draft` and `review` GET links. Capture the new version.
4. Check that Revisor queue no longer contains this request; the prior cycle is `WITHDRAWN` and keeps its snapshot; dashboard pending count decreases and draft count increases; exactly one successful `CONTENT_REQUEST_WITHDRAWN` audit record includes the reason; village published fields remain unchanged.
5. Correct the draft through EDT-04 using the captured version, then submit through EDT-06. Expect the same request UUID, a new `PENDING_REVIEW` cycle number, the withdrawn historical cycle unchanged, and a new snapshot.
6. Negative cases: repeat withdrawal, stale version, another Editor's token, Revisor token, no token, invalid UUID, missing/blank/oversized reason, negative version, already rejected/approved request, and same-village duplicate draft. Expect status codes from the table and no new audit event or partial transition on failure.

For the EDT-04 draft creation request, use `PATCH /api/v1/editor/villages/{{villageId}}` with an owned published village, a known `sourceId`, and a payload shaped as follows. Capture `requestId` and `version` from its response:

```json
{"changes":[{"targetType":"VILLAGE","targetId":"{{villageId}}","fieldName":"englishName","newValue":"Corrected village name","citations":[{"sourceId":"{{sourceId}}"}]}]}
```

For correction after withdrawal, use the same PATCH route with `requestId`, the returned `expectedVersion`, and a revised `changes` array. For assigned `NEW_VILLAGE`, use the existing assignment's draft and submit routes instead, and verify the response `draft` link points to the assignment. The initial assignment and source must be provisioned through approved workflows. Use only placeholder tokens and identifiers in saved requests.

The authorized rule permits withdrawal while the request is PENDING_REVIEW and its active cycle has no final decision, including after citation assessment has started. The current schema records an IN_REVIEW cycle immediately upon submission and has no separate review-start marker.

The combined implementation permits withdrawal after partial citation assessment, durably stores the assessment with its review cycle, and resets mutable current citation assessment fields to PENDING before later submission. `CitationAssessmentCommandService` now locks request, review cycle, then citation, and rechecks eligibility before writing. This cross-module change requires Revisor developer review before deployment.

PostgreSQL integration tests cover two simultaneous withdrawals, a live same-village draft uniqueness race, and withdrawal after partial citation assessment. The local manual guide covers the remaining backend and APIDOG checks. Actual Local Mock HTTP verification is still blocked by the unsynchronized server cache.
