# EDT-07 — Review Feedback: APIDOG contract and manual guide

## Endpoint

| Method | Path | Authentication | Description |
|---|---|---|---|
| GET | `/api/v1/editor/submissions/{submissionId}/review` | Bearer JWT with `EDITOR` role | Read the owner's current review and all earlier cycles, newest first. |

`submissionId` is a required UUID path parameter. There is no query parameter or request body. `Authorization: Bearer {{editorAccessToken}}` is required. The success response sets `Cache-Control: no-store`. The endpoint does not write audit records or change content.

### 200 response

```json
{
  "submissionId": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
  "status": "REJECTED",
  "version": 4,
  "currentReviewCycle": 2,
  "reviewCycles": [
    {
      "reviewCycleId": "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
      "revision": 2,
      "status": "REJECTED",
      "decision": "REJECTED",
      "reviewComment": "أرفق مصدراً موثوقاً للتاريخ المقترح",
      "submittedAt": "2026-10-02T10:00:00Z",
      "reviewedAt": "2026-10-03T10:20:00Z",
      "withdrawnAt": null,
      "assessmentHistoryComplete": true,
      "citationAssessments": [
        {
          "citationId": "eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee",
          "sourceId": "ffffffff-ffff-4fff-8fff-ffffffffffff",
          "evidenceStatus": "REJECTED",
          "assessmentNote": "Source is unreliable",
          "assessedBy": "cccccccc-cccc-4ccc-8ccc-cccccccccccc",
          "assessedAt": "2026-10-03T09:45:00Z",
          "citationSnapshot": {"referenceNote": "page 12"},
          "sourceSnapshot": {"title": "Book"}
        }
      ],
      "reviewer": {
        "id": "cccccccc-cccc-4ccc-8ccc-cccccccccccc",
        "fullName": "مراجع المثال"
      }
    }
  ],
  "_links": {
    "self": {
      "href": "/api/v1/editor/submissions/aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa/review",
      "method": "GET"
    },
    "correct": {
      "href": "/api/v1/editor/drafts/aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
      "method": "GET"
    }
  }
}
```

`status` is the request status (`PENDING_REVIEW`, `REJECTED`, `APPROVED`, or `DRAFT` after a withdrawal). Each cycle status is `IN_REVIEW`, `APPROVED`, `REJECTED`, or `WITHDRAWN`. `decision` is `APPROVED`, `REJECTED`, or null; `reviewComment` and `reviewedAt` are nullable for undecided cycles, and approval comments are optional. `withdrawnAt` is nonnull only for a withdrawn cycle. `citationAssessments` contains the immutable assessment rows saved for that cycle, including frozen citation/source JSON objects. `assessmentHistoryComplete=false` means older assessment records may be missing; an empty list is **not evidence that no assessment took place**. `reviewCycles` contains the current cycle and earlier cycles, sorted by `revision` descending. IDs use UUID format, timestamps use ISO 8601 UTC, and `version` is a nonnegative integer. `_links.self` is always present. Rejected requests also expose `correct` (GET the owned proposal); pending requests with an undecided `IN_REVIEW` cycle expose `withdraw` (POST); withdrawn requests in `DRAFT` expose `draft` (GET). The draft path follows the request type.

| Status | Condition | Response |
|---|---|---|
| 200 | Owned submission with at least one review cycle | Schema above |
| 400 | Invalid UUID path | Shared `QaryatiProblem` validation response |
| 401 | Missing or invalid token | Shared `QaryatiProblem` authentication response |
| 403 | Valid staff token with a role other than `EDITOR` | Shared `QaryatiProblem` authorization response |
| 404 | Missing, nonowned, or never submitted request | Shared `QaryatiProblem`, `QRY-EDT-404` |

The PDF's numeric ID and `403` for nonowner are preliminary examples. This implementation follows the current UUID schema and existing Editor request policy, which returns `404` for nonowned resources to conceal their existence.

### Error examples

