# Overview

Integrates EDT-07 review feedback, EDT-08 rejected-change correction and resubmission, and EDT-09 pending-submission withdrawal on the current develop baseline, while preserving EDT-10 suggestion evidence.

# Implemented Features

- Owner-scoped current and historical review feedback, including immutable per-cycle citation assessments and a legacy completeness marker.
- Correction of rejected UPDATE_VILLAGE and assigned NEW_VILLAGE requests; resubmission retains the request ID and creates a new review cycle.
- Withdrawal of an undecided pending submission, including after partial citation assessment, back to an editable draft with an audit reason.
- Conditional Editor HATEOAS links for the permitted state transitions.

# API Contract

| Method | Path | Success | Errors |
| --- | --- | ---: | --- |
| GET | `/api/v1/editor/submissions/{submissionId}/review` | 200 | 400, 401, 403, 404 |
| POST | `/api/v1/editor/submissions/{submissionId}/resubmit` | 200 | 400, 401, 403, 404, 409 |
| POST | `/api/v1/editor/submissions/{submissionId}/withdraw` | 200 | 400, 401, 403, 404, 409 |

# Business Rules & Data Integrity

- V13 is the only new migration. It adds immutable review-cycle citation assessment history; pre-V13 cycles are marked as potentially incomplete. V1–V12 are unchanged.
- Review decisions, snapshots, assessor identities, notes, and timestamps survive correction, resubmission, and withdrawal. Legacy assessed citations lacking durable history are blocked from destructive reset.
- Owner and role checks, optimistic versions, lock order, and transactions protect state changes and audit consistency. Published village content is unchanged until Revisor approval.
- Abdullah has conditionally approved V13. Deployment remains gated on his final compatibility and database-safety checks, backup, and approved migration schedule. During application rollback, older versions must pause citation assessment and resubmission writes because they do not populate history.
- Confirmed contract: both `UPDATE_VILLAGE` and `NEW_VILLAGE` remain `REJECTED` after Revisor rejection; the Editor views feedback, corrects the same request, and resubmits its original ID into a new cycle. Resubmit accepts only `expectedVersion` and `revisorId`; `editorNote` is not part of the API.

# Testing & Verification

| Check | Tests | Failures | Errors | Skipped | Result |
| --- | ---: | ---: | ---: | ---: | --- |
| Integration `mvnw.cmd clean verify` | 952 | 0 | 0 | 0 | BUILD SUCCESS |
| Real HTTP workflow tests, included above | 2 | 0 | 0 | 0 | Passed on disposable PostgreSQL |
| V13 upgrade/immutability test, included above | 1 | 0 | 0 | 0 | Passed on disposable PostgreSQL |

| JaCoCo | Covered | Total | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 26804 | 27138 | 98.77% |
| Branches | 1695 | 1842 | 92.02% |
| Lines | 4551 | 4620 | 98.51% |
| Methods | 1046 | 1052 | 99.43% |
| Classes | 354 | 354 | 100% |

Real HTTP tests use a random local server port, signed staff JWTs, and disposable PostgreSQL. The EDT-08 path verifies assessment, rejection, correction, resubmission, a second review cycle, historical assessment and snapshot preservation, 403/404/409 outcomes, audit rows, and links. The EDT-07/09 path verifies feedback, withdrawal, audit, and authorization. EDT-10 suggestion evidence regression tests passed in the full suite. Apidog's published endpoints and current local mocks returned HTTP 200 for all three routes.

# Code Quality

Local review covered transaction boundaries, ownership, concurrency, version checks, SQL constraints, null handling, and conditional links. `git diff --check` passes. SonarCloud PR #61's previous analysis at `110b652` passed its Quality Gate but reported 25 new issues. All 25 were retrieved and addressed locally: S1192 (7), S3776 (2), S6213 (1), S5961 (1), S5778 (12), and S7467 (2). Remote reanalysis of these unpushed fixes remains pending; zero new issues is not yet claimed.

# Checklist

- [x] Integrated EDT-07, EDT-08, EDT-09 and retained EDT-10 behavior
- [x] Full Maven verification with zero failures, errors, or skips
- [x] Disposable PostgreSQL migration and real HTTP workflow tests
- [x] Published Apidog contracts and current local mock verification
- [x] API-owner confirmation of the rejected-request lifecycle and two-field resubmit contract
- [x] Abdullah's conditional V13 approval recorded
- [ ] Abdullah's final compatibility and database-safety checks, backup, and approved V13 deployment
- [ ] Commit and push the local Sonar fixes after approval, then confirm the PR #61 SonarCloud Quality Gate and issue counts for that exact commit
- [x] Integration branch committed and pushed for review
- [ ] Pull request creation and merge

# Notes

The API owner confirmed that both request types remain `REJECTED`, use the same request ID for correction and resubmission, and preserve earlier decisions and citation assessments. The resubmit request has exactly `expectedVersion` and `revisorId`; unknown fields return 400. Earlier preliminary `DRAFT` and `editorNote` wording is superseded by these decisions.

The integration branch is committed and pushed for team review. No pull request or merge has been created, and no shared Neon migration has been executed.
