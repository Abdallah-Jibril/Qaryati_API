# EDT-07 â€” Manual APIDOG verification

Run only against a disposable backend and isolated PostgreSQL database with official Flyway V1â€“V13. Do not use Neon, the running EDT-10 backend, or its database. Keep real JWTs in a private APIDOG environment, never in exported examples. Set `baseUrl`, `editorToken`, `otherEditorToken`, `revisorToken`, `revisorId`, `villageId`, `sourceId`, `submissionId`, and `expectedVersion`.

## Prepare a two-cycle request

1. Authenticate as an Editor and create an `UPDATE_VILLAGE` draft using `PATCH /api/v1/editor/villages/{{villageId}}` with `{"changes":[{"targetType":"VILLAGE","targetId":"{{villageId}}","fieldName":"englishName","newValue":"Corrected name","citations":[{"sourceId":"{{sourceId}}","referenceNote":"Publisher, p. 12"}]}]}`. Capture `requestId` as `submissionId` and its returned `version`. For creation, omit both `requestId` and `expectedVersion`. Alternatively use an assigned `NEW_VILLAGE` request and its EDT-10 PATCH route; preserve the same request ID.
2. Submit with `POST /api/v1/editor/drafts/{{submissionId}}/submit` for UPDATE_VILLAGE, or `POST /api/v1/editor/new-village-assignments/{{submissionId}}/submit` for NEW_VILLAGE. Body: `{"expectedVersion":{{expectedVersion}},"revisorId":"{{revisorId}}"}`. Expect 200 and capture the version.
3. As the assigned Revisor, call `GET /api/v1/revisor/review-requests/{{submissionId}}` and capture `reviewCycleId` and a citation ID. Assess it with `PUT /api/v1/revisor/source-citations/{{citationId}}/assessment` and `{"evidenceStatus":"REJECTED","assessmentNote":"The cited page does not support the claim"}`. Reject with `PATCH /api/v1/revisor/review-requests/{{submissionId}}/reject` and `{"reviewCycleId":"{{reviewCycleId}}","reviewComment":"Correct the source reference"}`. Expect 200 for each successful operation; capture decision, comment, reviewer and timestamps.
4. Correct and resubmit using EDT-08. Repeat one citation assessment and a decision in the second cycle. This setup writes only to the disposable database.

## Verify feedback

Before submitting either draft type, check its GET detail and the matching editor list (`/api/v1/editor/drafts` or `/api/v1/editor/new-village-assignments`). Each owned draft includes `village` with `arabicName`, `englishName`, `governorateId`, `locationDescription`, `latitude`, and `longitude`. Optional location values can be null. For a new-village assignment, check that the detail retains the original `suggestionEvidence` when available. In the editor workspace, confirm that the list shows the village name and that the detail separates the recorded village context from the visitor's source and proposal. In the revisor workspace, confirm that the village's two names and review cycle appear above the submitted changes and that resolved source titles are visible.

Call `GET {{baseUrl}}/api/v1/editor/submissions/{{submissionId}}/review` with `Authorization: Bearer {{editorToken}}`; there is no body or query parameter. Expect 200, `Cache-Control: no-store`, the same submission ID, current request status and version, `currentReviewCycle=2`, and `reviewCycles` sorted newest first. Each decided cycle must preserve its decision, exact comment, reviewer identity, `submittedAt`, `reviewedAt`, frozen citation/source JSON, assessment note/status/assessor/time, and immutable `reviewCycleId`. New V13 cycles report `assessmentHistoryComplete=true`. Older cycles without complete recorded evidence report `false`; an empty array there does not prove no assessment occurred.

Check `_links.self` as relative GET path with the captured UUID. For an eligible rejected request, check `correct`; for an undecided pending cycle, check `withdraw`; for a withdrawn draft, check `draft` with the route for its request type. Ineligible actions must be absent. Repeat the GET and confirm no request, cycle, citation, audit, or published village row changes.

## Negative cases

Use no token (401), a Revisor token (403), another Editor token (404), unknown valid UUID (404), and malformed UUID (400). A request never submitted also returns 404. Validate the shared `QaryatiProblem` body and no sensitive owner details. Verify the owner can still see every earlier cycle after correction, resubmission, or withdrawal.

## Local Mock

APIDOG project 1400042, endpoint 47915395. `mockScenario=success` selects the 200 expectation and `mockStatus=REJECTED|APPROVED|IN_REVIEW|WITHDRAWN` selects the scripted state. Error expectations use `mockScenario=bad-request|unauthenticated|wrong-role|missing-or-unowned`. Test two UUIDs and validate every body against the saved response schema. The current local mock at `http://127.0.0.1:3658/mock/1400042` returned HTTP 200 for this route on 2026-12-02. Mock responses never verify backend authorization or persistence.
