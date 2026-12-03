# Overview

Follow-up to merged PR #61 and PR #62. Adds conditional resubmission navigation to rejected Editor draft details on the latest `develop` baseline. The EDT-07/08/09 workflow and EDT-10 suggestion evidence are already present in `develop`.

# Implemented Features

- Adds `resubmit` (`POST /api/v1/editor/submissions/{submissionId}/resubmit`) and `revisors` links to eligible corrected `UPDATE_VILLAGE` and `NEW_VILLAGE` detail responses.
- Preserves existing `review`, `update`, `submit`, `self`, collection, and `suggestionEvidence` behavior. List responses link to details without running per-item resubmission checks.
- Updates Editor APIDOG descriptions, schemas, examples, and mock scenarios for rejected requests and nullable citation fields.

# API Contract

| Response | Conditional relation | Method and target |
| --- | --- | --- |
| EDT-04 corrected rejected draft detail/PATCH | `resubmit` | POST `/api/v1/editor/submissions/{submissionId}/resubmit` |
| EDT-10 corrected rejected assignment detail/PATCH | `resubmit` | POST `/api/v1/editor/submissions/{submissionId}/resubmit` |
| Both eligible details | `revisors` | GET `/api/v1/editor/revisors` |

No request body or status code changed. Resubmission still accepts only `expectedVersion` and `revisorId`; `editorNote` remains unsupported.

# Business Rules & Data Integrity

- The link requires ownership, current version, `REJECTED` request and current review cycle, editable target, complete changes and citations, preserved assessment history, changed snapshot, and at least one eligible Revisor.
- The POST operation rechecks its rules transactionally. The link is absent before correction, for legacy assessments without durable history, and in other states.
- No schema or migration change is part of this follow-up. V13 already belongs to the merged EDT-07/08/09 baseline; any Neon deployment remains Abdullah's responsibility.

# Testing & Verification

| Check | Tests | Failures | Errors | Skipped | Result |
| --- | ---: | ---: | ---: | ---: | --- |
| Backend `mvnw.cmd clean verify` on disposable PostgreSQL | 960 | 0 | 0 | 0 | BUILD SUCCESS |

| Local JaCoCo | Covered | Total | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 27,330 | 27,668 | 98.78% |
| Branches | 1,726 | 1,878 | 91.91% |
| Lines | 4,611 | 4,681 | 98.50% |
| Methods | 1,059 | 1,065 | 99.44% |
| Classes | 359 | 359 | 100.00% |

Earlier manual integration verified conditional `UPDATE_VILLAGE` resubmission before PR #61 merged. `NEW_VILLAGE` link conditions were covered by automated tests; no new manual testing was run for this follow-up.

# Code Quality

The staged diff and whitespace checks passed. Local JaCoCo measures overall coverage; SonarCloud's new-code coverage applies to the remote follow-up PR only after a push and analysis. No new remote result is claimed here.

# Checklist

- [x] Base branch includes merged PR #61 and PR #62
- [x] Preserve EDT-10 `suggestionEvidence` and existing navigation
- [x] Editor APIDOG documentation and mock scenarios reviewed
- [x] Final local Maven verification and staged diff review
- [ ] Commit and push after approval
- [ ] Create a new follow-up PR, obtain review and remote CI/SonarCloud analysis

# Notes

Revisor-owned `SourceCitationSnapshot` documentation still uses `pageFrom`, `pageTo`, and `sectionLabel` where Java exposes `pageNumber` and `sectionName`; this follow-up does not edit Revisor resources. No shared database was accessed.
