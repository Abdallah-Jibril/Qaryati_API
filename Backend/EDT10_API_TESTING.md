# EDT-10 — Complete Assigned New Village

This PR depends on EDT-06. Merge EDT-06 into develop before merging EDT-10. The branch is based on the EDT-06 commit and reuses `VillageSubmissionService`, Revisor selection, completeness validation, snapshots, review-cycle creation, and audit writing.

## API contract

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
