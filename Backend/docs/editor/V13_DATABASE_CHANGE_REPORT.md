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

1. Review the SQL, next migration version, foreign keys, triggers, and application rollout with the Revisor developer. Confirm no newer migration has claimed V13.
2. Back up the target database and schedule the normal Flyway deployment through the team's approved pipeline. Do not run the migration on shared Neon from an Editor worktree.
3. Deploy V13 before the application version that writes assessment history. Verify Flyway applied V13, the default incomplete flag on old cycles, and that new assessments create immutable rows.
4. Monitor migration locks, error logs, and assessment writes. Retain V13 if the application is rolled back. An older application version can read its preexisting tables, but its Revisor assessment writer does not populate immutable history. During rollback, pause new citation assessments and resubmissions until the history-aware application is restored or a separately reviewed compatibility plan is in place. Do not delete history or run a destructive down migration. Restore from the approved backup only under the database owner's incident procedure.

EDT-08 and EDT-09 branches currently carry local copies of V13 and the shared writer so each can run independently. Before merging PRs, keep one authoritative V13 migration in the dependency branch and reconcile duplicate shared changes under explicit Git integration approval.
