# EDT-07/08/09 Apidog verification

The Editor workspace reads the authenticated editor's submitted requests through
`GET /api/v1/editor/submissions?page=0&size=20`. In Apidog, use **List My Submissions**
(endpoint `47973109`) with the Editor token populated by Staff Login.
Follow the returned `_links.review` to read the selected review. For local integration
testing, submit an owned draft, open its current review, and use the returned version
when withdrawing or when re-submitting a corrected rejected draft. The application
returns `403` for non-editor staff and excludes submissions owned by other editors
from the list.

Verified 2026-12-02 against Apidog project **Qaryati API** (`1400042`), main branch, using Apidog CLI 2.2.12.

| Use case | Method and path | Endpoint ID | Responses documented | Mock expectations |
| --- | --- | ---: | --- | ---: |
| EDT-07 | `GET /api/v1/editor/submissions/{submissionId}/review` | 47915395 | 200, 400, 401, 403, 404 | 5 |
| EDT-08 | `POST /api/v1/editor/submissions/{submissionId}/resubmit` | 47915454 | 200, 400, 401, 403, 404, 409 | 9 |
| EDT-09 | `POST /api/v1/editor/submissions/{submissionId}/withdraw` | 47915455 | 200, 400, 401, 403, 404, 409 | 8 |

All three published endpoint definitions include Editor bearer authentication, UUID path parameters, response schemas, response examples, conditional HATEOAS links, and enabled mock scripts. EDT-08 documents required `expectedVersion` and `revisorId` only; EDT-09 documents required `reason` (nonblank, maximum 2000 characters) and `expectedVersion`. EDT-07 is read-only and has no request body. The remote EDT-09 definition has a fuller description than the earlier local worktree JSON; the remote definition should be retained.

The current **Local Mock** environment (`6887695`) specifies `http://127.0.0.1:3658/mock/1400042`. Using that exact base URL returned HTTP 200 for GET review, POST resubmit, and POST withdraw. Additional mock checks returned `PENDING_REVIEW` with only `self` and `withdraw` links for `mockStatus=IN_REVIEW`, and a NEW_VILLAGE draft link to `/api/v1/editor/new-village-assignments/{submissionId}` for `mockType=NEW_VILLAGE`. The earlier 404 was caused by use of a different mock URL. These calls verify the local Apidog mock, not the application or database.

On 2026-12-02, EDT-08 endpoint 47915454 was read back and its description was updated to reflect the confirmed contract: both request types remain `REJECTED` until correction and resubmission; `editorNote` is not accepted. The complete existing request-body definition was preserved, schema validation passed before update, and a second readback confirmed exactly the required `expectedVersion` and `revisorId` fields. EDT-07 and EDT-09 required no remote contract changes. Endpoint statuses remain `designing` for EDT-07 and `testing` for EDT-08/09. Promote those statuses only after the team's release review.
