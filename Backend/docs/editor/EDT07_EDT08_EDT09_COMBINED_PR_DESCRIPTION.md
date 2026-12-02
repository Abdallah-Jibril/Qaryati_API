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
- Abdullah must review V13 and coordinate deployment before the new application version. During application rollback, older versions must pause citation assessment and resubmission writes because they do not populate history.

# Testing & Verification

| Check | Tests | Failures | Errors | Skipped | Result |
| --- | ---: | ---: | ---: | ---: | --- |
| Integration `mvnw.cmd clean verify` | 952 | 0 | 0 | 0 | BUILD SUCCESS |
| Real HTTP workflow tests, included above | 2 | 0 | 0 | 0 | Passed on disposable PostgreSQL |
| V13 upgrade/immutability test, included above | 1 | 0 | 0 | 0 | Passed on disposable PostgreSQL |

| JaCoCo | Covered | Total | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 26788 | 27122 | 98.77% |
| Branches | 1695 | 1842 | 92.02% |
| Lines | 4546 | 4615 | 98.50% |
| Methods | 1043 | 1049 | 99.43% |
| Classes | 354 | 354 | 100% |

Real HTTP tests use a random local server port, signed staff JWTs, and disposable PostgreSQL. The EDT-08 path verifies assessment, rejection, correction, resubmission, a second review cycle, historical assessment and snapshot preservation, 403/404/409 outcomes, audit rows, and links. The EDT-07/09 path verifies feedback, withdrawal, audit, and authorization. EDT-10 suggestion evidence regression tests passed in the full suite. Apidog's published endpoints and current local mocks returned HTTP 200 for all three routes.

# Code Quality

Local review covered transaction boundaries, ownership, concurrency, version checks, SQL constraints, null handling, and conditional links. `git diff --check` passes. Remote SonarCloud analysis and Quality Gate remain to be run; no remote result is claimed.

# Checklist

- [x] Integrated EDT-07, EDT-08, EDT-09 and retained EDT-10 behavior
- [x] Full Maven verification with zero failures, errors, or skips
- [x] Disposable PostgreSQL migration and real HTTP workflow tests
- [x] Published Apidog contracts and current local mock verification
- [ ] API-owner confirmation of the two preliminary contract discrepancies in Notes
- [ ] Abdullah's V13 review and approved deployment
- [ ] Remote SonarCloud Quality Gate
- [ ] Commit, push, and PR creation after approval

# Notes

The Revisor rejection path sets `REJECTED` for both request types, and Editor correction supports that state. Preliminary EDT-10 wording says rejected NEW_VILLAGE returns to `DRAFT`; recommend correcting that wording unless the API owner specifies a new lifecycle transition. The preliminary EDT-08 `editorNote` has no agreed storage, audit, or response contract; resubmit accepts `expectedVersion` and `revisorId` only and returns 400 for unknown fields. Recommend confirming this two-field contract before adding a note. No authoritative use-case source file was present in this worktree.

This is a local, uncommitted integration. No shared Neon database, remote branch, or pull request was changed.
