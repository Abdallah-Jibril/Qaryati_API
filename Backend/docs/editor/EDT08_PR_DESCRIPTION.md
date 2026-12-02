# Overview

Allows the owner to correct rejected UPDATE_VILLAGE or assigned NEW_VILLAGE content through existing PATCH workflows and resubmit the same request into a new review cycle.

# Implemented Features

- Preserves the original request ID, previous decisions, frozen snapshots, and per-cycle citation assessments.
- Reuses existing completeness, citation, Revisor eligibility, snapshot, submission, optimistic-version, and audit services.
- Resets mutable current citation assessments only after their historical rows are safely preserved; exposes conditional HATEOAS links.

# API Contract

| Method | Path | Success | Error statuses |
| --- | --- | --- | --- |
| POST | `/api/v1/editor/submissions/{submissionId}/resubmit` | 200 | 400, 401, 403, 404, 409 |

# Business Rules & Data Integrity

Requires REJECTED status for both UPDATE_VILLAGE and NEW_VILLAGE, an actual corrected snapshot, current `expectedVersion`, and eligible `revisorId`. The request ID stays the same; the old cycle and its assessment history remain immutable while the next cycle starts IN_REVIEW. An assessed legacy citation lacking durable history is blocked with 409. The API owner confirmed that `editorNote` is not part of the resubmit contract; unknown fields return 400. Published village rows are unchanged.

# Testing & Verification

| Suite | Tests | Failures | Errors | Skipped | Build |
| --- | ---: | ---: | ---: | ---: | --- |
| Combined integration `mvnw.cmd clean verify` | 952 | 0 | 0 | 0 | BUILD SUCCESS |

| JaCoCo scope | Lines | Branches | Classes |
| --- | --- | --- | --- |
| Combined integration overall | 4546/4615 (98.50%) | 1695/1842 (92.02%) | 354/354 (100%) |

# Code Quality

Local review covered transaction boundaries, ownership, version conflicts, snapshot preservation, citation reset, and duplicate cycle prevention. SonarCloud analysis and remote Quality Gate were not run; no result is claimed.

# Checklist

- [x] Corrected UPDATE_VILLAGE and NEW_VILLAGE flows tested with isolated PostgreSQL
- [x] Historical assessment preservation, Revisor eligibility, security, audit, and HATEOAS tests
- [x] APIDOG endpoint 47915454 published; six schemas and nine saved examples validated
- [x] Local Mock HTTP: current Apidog mock URL returned 200 for EDT-07, EDT-08, and EDT-09
- [x] Abdullah's conditional V13 approval recorded
- [ ] Final compatibility and safety checks and authorized V13 deployment
- [x] Real HTTP feedback, withdrawal, and resubmission integration on disposable PostgreSQL
- [x] Combined integration branch committed and pushed for review
- [ ] Pull request creation and merge

# Notes

The combined integration branch was committed and pushed for review from baseline `ae1f98a`. No shared database was modified.

Depends on V13 and coordinated Revisor assessment writer/locking. The integration worktree retains EDT-10 suggestion evidence and its regression tests. Manual steps: `EDT08_MANUAL_TESTING.md`.

Final combined results and cross-feature limits: [integration report](EDT07_EDT08_EDT09_INTEGRATION_REPORT.md).
