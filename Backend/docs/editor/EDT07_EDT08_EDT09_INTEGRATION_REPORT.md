# EDT-07, EDT-08, EDT-09 integration report

## Overview

The three Editor features are integrated on `integration/editor-edt07-edt08-edt09` at `ae1f98a`. A fresh fetch confirmed `origin/develop` is also `ae1f98a`. The work remains uncommitted. The EDT-10 suggestion evidence implementation and its regression tests remain present.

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
| Instructions | 26788 | 334 | 98.77% |
| Branches | 1695 | 147 | 92.02% |
| Lines | 4546 | 69 | 98.50% |
| Methods | 1043 | 6 | 99.43% |
| Classes | 354 | 0 | 100% |

The real HTTP tests start Spring on a random port with signed staff JWTs and disposable PostgreSQL. They verify feedback and withdrawal, plus EDT-08 Revisor assessment and rejection, Editor correction and resubmission, a second cycle, preserved first-cycle citation assessment and snapshot, reset current citation state, unchanged published content, owner masking (404), role denial (403), stale/repeated requests (409), audit counts, and conditional links. Initial draft creation and submission use application services to isolate the subsequent HTTP workflow. EDT-10 suggestion evidence regression tests passed as part of the full suite.

## Code Quality

`git diff --check` passed. Local review covered ownership, lock order, optimistic versions, transaction boundaries, audit rollback, SQL migration constraints, conditional HATEOAS links, and EDT-10 overlap. No remote SonarCloud analysis or Quality Gate result was available; those remain remote checks.

## Checklist

- [x] EDT-07/08/09 integration and EDT-10 regression suite
- [x] Disposable PostgreSQL migration and workflow tests
- [x] Current Apidog endpoint definitions and local mock HTTP verification; see [Apidog verification](EDT07_EDT08_EDT09_APIDOG_VERIFICATION.md)
- [x] Full Maven verification and measured JaCoCo report
- [ ] Abdullah's migration review and approved deployment
- [ ] Remote SonarCloud analysis and Quality Gate
- [ ] Commit, push, and pull request after approval

## Notes

A **combined PR** is recommended: the three features share V13, the citation history writer, and conditional navigation. Separate PRs would require coordinated stacked changes and a single owner for V13.

### Contract decisions requested from the API owner

| Preliminary wording | Established behavior and evidence | Recommended decision |
| --- | --- | --- |
| A rejected `NEW_VILLAGE` assignment returns to `DRAFT`. | `ReviewRejectionService` calls `VillageContentRequest.recordRejection()`, which sets `REJECTED` for both request types; Editor assignment list/detail/PATCH and resubmission explicitly support `REJECTED`. V13 review history also records the rejection. | Keep `REJECTED` as the review outcome and correct the preliminary wording. If the product requires `DRAFT`, define a separate transition and its effects on feedback, links, queues, and audit in a later cross-team change. |
| EDT-08 resubmit accepts `editorNote`. | The established request accepts only `expectedVersion` and `revisorId`; correction content and sources are supplied through PATCH. No field, audit rule, or response contract defines where `editorNote` persists. Unknown fields return 400 and Apidog documents that behavior. | Confirm the two-field resubmit contract. If a note is required, specify storage, validation, audit/history visibility, and backward compatibility before implementation. |

No authoritative use-case source file was present in this worktree; the preliminary wording above comes from the existing EDT-07/08 feature notes. No production behavior was changed on that basis.
