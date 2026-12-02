# EDT-07, EDT-08, EDT-09 integration report

## Overview

The three Editor features are integrated and pushed on `integration/editor-edt07-edt08-edt09`. The integration commit is `62aae908ba32ba2c35e84a25b84673a87b3deefc`, based on develop commit `ae1f98a`. The EDT-10 suggestion evidence implementation and its regression tests remain present.

## Implemented Features

| Feature | Result |
| --- | --- |
| EDT-07 | Owned, read-only feedback for current and historical review cycles, including decisions, reviewer details, immutable citation assessments, and a legacy completeness marker. |
| EDT-08 | Correction of rejected update/new-village requests and resubmission of the same request into a new review cycle with version checks and preserved history. |
| EDT-09 | Withdrawal of an undecided submission, including one with partial assessment, back to draft with version increment, audit reason, and preserved withdrawn cycle. |

## API Contract

| Method | Endpoint | Success | Error statuses |
| --- | --- | ---: | --- |
| GET | `/api/v1/editor/submissions/{submissionId}/review` | 200 | 400, 401, 403, 404 |
| POST | `/api/v1/editor/submissions/{submissionId}/resubmit` | 200 | 400, 401, 403, 404, 409 |
| POST | `/api/v1/editor/submissions/{submissionId}/withdraw` | 200 | 400, 401, 403, 404, 409 |

## Business Rules & Data Integrity

The shared V13 migration is present exactly once. Review cycles and per-cycle citation assessments preserve decisions and snapshots; legacy cycles explicitly report potentially incomplete assessment history. Resubmission and withdrawal require the current version and permitted state. Request, cycle, and citation writes use coordinated locks and transactions; audit writes participate in the state-changing transaction. V1–V12 were not modified. No shared database was accessed. See [V13 deployment report](V13_DATABASE_CHANGE_REPORT.md).

## Testing & Verification

| Verification | Tests | Failures | Errors | Skipped | Result |
| --- | ---: | ---: | ---: | ---: | --- |
| Integration `mvnw.cmd clean verify` | 952 | 0 | 0 | 0 | BUILD SUCCESS |
| Real HTTP `EditorWorkflowHttpTest` (included above) | 2 | 0 | 0 | 0 | Passed against disposable PostgreSQL |
| V13 upgrade/immutability test (included above) | 1 | 0 | 0 | 0 | Passed against disposable PostgreSQL |

| JaCoCo metric | Covered | Missed | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 26804 | 334 | 98.77% |
| Branches | 1695 | 147 | 92.02% |
| Lines | 4551 | 69 | 98.51% |
| Methods | 1046 | 6 | 99.43% |
| Classes | 354 | 0 | 100% |

The real HTTP tests start Spring on a random port with signed staff JWTs and disposable PostgreSQL. They verify feedback and withdrawal, plus EDT-08 Revisor assessment and rejection, Editor correction and resubmission, a second cycle, preserved first-cycle citation assessment and snapshot, reset current citation state, unchanged published content, owner masking (404), role denial (403), stale/repeated requests (409), audit counts, and conditional links. Initial draft creation and submission use application services to isolate the subsequent HTTP workflow. EDT-10 suggestion evidence regression tests passed as part of the full suite.

## Code Quality

`git diff --check` passed. Local review covered ownership, lock order, optimistic versions, transaction boundaries, audit rollback, SQL migration constraints, conditional HATEOAS links, and EDT-10 overlap. SonarCloud's PR #61 analysis at commit `110b652` reported a passing Quality Gate with 25 new issues, 0 accepted issues, 0 security hotspots, 97.3% new-code coverage, and 0.0% new-code duplication. All 25 issue locations were retrieved through the authenticated API and addressed locally: S1192 (7), S3776 (2), S6213 (1), S5961 (1), S5778 (12), and S7467 (2). The fixes preserve the API and state transitions. Remote reanalysis against these edits remains pending because they have not been committed or pushed.

## Checklist

- [x] EDT-07/08/09 integration and EDT-10 regression suite
- [x] Disposable PostgreSQL migration and workflow tests
- [x] Current Apidog endpoint definitions and local mock HTTP verification; see [Apidog verification](EDT07_EDT08_EDT09_APIDOG_VERIFICATION.md)
- [x] Full Maven verification and measured JaCoCo report
- [x] Abdullah's conditional V13 approval recorded
- [ ] Abdullah's final compatibility and database-safety checks, backup, and approved V13 deployment
- [ ] Remote SonarCloud analysis and Quality Gate
- [x] Integration branch committed and pushed for review
- [ ] Pull request creation and merge

## Notes

A **combined PR** is recommended: the three features share V13, the citation history writer, and conditional navigation. Separate PRs would require coordinated stacked changes and a single owner for V13.

### Confirmed API decisions

| Decision | Implementation and documentation check |
| --- | --- |
| Rejected `UPDATE_VILLAGE` and `NEW_VILLAGE` requests remain `REJECTED`. | Revisor rejection sets `REJECTED` for both types; owner-scoped detail and correction paths accept that state. |
| Editor reviews feedback, corrects, and resubmits the same request ID. | EDT-07 feedback links to correction; EDT-08 PATCH and resubmit retain the original ID and create the next review cycle. |
| Prior decisions and assessments remain preserved. | Review cycles and V13 assessment rows remain immutable; the real HTTP and PostgreSQL tests verify first-cycle history after resubmission. |
| Resubmit accepts `expectedVersion` and `revisorId` only. | Java request DTO and published Apidog schema have exactly these two required fields; unknown fields return 400. `editorNote` is not introduced. |

The API owner has resolved the earlier preliminary wording. No production change was required. Abdullah's conditional V13 approval does not authorize migration on shared Neon; see the deployment preflight in the database report.