All errors use `application/json` and the shared `QaryatiProblem` shape. `timestamp`, `correlationId`, and `instance` are generated per request; `fieldErrors` is omitted when empty. The examples below use placeholders for those dynamic values.

| HTTP | `errorCode` | `type` | `detail` |
|---|---|---|---|
| 400 | `QRY-VAL-001` | `https://api.qaryati.ps/problems/validation-error` | `The provided parameter has an invalid value.` |
| 401 | `QRY-AUTH-004` | `https://api.qaryati.ps/problems/authentication-required` | `A valid Bearer access token is required.` |
| 403 | `QRY-AUTH-005` | `https://api.qaryati.ps/problems/admin-access-required` | `You do not have permission to access this resource.` |
| 404 | `QRY-EDT-404` | `https://api.qaryati.ps/problems/editor-draft` | `The requested resource was not found.` |

The inherited 403 problem URI contains `admin-access-required`, even though this endpoint requires `EDITOR`; documenting it here records current shared behavior and does not redefine it. A missing token also returns `WWW-Authenticate: Bearer`.

```json
{
  "type": "https://api.qaryati.ps/problems/editor-draft",
  "title": "Not Found",
  "status": 404,
  "detail": "The requested resource was not found.",
  "instance": "/api/v1/editor/submissions/aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa/review",
  "errorCode": "QRY-EDT-404",
  "timestamp": "2026-12-02T09:00:00Z",
  "correlationId": "example-correlation-id"
}
```

## Local Mock configuration

Configure the success scenario with an APIDOG script that reads the `submissionId` path parameter and substitutes it into `submissionId` and every link. Define `REJECTED`, `APPROVED`, `IN_REVIEW`, and `WITHDRAWN` scenarios separately; use null decision, comment, and reviewedAt for undecided cycles. Apply the conditional links described above. Configure the error scenarios with their respective status codes and shared problem schema. Do not set a static expectation that overrides the dynamic script. Test with two UUIDs, verify the returned IDs and links, validate JSON and Arabic text, and validate each response against its saved schema. The active Local Mock URL must be checked in APIDOG before requests. Mock responses do not establish backend authorization or lifecycle correctness.

The local endpoint payload is [EDT07_APIDOG_ENDPOINT.json](EDT07_APIDOG_ENDPOINT.json). It contains five response schemas and nine response examples (five success, including a legacy cycle, and four errors). Its success mock script accepts `mockStatus` as a **mock-only** request parameter; it is not a backend query parameter. Send one of `REJECTED`, `APPROVED`, `IN_REVIEW`, or `WITHDRAWN` while testing the mock. Do not send `mockStatus` to the backend. The script substitutes the UUID into `submissionId`, `self`, `correct`, `withdraw`, or `draft` as applicable. It also builds error bodies using the selected 400/401/403/404 mock response code and the request UUID. `version=4` and `currentReviewCycle=1` are scenario fixtures, not a live version calculation. The live mock script emits an empty assessment list with `assessmentHistoryComplete=true`; the separate multi-cycle response example demonstrates a legacy cycle with `false`. Neither mock verifies historical persistence.

| Mock scenario | Request variation | Expected status/body and links |
|---|---|---|
| Rejected | `mockStatus=REJECTED` | 200; required rejection comment and `reviewedAt`; `self`, `correct` |
| Approved | `mockStatus=APPROVED` | 200; nullable comment and nonnull `reviewedAt`; `self` |
| Pending | `mockStatus=IN_REVIEW` | 200; null decision/comment/reviewedAt; `self`, `withdraw` |
| Withdrawn | `mockStatus=WITHDRAWN` | 200; request status `DRAFT`, null decision/reviewedAt, nonnull `withdrawnAt`; `self`, `draft` |
| Invalid UUID | Mock 400 response selection | Shared validation problem; no response body data from the success script |
| No authentication | Mock 401 response selection | Shared authentication problem; backend alone verifies token enforcement |
| Wrong role | Mock 403 response selection | Shared authorization problem; backend alone verifies role enforcement |
| Missing or nonowned | Mock 404 response selection | Shared draft problem; backend alone verifies ownership |

