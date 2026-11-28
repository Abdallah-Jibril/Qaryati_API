# Navigation links

Successful responses from the staff authentication and administration endpoints include a `_links` object. Each link has a relative `href` and the HTTP `method` used to follow it. These additions preserve the existing response fields and status codes. Links do not replace authorization: protected endpoints still require the correct access token and role.

- `GET /api/v1/geography/governorates`: each governorate includes `villages`, a link to the published village list filtered by its ID. The response remains an array, including when it is empty.
- `GET /api/v1/geography/villages/{id}` includes `self` and, when coordinates are available, `nearby` centered on that village by ID.
- `GET /api/v1/geography/villages/nearby` accepts either `villageId` or both `latitude` and `longitude`. A village-centered search excludes the selected village. `self`, `prev`, and `next` preserve the selected search center, radius, and page size. Each result links to its published village details. The response includes `Cache-Control: no-store`.
- `POST /api/v1/auth/login`: an admin receives a `staffUsers` link; editors and revisors receive a `governorates` link. The credentials and token are never included in link URLs.
- `POST /api/v1/auth/password-reset/request`: `confirm` points to the code confirmation endpoint using `POST`. The response is generic and must not be cached.
- `POST /api/v1/auth/password-reset/confirm`: `login` points to the login endpoint using `POST`.
- `PATCH /api/v1/admin/users/{userId}/unlock`: `self` points to the unlocked staff member's details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `GET /api/v1/admin/users`: `_links.self` preserves the current filters and pagination. `prev` and `next` appear when those pages are available; each user's `self` points to their details.
- `GET /api/v1/admin/users/{userId}` and `POST /api/v1/admin/users`: `self` points to that user's details and `staffUsers` points to the staff list. The create response retains its existing `Location` header.
- `PATCH /api/v1/admin/users/{userId}`: `self` points to the updated user's details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `PATCH /api/v1/admin/users/{userId}/status`: `self` points to the updated account details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `PATCH /api/v1/admin/users/{userId}/role`: `self` points to the staff member's details and `staffUsers` points to the staff list. The response includes `Cache-Control: no-store`.
- `GET /api/v1/admin/dashboard` includes `self` and links to submitted new village suggestions and open system alerts. Each filtered list matches the corresponding dashboard count. The response includes `Cache-Control: no-store`.

This is a project-specific JSON representation using `_links`, not a HAL media type. Consumers should update their response schemas to allow these links. Error responses remain unchanged.

For `GET /api/v1/admin/alerts`, page links preserve the current filters. Each alert links to the affected staff account. An unresolved account-lock alert also includes `unlock` while the account is locked.

For `GET /api/v1/audit-logs`, `self`, `prev`, and `next` preserve the audit filters. The `export` link downloads the matching Excel workbook within the caller's audit scope. The workbook response's `Link` header points back to the filtered JSON listing.
