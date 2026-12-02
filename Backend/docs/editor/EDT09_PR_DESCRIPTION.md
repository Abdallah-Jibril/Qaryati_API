# Overview

Withdraws an owned PENDING_REVIEW request before a final decision, including after partial citation assessment, and returns it to DRAFT while retaining the withdrawn review cycle.

# Implemented Features

- Uses request-then-cycle locks, expectedVersion checks, 409 conflict mapping, and one transaction for state, assessment reset, and audit.
- Preserves cycle snapshots and durable assessment rows, request ID, and the withdrawal reason in audit.
- Supports later editing and submission through UPDATE_VILLAGE or assigned NEW_VILLAGE routes; removes the request from active Revisor queues.

# API Contract

| Method | Path | Success | Error statuses |
| --- | --- | --- | --- |
| POST | `/api/v1/editor/submissions/{submissionId}/withdraw` | 200 | 400, 401, 403, 404, 409 |

# Business Rules & Data Integrity

Requires a nonblank reason of at most 2000 characters, current version, request PENDING_REVIEW, and an undecided IN_REVIEW cycle. The request becomes DRAFT with incremented version; the cycle becomes WITHDRAWN. Current citation assessments reset to PENDING only after durable history is checked. A conflicting same-editor/village draft maps to 409. No published village content changes. The coordinated Revisor service locks request, then cycle, then citation and rechecks state to prevent late assessments after withdrawal.

# Testing & Verification

| Suite | Tests | Failures | Errors | Skipped | Build |
| --- | ---: | ---: | ---: | ---: | --- |
| Combined integration `mvnw.cmd clean verify` | 952 | 0 | 0 | 0 | BUILD SUCCESS |

| JaCoCo scope | Lines | Branches | Classes |
| --- | --- | --- | --- |
| Combined integration overall | 4546/4615 (98.50%) | 1695/1842 (92.02%) | 354/354 (100%) |
| EDT-09 withdrawal service | 37/37 (100%) | 34/34 (100%) | Class covered |

# Code Quality

Local review covered lock order, ownership, version conflicts, unique-draft handling, rollback, and audit. SonarCloud analysis and remote Quality Gate were not run; no result is claimed.

# Checklist

- [x] Partial assessment, repeat withdrawal, stale version, duplicate draft, and concurrency tests
- [x] Isolated PostgreSQL, security, audit, lifecycle, rollback, and HATEOAS tests
- [x] APIDOG endpoint 47915455 published; six schemas and nine saved examples validated
- [x] Local Mock HTTP: current Apidog mock URL returned 200 for EDT-07, EDT-08, and EDT-09
- [x] Abdullah's conditional V13 approval recorded
- [ ] Final compatibility and safety checks and authorized V13 deployment
- [x] Real HTTP feedback, withdrawal, and resubmission integration on disposable PostgreSQL
- [x] Combined integration branch committed and pushed for review
- [ ] Pull request creation and merge

# Notes

The combined integration branch was committed and pushed for review from baseline `ae1f98a`. No shared database was modified.

Depends on V13 and coordinated Revisor requestâ†’cycleâ†’citation locking. Manual steps: `EDT09_MANUAL_TESTING.md`.

Final combined results and cross-feature limits: [integration report](EDT07_EDT08_EDT09_INTEGRATION_REPORT.md).