Use at least `aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa` and `dddddddd-dddd-4ddd-8ddd-dddddddddddd` as test identifiers. The endpoint is published in APIDOG project 1400042 as ID 47915395 with five response schemas, nine validated examples, and five conditional mock expectations. The active Local Mock URL is `http://127.0.0.1:3658/mock/1400042`; the current local mock returned HTTP 200 for this route on 2026-12-02.

## Manual integration sequence

Use a disposable test environment and backend separate from the ongoing EDT-10 worktree and database. Set `{{baseUrl}}`, `{{editorAccessToken}}`, `{{otherEditorAccessToken}}`, `{{revisorAccessToken}}`, and `{{submissionId}}` in a private APIDOG environment. Do not store real tokens in this guide.

1. Prepare an owned draft with a cited change using EDT-04. Read `GET /api/v1/editor/drafts/{{draftId}}` and capture `version`. Submit through `POST /api/v1/editor/drafts/{{draftId}}/submit` with `{"expectedVersion":{{version}},"revisorId":"{{revisorId}}"}`. Expect 200 and capture `submissionId`.
2. As the assigned Revisor, read `GET /api/v1/revisor/review-requests/{{submissionId}}` and capture `reviewCycleId`. Reject through `PATCH /api/v1/revisor/review-requests/{{submissionId}}/reject` with `{"reviewCycleId":"{{reviewCycleId}}","reviewComment":"Attach a reliable source"}`. Expect 200 and `status=REJECTED`. These setup operations write to the disposable database and require manual test authorization.
3. Call `GET {{baseUrl}}/api/v1/editor/submissions/{{submissionId}}/review` with the owner token. Expect 200, `status=REJECTED`, the current cycle's `decision=REJECTED`, the exact comment, nonnull `reviewedAt`, reviewer information, and a relative `self` GET link containing the captured UUID.
4. After EDT-08 resubmission and another decision, repeat the GET. Expect `currentReviewCycle=2`, two cycles in descending order, and unchanged first-cycle feedback. After an eligible EDT-09 withdrawal, expect the withdrawn cycle to remain in history with null decision and reviewedAt.
5. Call with the other Editor token and a nonexistent UUID. Both must return 404. Call without a token (401), with the Revisor token (403), and with an invalid UUID (400).
6. Compare request, review-cycle, citation, audit-log, and published-village row counts and values before and after GET. They must remain unchanged.

For this GET, the exact request body is empty. The required path variable is `{{submissionId}}`; the required request header is `Authorization: Bearer {{editorAccessToken}}`. Record the response `version`, `currentReviewCycle`, each `reviewCycleId`, and the `_links` relations after every call. The rejection setup and later resubmission/withdrawal are database-writing operations and require separate authorization before manual execution.

Historical citation assessment details come only from `review_cycle_citation_assessments`, never from mutable current citation rows. The new table and `review_cycles.assessment_history_complete` are supplied by the local proposed V13 migration, which is not yet deployed to shared databases and requires Abdullah's review. A legacy cycle can report `assessmentHistoryComplete=false` and an empty list without claiming no prior assessment.

The `correct` link on a rejected request depends on EDT-08's draft detail changes. The standalone EDT-07 worktree does not include those changes; verify this link against the combined implementation before release. The NEW_VILLAGE correction path follows the current team's REJECTED lifecycle, whose wording conflicts with a preliminary EDT-10 PDF example.

The newly fetched `origin/develop` at `ae1f98a3ec00a29d174af824120746273416b128` adds EDT-10 suggestion evidence reading in assigned new-village flows. It does not add durable historical citation assessment fields to review-cycle snapshots or alter this feedback contract. This EDT-07 worktree remains at the earlier verified baseline; no Git synchronization occurred here.
