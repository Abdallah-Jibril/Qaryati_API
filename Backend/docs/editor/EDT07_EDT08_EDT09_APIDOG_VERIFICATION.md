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

Final documentation review: the three remote endpoints still have Editor Bearer authentication, required UUID `submissionId` path parameters, the documented response codes above, valid JSON response examples (9 each), and enabled mock scripts. EDT-08 has only required `expectedVersion` and `revisorId`; EDT-09 has required `reason` (nonblank, maximum 2000) and `expectedVersion`. EDT-07 has no body. Publication status is `designing` for EDT-07 and `testing` for EDT-08/09; none was promoted to `released`.

EDT-04 endpoints 46414067 (PATCH), 46415011 (GET detail), and 46416545 (GET list), plus EDT-10 endpoints 47773232 (GET detail), 47773233 (PATCH), and 47773258 (GET list), now describe rejected requests and the conditional detail-only `resubmit`/`revisors` links. Their response status schemas permit `DRAFT` and `REJECTED`; the two PATCH request schemas mark `pageNumber` and `sectionName` optional and nullable. The shared Editor `VillageDraftResponse` schema already permits null for those fields. Existing EDT-10 `suggestionEvidence` and other links were retained. Stale references to a missing `Backend/NAVIGATION_LINKS.md` were removed from EDT-10 descriptions. Response examples were read back after update: EDT-04 PATCH 8, EDT-04 GET detail 9, EDT-04 list 7, EDT-10 GET detail 13, EDT-10 PATCH 9, EDT-10 list 6. The EDT-04 examples were recreated after the endpoint update cleared their previous examples; the new examples include corrected rejected requests and status-specific error codes.

All four updated detail/PATCH mock scripts passed JavaScript syntax checks. The active Local Mock returned HTTP 200 and a `resubmit` link for corrected `UPDATE_VILLAGE` and `NEW_VILLAGE` detail scenarios (`mockStatus=REJECTED&mockCorrected=true`). The pre-correction `UPDATE_VILLAGE` mock omitted `resubmit`; the NEW_VILLAGE scenario retained `suggestionEvidence`. These two parameters select **mock-only** scenarios and must not be sent to the backend. A PATCH mock also returned the conditional links; these mock fixtures do not establish database eligibility or persistence.

Revisor-owned schema `19081237` (`SourceCitationSnapshot`) still requires `pageFrom`, `pageTo`, and `sectionLabel`, while the Java snapshot record exposes `pageNumber` and `sectionName`. This is a Revisor API-owner discrepancy and was not edited.

On 2026-12-02, EDT-08 endpoint 47915454 was read back and its description was updated to reflect the confirmed contract: both request types remain `REJECTED` until correction and resubmission; `editorNote` is not accepted. The complete existing request-body definition was preserved, schema validation passed before update, and a second readback confirmed exactly the required `expectedVersion` and `revisorId` fields. EDT-07 and EDT-09 required no remote contract changes. Endpoint statuses remain `designing` for EDT-07 and `testing` for EDT-08/09. Promote those statuses only after the team's release review.
