# EDT-04 API and verification guide

EDT-04 saves private proposals for existing published villages. It does not publish
content, submit requests, delete whole drafts, create villages, or perform review.

## Prerequisites

- Java 25.
- An application datasource that you have independently verified points to an
  isolated testing database with V1–V5 already applied.
- Two active Editor accounts, an Admin/Revisor account for negative tests, and
  an existing published village.
- Do not point this workflow at the shared develop or production database.
- No migration or credential change is needed by this feature.

From the Backend directory, start the application with Flyway disabled:

```powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-25'
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.arguments=--spring.flyway.enabled=false'
```

The existing application environment supplies the datasource and JWT signing key.
Do not print these values. This guide does not provision a database or run migrations.

## Manual requests in Apidog, Postman, or another HTTP client

Use base URL `http://localhost:8081`. Send `Content-Type: application/json`
on PATCH/POST. For every editor route use
`Authorization: Bearer <accessToken>`. An optional `X-Correlation-ID` header
is returned and used in the audit records.

1. POST `/api/v1/auth/login` with
   `{"email":"<Editor email>","password":"<Editor password>"}`.
   Save the returned `accessToken` privately.
2. GET `/api/v1/geography/villages?page=0&size=20`, choose a published
   village ID, then GET `/api/v1/geography/villages/<villageId>`.
   Save the public response for comparison after every draft mutation.
3. GET `/api/v1/reference/sources`, and choose two source IDs.
   Sources may also be created through the existing Source API separately.
4. PATCH `/api/v1/editor/villages/<villageId>` with `{}`.
   Expect 201, a Location header, status DRAFT, version 0, and empty changes.
   Save `requestId`. Repeating this creation request returns 409; use GET
   to resume the existing draft.
5. PATCH the same village URL using the returned request ID and version:

```json
{
  "requestId": "<requestId>",
  "expectedVersion": 0,
  "changes": [
    {
      "targetType": "VILLAGE",
      "targetId": "<villageId>",
      "fieldName": "historicalOverview",
      "newValue": "Proposed historical information",
      "citations": [
        {"sourceId": "<sourceId1>"},
        {"sourceId": "<sourceId2>", "referenceNote": null}
      ]
    }
  ]
}
```

Expect 200 and version 1. Save the returned changeId and citation IDs.
The reason and citation notes can be null. Public data must match step 2.

6. Repeat step 5 with expectedVersion 1 and a different newValue.
   Omit citations. Expect version 2, the same request/change IDs, original
   oldValue, and both citations preserved. Omitted changes also remain.
7. Change the citations list to contain only sourceId2; use the latest version.
   Expect one citation, retaining its ID when source/page/section match.
   Send `"citations":[]` in another update to remove all citations.
   A metadata-only change can omit newValue when that change already exists.
   Omitted changeReason preserves it; explicit null/blank clears the optional reason.
8. Generate a UUID on your machine (PowerShell: `[guid]::NewGuid()`).
   Add an incomplete child record using that UUID:

```json
{
  "requestId": "<requestId>",
  "expectedVersion": 4,
  "changes": [
    {
      "operation": "ADD",
      "targetType": "POPULATION_RECORD",
      "targetId": "<new UUID>",
      "newValue": {"referenceYear": 2017}
    }
  ]
}
```

Use the actual latest version instead of 4 if your sequence differs.
Expect success without populationValue, recordType, sources, or reason.
Resend ADD with the same targetId and `{"populationValue":5350}`.
Expect the same changeId and both object properties preserved. An empty
ADD object and null/blank placeholders are permitted while drafting.
No published child row is created.

9. GET `/api/v1/editor/drafts?villageId=<villageId>&page=0&size=20`.
   Expect `content/page/size/totalElements/totalPages`, containing only
   your drafts. GET `/api/v1/editor/drafts/<requestId>` to resume with
   the current version and full proposal.
