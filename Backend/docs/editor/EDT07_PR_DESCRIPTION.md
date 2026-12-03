# Overview

Adds an owner-only, read-only review-feedback endpoint with the latest and historical cycles, including durable citation-assessment history. Legacy cycles explicitly indicate incomplete history.

# Implemented Features

- Returns decisions, comments, reviewers, timestamps, frozen citation/source snapshots, and per-cycle assessments for UPDATE_VILLAGE and NEW_VILLAGE.
- Uses one batched history lookup after ownership verification and conditional relative HATEOAS links.
- Preserves 400/401/403/404 behavior and hides another Editor's request with 404.

# API Contract

| Method | Path | Success | Error statuses |
| --- | --- | --- | --- |
| GET | `/api/v1/editor/submissions/{submissionId}/review` | 200 | 400, 401, 403, 404 |

# Business Rules & Data Integrity

Assessment history comes from V13's `review_cycle_citation_assessments`, never from mutable current citations. `assessmentHistoryComplete=false` for pre-V13 cycles means their records may be incomplete. The endpoint writes no business or audit rows. V13 and the Revisor writer must be reviewed and deployed together.

# Testing & Verification

| Suite | Tests | Failures | Errors | Skipped | Build |
| --- | ---: | ---: | ---: | ---: | --- |
| Combined integration `mvnw.cmd clean verify` | 952 | 0 | 0 | 0 | BUILD SUCCESS |
| EDT-07 targeted feature tests | 10 | 0 | 0 | 0 | Passed |

| JaCoCo scope | Lines | Branches | Classes |
| --- | --- | --- | --- |
| Combined integration overall | 4546/4615 (98.50%) | 1695/1842 (92.02%) | 354/354 (100%) |
| EDT-07 feature package, targeted | 62/62 (100%) | 20/20 (100%) | 9/9 (100%) |

# Code Quality

Local review covered ownership, query batching, nullability, and conditional links. SonarCloud analysis and the remote Quality Gate were not run; no result is claimed.

# Checklist

- [x] Read-only owned feedback with historical assessments and completeness marker
- [x] Isolated PostgreSQL, controller, security, history, and HATEOAS tests
- [x] APIDOG endpoint 47915395 published; five schemas and nine saved examples validated
- [x] Local Mock HTTP: current Apidog mock URL returned 200 for EDT-07, EDT-08, and EDT-09
- [x] Abdullah's conditional V13 approval recorded
- [ ] Final compatibility and safety checks and authorized V13 deployment
- [x] Real HTTP feedback, withdrawal, and resubmission integration on disposable PostgreSQL
- [x] Combined integration branch committed and pushed for review
- [ ] Pull request creation and merge

# Notes

The combined integration branch was committed and pushed for review from baseline `ae1f98a`. No shared database was modified.

EDT-07's `correct` link requires EDT-08's rejected-draft reader when deployed. Manual steps: `EDT07_MANUAL_TESTING.md`.

Final combined results and cross-feature limits: [integration report](EDT07_EDT08_EDT09_INTEGRATION_REPORT.md).
