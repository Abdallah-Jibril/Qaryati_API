# EDT-11 — Editor Dashboard and Statistics

`GET /api/v1/editor/dashboard` requires an authenticated `EDITOR` token. It returns `drafts`, `pendingSubmissions`, `approvedSubmissions`, `rejectedSubmissions`, and `newVillageAssignments`, each scoped to the authenticated Editor. `_links.self` points to the dashboard and `_links.updateDrafts` points to `GET /api/v1/editor/drafts`. The response sets `Cache-Control: no-store`.

Authentication failures return `401`; another staff role returns `403`. Counts come from `village_content_requests`; a new village assignment is counted only when its linked village remains `DRAFT`. This endpoint reads existing data and makes no workflow transition.

The detailed approved Editor PDF is not in the repository. The team should confirm whether approved and rejected counts include all historical cycles or only the current request status. This implementation counts the current request status.

Automated verification uses isolated Testcontainers PostgreSQL. Do not run manual checks against the shared Neon database.
