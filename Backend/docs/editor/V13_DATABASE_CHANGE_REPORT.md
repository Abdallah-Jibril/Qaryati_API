# V13 — Citation assessment history

The exact SQL is [V13__review_cycle_citation_assessment_history.sql](../../src/main/resources/db/migration/V13__review_cycle_citation_assessment_history.sql). V1–V12 remain unchanged. Only disposable PostgreSQL Testcontainers have executed V13 during verification.

## Additive schema

| Object | Purpose |
| --- | --- |
| `review_cycles.assessment_history_complete BOOLEAN NOT NULL DEFAULT FALSE` | Marks preexisting cycles as potentially incomplete; new cycles are inserted with `TRUE`. A trigger prevents changing this historical assertion. |
| `review_cycle_citation_assessments` | Stores one immutable decision per citation per cycle, including citation/content change/source UUIDs, frozen citation and source JSONB, status, note, assessor and timestamp. |
| `review_cycle_id → review_cycles(id) ON DELETE RESTRICT` | Prevents loss of history when a cycle is deleted. |
| `assessed_by → staff_users(id) ON DELETE RESTRICT` | Preserves the assessor identity. Citation and source UUIDs are retained without foreign keys because those mutable records may be replaced or removed. |
| `UNIQUE(review_cycle_id,citation_id)` | Matches the current one-time assessment rule. A future policy permitting reassessment within a cycle needs a separate versioned design. |
| Status and rejection-note checks | Permit only `ACCEPTED`/`REJECTED`; require a nonblank note for a rejection. |
| Cycle/time and citation indexes | Support batch feedback reads and citation history lookup. |
| Mutation trigger | Rejects UPDATE/DELETE of historical assessments. |

V13 does not backfill earlier assessments because their exact decisions, notes, and source state cannot be reconstructed reliably. Old cycles retain `assessment_history_complete=false`; newly submitted cycles are `true`. Current `source_citations` fields remain available and are reset to PENDING only after their existing assessments are confirmed in the history table. Citation updates and history writes share the same transaction.

## Verification

`CitationAssessmentHistoryMigrationTest` first applies V1–V12 to a disposable PostgreSQL 18 Testcontainer, inserts a published village and a rejected request with a review cycle, then applies V13. It verifies that the village, decision, and comment survive, the old cycle is marked incomplete, assessment rows reject UPDATE/DELETE, the completeness flag rejects changes, and a cycle with history cannot be deleted. The focused test passed on PostgreSQL 18.6 (1 test, 0 failures, 0 errors, 0 skipped). A fresh V1–V13 installation is covered by the application integration suite.

## Deployment for Abdullah

Abdullah has **conditionally approved** V13, subject to final compatibility and database-safety checks. This approval has not triggered a shared Neon migration. The combined integration branch contains one authoritative V13 and leaves V1–V12 unchanged.

1. Before deployment, compare the target Flyway schema history with the repository. Confirm V1–V12 checksums and that no applied or pending migration has claimed version 13 or a later version that conflicts with V13. Confirm the target PostgreSQL version supports the SQL, that `review_cycles` and `staff_users` have the expected keys, and that the new table, columns, functions, and triggers do not already exist under another migration.
2. Confirm application rollout order with the Revisor developer. The history-aware Revisor assessment writer and Editor correction/resubmission/withdrawal code must be deployed together after V13. Pause assessment and resubmission writes during a rollback to an older application version, because that version does not write immutable history.
3. Take a verified backup and agree on a maintenance window and rollback owner. Run the approved Flyway deployment through Abdullah's normal pipeline. Do not run V13 from an Editor worktree or through this report.
4. Verify Flyway records V13 once, preexisting cycles retain `assessment_history_complete=false`, new cycles use `true`, and a new assessment creates one immutable history row. Check application logs, lock duration, and assessment errors before enabling normal traffic.
5. If application rollback is needed, retain the additive V13 schema and history. Do not run destructive down SQL or delete historical rows. Restore from the approved backup only under Abdullah's incident procedure, accounting for any writes made since that backup.

The exact migration SQL is linked above. No SQL was executed against shared Neon during Editor integration or this documentation update.