10. DELETE
    `/api/v1/editor/drafts/<requestId>/changes/<changeId>?expectedVersion=<latestVersion>`.
    Expect 200 and an incremented version. Only that proposal and its
    citations disappear. The request remains, even when empty.
11. Propose the exact published value for an existing UPDATE.
    Expect that change and its citations to disappear automatically.
    Its original oldValue is retained across revisions until removal.
12. Repeat any update/delete with an old version: expect 409 with no mutation.
    Missing one of requestId/expectedVersion on PATCH yields 400.
    Missing expectedVersion on DELETE yields 400.
13. Try null/blank newValue for a published field, a negative population,
    an invalid enum, an unknown field, a missing source UUID, duplicate
    changes, and duplicate citations: expect 400 and no partial save.
    Nonexistent villages/drafts yield 404. Existing nonpublished villages
    and owned non-DRAFT requests reject mutations with 409.
14. Log in as the second Editor. GET/PATCH/DELETE against the first Editor's
    request must return 404. Creating an independent draft for the same
    village must succeed. Admin/Revisor tokens return 403 on editor routes;
    missing/invalid tokens return 401. Supplying editorId/status/oldValue
    in the body returns 400.
15. Compare the public village response with step 2. Published data must
    be unchanged. In the isolated testing database only, inspect audit_logs
    for this requestId: actor_role EDITOR, authenticated actor_user_id,
    correlation_id, root/change/citation events, and before/after snapshots.

## Editable fields

| targetType | Fields |
|---|---|
| VILLAGE | governorateId, arabicName, englishName, latitude, longitude, nameOrigin, locationDescription, elevationMeters, landAreaDunams, historicalOverview, localAuthorityName, localAuthorityType |
| VILLAGE_NAME | name, language, type, fromYear, toYear, note |
| POPULATION_RECORD | populationValue, referenceYear, recordType, notes |
| HISTORICAL_EVENT | title, description, startYear, endYear, datePrecision, notes |
| LANDMARK | arabicName, englishName, type, description, latitude, longitude, establishedYear, notes |
| HERITAGE_ITEM | arabicName, englishName, type, description, historicalPeriod, notes |
| ECONOMIC_ACTIVITY | arabicName, englishName, type, description, notes |
| PUBLIC_FACILITY | arabicName, englishName, type, description, establishedYear, notes |

UPDATE is the default operation. It edits one field on an existing record
belonging to the path village. ADD uses no fieldName and merges a partial object.
ADD is not available for VILLAGE. Omitted newValue is supported for metadata-only
updates and an empty new ADD. New UPDATE proposals require a non-null, nonblank value.
Limits: 500 changes per PATCH, 100 citations per change, page 0–10000, size 1–100.
Missing paired coordinates and missing range endpoints remain draft completeness
concerns; supplied values and available year pairs are validated at save time.

## Automated tests

The five EDT-04 unit/MVC test classes never load the Boot application or datasource:

```powershell
.\mvnw.cmd '-Dtest=ContentChangeValidatorTest,VillageDraftServiceTest,VillageDraftQueryServiceTest,VillageTargetReaderTest,EditorVillageDraftControllerTest' test
```

The PostgreSQL suite exclusively uses a disposable Testcontainers PostgreSQL 18
database. Its DynamicPropertySource refuses to provide a URL unless the container
is running. Flyway is disabled. The standalone final-schema fixture
`src/test/resources/edt04-schema.sql` reflects EDT-04 tables and constraints from
V1–V5; it omits foreign keys into unrelated workflows. It is not a Flyway migration.

```powershell
.\mvnw.cmd '-Dtest=VillageDraftPostgresIntegrationTest' '-Dspring.flyway.enabled=false' test
```

Docker is required; without it, the integration class is skipped. Never substitute
an external datasource to make this test run. These commands do not select the
preexisting SpringBootTest classes. An unrestricted Maven test/verify invocation
still includes legacy database-connected tests and requires separate isolation.
