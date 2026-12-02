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

Requires REJECTED status, an actual corrected snapshot, current `expectedVersion`, and eligible `revisorId`. The old cycle and its assessment history remain immutable; the next cycle starts IN_REVIEW. An assessed legacy citation lacking durable history is blocked with 409. The preliminary PDF `editorNote` has no established persistence field and is rejected as unknown input. Published village rows are unchanged. Current Revisor behavior leaves rejected NEW_VILLAGE requests REJECTED, despite preliminary EDT-10 wording saying DRAFT.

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
- [ ] Abdullah/Revisor review and authorized V13 deployment
- [x] Real HTTP feedback/withdrawal integration on disposable PostgreSQL; [ ] external resubmission HTTP session, commit, push, and PR creation

# Notes

The combined integration worktree is uncommitted at baseline `ae1f98a`; `origin/develop` was fetched and remains at the same commit. No shared database was modified.

Depends on V13 and coordinated Revisor assessment writer/locking. The integration worktree retains EDT-10 suggestion evidence and its regression tests. Manual steps: `EDT08_MANUAL_TESTING.md`.

Final combined results and cross-feature limits: [integration report](EDT07_EDT08_EDT09_INTEGRATION_REPORT.md).
