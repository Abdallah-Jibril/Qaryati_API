# EDT-10 — Complete Assigned New Village

This PR depends on EDT-06. Merge EDT-06 into develop before merging EDT-10. The branch is based on the EDT-06 commit and reuses `VillageSubmissionService`, Revisor selection, completeness validation, snapshots, review-cycle creation, and audit writing.

## API contract

### Original suggestion evidence on assignment detail

`GET /api/v1/editor/new-village-assignments/{requestId}` retains every existing draft field and `_links`. It adds optional `suggestionEvidence` only when the owned, eligible assignment refers to an accepted `NEW_VILLAGE` visitor suggestion. The list, PATCH response, and submit response do not include it. The detail response remains private and `Cache-Control: no-store`.

`suggestionEvidence` is an object with `suggestionId` (UUID), `arabicName` and `englishName` (strings), `sourceType` (suggestion source enum), `sourceValue` (string), `sourceTitle` (string or null), `locationDescription` (string or null), `latitude` and `longitude` (numbers or null), `explanation` (string or null), `submittedAt` (timestamp), `reviewedAt` (timestamp or null), `visitorDetails` (object or null), and `wikidataEvidence` (object or null). Null fields may be omitted by JSON serialization. `visitorDetails` retains the Visitor `VillageProposal` fields: `nameOrigin`, `elevationMeters`, `landAreaDunams`, `historicalOverview`, `localAuthorityName`, `localAuthorityType`, and `population` (`value`, `referenceYear`). `wikidataEvidence` retains `entityId`, `governorateEntityId`, `retrievedAt`, `latitude`, `longitude`, `elevationMeters`, `landAreaDunams`, and `population`. Its `retrievedAt` is the provider snapshot time, while `submittedAt` and `reviewedAt` belong to the suggestion workflow. All nested fields are nullable where data is unavailable.

Complete example (existing draft fields are abbreviated here; retain their current schema in Apidog):

```json
{"requestId":"00000000-0000-0000-0000-000000000001","villageId":"00000000-0000-0000-0000-000000000002","status":"DRAFT","version":1,"changes":[],"suggestionEvidence":{"suggestionId":"00000000-0000-0000-0000-000000000003","arabicName":"بتير","englishName":"Battir","sourceType":"BOOK","sourceValue":"Village history","submittedAt":"2026-11-30T09:00:00Z","reviewedAt":"2026-11-30T09:30:00Z","visitorDetails":{"historicalOverview":"Visitor account"},"wikidataEvidence":{"entityId":"Q2915285","retrievedAt":"2026-11-30T08:59:00Z","elevationMeters":720}},"_links":{"self":{"href":"/api/v1/editor/new-village-assignments/00000000-0000-0000-0000-000000000001","method":"GET"}}}
```

For partial evidence, keep the original fields and available section; `wikidataEvidence` may be null or omitted when only `visitorDetails` exists, and vice versa. When both sections are absent, the original proposal information still appears. If the eligible original suggestion is absent, `suggestionEvidence` is omitted. Malformed stored JSON is an operational data error; it is not presented as absent evidence.

For Apidog, add an optional `suggestionEvidence` property to the detail response schema with the types above. Add complete, Visitor-only, Wikidata-only, original-fields-only, and omitted examples. Validate each example as JSON against its schema, including Mock Server responses; the prior mock returned `500001` for invalid JSON. Preserve existing `401`, `403`, `404`, `409`, PATCH, and submit definitions. Prepare these changes for review before publishing to the shared Apidog project.

Manual integration on a disposable database: submit a Visitor new-village suggestion with optional details and a Wikidata QID, accept and assign it through the existing Admin flow, then retrieve its detail as the assigned Editor. Compare each section to the stored suggestion and provider snapshot; verify another Editor gets `404`, an Admin gets `403`, and an anonymous request gets `401`. Repeat without provider evidence and with a legacy suggestion. Follow the existing `_links`, save a sourced draft, submit to an eligible Revisor, and verify the draft remains private and citations and audit events follow the existing rules. Do not use shared Neon.

All routes require an authenticated `EDITOR` JWT and scope results to the assigned Editor:

- `GET /api/v1/editor/new-village-assignments`: paginated private list with collection and assignment links.
- `GET /api/v1/editor/new-village-assignments/{requestId}`: owned assignment detail and conditional `update`, `submit`, and `revisors` links.
- `PATCH /api/v1/editor/new-village-assignments/{requestId}`: `SaveVillageDraftRequest` with the current `expectedVersion`, proposed changes, and citations; returns the updated private draft.
- `POST /api/v1/editor/new-village-assignments/{requestId}/submit`: `{"expectedVersion":3,"revisorId":"<eligible-revisor-uuid>"}`; returns `VillageSubmissionResponse` with `PENDING_REVIEW`, increased version, and `submittedAt`.

Errors use `QaryatiProblem`: `400` for malformed requests or incomplete proposals, `401` for missing or invalid authentication, `403` for another role, `404` for missing or unowned assignments, and `409` for stale versions or invalid workflow state. The selected Revisor must be active and unlocked. Submission creates a frozen review cycle and an audit event, while the village remains `DRAFT` and private.

## Isolated acceptance checks

Use a disposable Testcontainers or local test database. Accept a new-village suggestion through the existing Admin flow with Editor A assigned. Confirm A can list and retrieve it, while Editor B cannot. Save a proposed village field and a source citation; confirm optimistic version increment and that the persisted village itself is unchanged. Submit with an eligible Revisor and confirm the selected Revisor sees the review queue item and frozen detail. Repeat with wrong owner, stale version, inactive Revisor, and missing citation. Confirm no public village is exposed.

## Apidog limitation

The prior Local Mock verification returned HTTP 500 with Apidog `500001` (`the response data from Mock is invalid JSON`) for Editor endpoints. Saved examples validated against their schemas, but Mock API tests did not pass. No external Apidog endpoint definitions are changed by this branch.

## Unresolved business rules

The detailed approved Editor PDF is not in this repository. The team must confirm the exact minimum content required for a new village to be considered complete and whether a source note or change reason is mandatory.
