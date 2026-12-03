# EDT-07, EDT-08, EDT-09 integration report

## Overview

EDT-07/08/09 were merged through PR #61, and the Editor workflow was updated through PR #62. This report accompanies an uncommitted conditional-link follow-up on `feature/editor-conditional-resubmit-hateoas`, based on `develop` at `a588c65`. EDT-10 suggestion evidence remains present.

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
| Integration `mvnw.cmd clean verify` | 960 | 0 | 0 | 0 | BUILD SUCCESS |
| Real HTTP `EditorWorkflowHttpTest` (included above) | 2 | 0 | 0 | 0 | Passed against disposable PostgreSQL |
| V13 upgrade/immutability test (included above) | 1 | 0 | 0 | 0 | Passed against disposable PostgreSQL |

| JaCoCo metric | Covered | Missed | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 27330 | 338 | 98.78% |
| Branches | 1726 | 152 | 91.91% |
| Lines | 4611 | 70 | 98.50% |
| Methods | 1059 | 6 | 99.44% |
| Classes | 359 | 0 | 100% |

The real HTTP tests start Spring on a random port with signed staff JWTs and disposable PostgreSQL. They verify feedback and withdrawal, plus EDT-08 assessment and rejection, correction and resubmission, a second cycle, preserved first-cycle citation assessment and snapshot, unchanged published content, ownership and stale-version errors, audit counts, and links. Manual integration additionally verified that `UPDATE_VILLAGE` has no `resubmit` link before correction, gains `resubmit` and `revisors` after correction, executes the link, and can then be withdrawn to `DRAFT` at version 10. `NEW_VILLAGE` conditional links passed automated tests but were not manually tested. EDT-10 suggestion evidence regression tests passed.

## Code Quality

The last verified SonarCloud result applies to the earlier PR #61 commit: Quality Gate passed, 0 new issues, 0 accepted issues, 0 security hotspots, 96.8% **new-code** coverage, and 0.0% duplication. It is separate from **overall local JaCoCo** coverage. This follow-up has not been pushed or analyzed remotely.

## Checklist

- [x] EDT-07/08/09 integration and EDT-10 regression suite
- [x] Disposable PostgreSQL migration and workflow tests
- [x] Current Apidog endpoint definitions and local mock HTTP verification; see [Apidog verification](EDT07_EDT08_EDT09_APIDOG_VERIFICATION.md)
- [x] Full Maven verification and measured JaCoCo report
- [x] Abdullah's conditional V13 approval recorded
- [ ] Abdullah's final compatibility and database-safety checks, backup, and approved V13 deployment
- [ ] Remote SonarCloud analysis for the next pushed commit
- [x] PR #61 and PR #62 merged into `develop`
- [ ] Commit, push, and open a new conditional-link follow-up PR after approval

## Notes

The follow-up PR contains only conditional navigation and supporting tests/documentation. The shared V13 migration and original Editor workflow were merged previously.

### Confirmed API decisions

| Decision | Implementation and documentation check |
| --- | --- |
| Rejected `UPDATE_VILLAGE` and `NEW_VILLAGE` requests remain `REJECTED`. | Revisor rejection sets `REJECTED` for both types; owner-scoped detail and correction paths accept that state. |
| Editor reviews feedback, corrects, and resubmits the same request ID. | EDT-07 feedback links to correction; EDT-08 PATCH and resubmit retain the original ID and create the next review cycle. |
| Prior decisions and assessments remain preserved. | Review cycles and V13 assessment rows remain immutable; the real HTTP and PostgreSQL tests verify first-cycle history after resubmission. |
| Resubmit accepts `expectedVersion` and `revisorId` only. | Java request DTO and published Apidog schema have exactly these two required fields; unknown fields return 400. `editorNote` is not introduced. |

The API owner resolved the earlier preliminary wording. The conditional resubmit HATEOAS link is now implemented locally for eligible corrected rejected detail responses for both request types. APIDOG EDT-04 and EDT-10 documentation and Editor-owned nullable citation fields were updated on the main project branch; EDT-07 remains `designing` and EDT-08/09 remain `testing`. Revisor-owned `SourceCitationSnapshot` still describes `pageFrom`, `pageTo`, and `sectionLabel` instead of the Java `pageNumber` and `sectionName`; it was not modified. Abdullah's final V13 target checks and Neon deployment remain pending.
