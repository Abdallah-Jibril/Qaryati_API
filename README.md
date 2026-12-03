# Qaryati | قريتي

![Qaryati logo and Palestinian village landscape](Frontend/ui/assets/media/qaryati-hero.b038a6d9ff7a.webp)

> قريتي دليل رقمي للقرى الفلسطينية. يتيح للزائر استكشاف القرى وتاريخها واقتراح معلومات جديدة، ويساعد فريق التحرير على توثيق المعلومات ومراجعتها قبل نشرها.

Qaryati combines a public village atlas with an editorial workspace. The website helps visitors discover Palestinian villages and their heritage. The REST API supports that experience and the staff workflows that keep the catalog current.

## Academic project

| Item | Details |
| --- | --- |
| **University** | [An-Najah National University](https://www.najah.edu/en/) |
| **Course** | [Advanced Software Engineering (10636512)](https://www.najah.edu/en/academic/undergraduate-programs/program/computer-engineering/study-plan/) |
| **Semester** | Fall 2026–2027 |
| **Supervisor** | Dr. Amjad AbuHassan |

### Project team

- [Abdallah Jibril](https://github.com/Abdallah-Jibril)
- [Andreh Khouri](https://github.com/andrehkhouri333)
- [Asma Nairat](https://github.com/Asma-Nairat25)
- [Sadeel Abu Helweh](https://github.com/sadeelabuhelweh-eng)

## Course submission

- [Website and public atlas](https://qaryatipalestine.com/)
- [Final project documentation (PDF)](https://github.com/Abdallah-Jibril/Qaryati_API/releases/download/v1.0.0/Qaryati-Project-Documentation.pdf) and [editable Word version](https://github.com/Abdallah-Jibril/Qaryati_API/releases/download/v1.0.0/Qaryati-Project-Documentation.docx)
- [Database diagrams, including the editable ERD](https://github.com/Abdallah-Jibril/Qaryati_API/releases/download/v1.0.0/Qaryati-Database-Diagrams.zip)
- [Generated Java reference](https://github.com/Abdallah-Jibril/Qaryati_API/releases/download/v1.0.0/Qaryati-Javadoc.zip). Extract the archive and open `index.html`.
- [k6 results and reproduction instructions](Performance/README.md)

The report explains the system design, backend and security decisions, external API limits, frontend workflow, deployment, and verification. Apidog endpoint documentation and requests are available through project membership.

## What makes Qaryati distinct

| Feature | What you can do |
| --- | --- |
| **Bilingual village atlas** | Explore published villages through a map and directory in Arabic or English. Profiles bring together village photographs or archival material, dated population figures, history, landmarks, public facilities, traditional food and crafts, and local activities when records are available. |
| **Smart name search** | Search in Arabic or English. The catalog normalizes spelling and punctuation, searches recorded alternative names, and ranks exact, partial, and close spelling matches. |
| **Nearby villages** | Find published villages within a radius of a selected village or a pair of map coordinates. Results are ordered by straight-line distance. |
| **Historical timeline** | Explore published events in chronological order alongside each village profile. |
| **Evidence-based contributions** | Suggest a new village or a correction with a source. When an eligible new-village suggestion can be matched to Wikidata, Qaryati records matching evidence for staff to assess. |
| **Editorial review** | Editors submit drafts with changes and citations. Reviewers inspect the submitted snapshot, assess evidence, and record a decision before changes reach the public catalog. |
| **Accountability** | Track recorded actions and export the audit results to Excel. Administrators can review activity across the system. Editors and reviewers see activity associated with their own account. |

The website supports right-to-left Arabic, left-to-right English, and light and dark themes. Staff workspaces present the queues and actions relevant to the signed-in role.

## Roles and workflow

| Role | Responsibilities |
| --- | --- |
| **Visitor** | Browse published villages, filter by area, view profiles and timelines, search nearby, and submit a village suggestion or correction without a staff account. |
| **Administrator** | Manage staff accounts, roles, account status, and unlocks. Review new-village proposals, assign accepted proposals to editors, manage alerts, and archive or restore villages. |
| **Editor** | Document assigned villages and draft amendments, cite sources, and send work to a reviewer. The submissions workspace shows review feedback and citation assessments, allows correction and resubmission after rejection, and allows withdrawal of an open review. |
| **Reviewer** (`REVISOR`) | Inspect assigned review requests, assess citations, review visitor corrections, and record approval or rejection decisions. |

A new-village suggestion starts with a visitor. An administrator can reject it with a reason or assign it to an active editor. Assignment creates a draft. The editor documents the village and submits the draft for review. The public catalog reads published records, so pending drafts and archived villages stay out of visitor search results.

## Run locally

### Prerequisites

- **JDK 25** for the Spring Boot backend.
- **PostgreSQL** with an empty development database or the project's existing database. The team can also use its Neon PostgreSQL database.
- **Git** to clone the repository. The Maven Wrapper downloads and runs the pinned Maven distribution.

The frontend uses JavaScript modules, HTML, CSS, and Leaflet. Maven includes the frontend in the Spring Boot build, so running the project requires a single application process.

### Get the code

```sh
git clone https://github.com/Abdallah-Jibril/Qaryati_API.git
cd Qaryati_API
```

The team integrates changes into `develop`.

### Configure the application

Set these environment variables in your IntelliJ run configuration or in the terminal that starts Maven. Store credentials and keys in your local environment or secret manager.

| Variable | Value |
| --- | --- |
| `DB_URL` | PostgreSQL JDBC URL such as `jdbc:postgresql://localhost:5432/qaryati`. For hosted PostgreSQL, use the provider's JDBC connection settings. |
| `DB_USERNAME` | Database account used by the application. |
| `DB_PASSWORD` | Password for that database account. |
| `JWT_SECRET` | Base64-encoded signing key containing at least 32 bytes. |
| `PASSWORD_SETUP_ENCRYPTION_KEY` | Base64-encoded 32-byte key used by the password setup and reset workflow. |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Mail credentials when testing delivery of password setup and reset codes. |

Flyway applies the project's versioned migrations at startup. An empty development database receives the schema and initial catalog records. Staff sign-in requires a staff account in the configured database. Keep the same encryption key when restarting an environment with pending email jobs.

### Start the site and API

**IntelliJ IDEA**

1. Open the repository and import [Backend/pom.xml](Backend/pom.xml) as a Maven project.
2. Set the project JDK to Java 25 and reload Maven so it includes the frontend resources.
3. Run [BackendApplication](Backend/src/main/java/ps/qaryati/api/BackendApplication.java) with the environment variables above.

The default development launch opens [the website](http://localhost:8081/) in your browser when Spring Boot is ready. Use `-Dqaryati.frontend.open-browser=false` in JVM options to start without opening a browser.

**Terminal**

Run the command for your platform from the repository root.

```powershell
Set-Location Backend
.\mvnw.cmd spring-boot:run
```

```sh
cd Backend
./mvnw spring-boot:run
```

Use [http://localhost:8081/](http://localhost:8081/) to browse the website. In Apidog, set the local environment base URL to `http://localhost:8081` and use the API paths beginning with `/api/v1`.

With a packaged JAR, run `java -Dqaryati.frontend.open-browser=true -jar <jar-file>` to opt in to automatic browser opening.

## Deploy the public demo

Connect this repository in Render and create a Blueprint from the branch containing [render.yaml](render.yaml). Set the PostgreSQL connection credentials and password setup key in the service environment. The public HTTPS URL is available after the catalog health check passes.

The team deployment is available at [qaryatipalestine.com](https://qaryatipalestine.com/). Cloudflare manages the public domain. Render runs the Spring Boot service from the repository's [Dockerfile](Dockerfile), which packages the web frontend and REST API together. Neon hosts the database.

The public web service tracks `develop` and Render builds and deploys each pushed commit or merged pull request on that branch. Keep the same web service to retain its public URL and database connection if the team later switches deploys to `main`.

Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` to use Neon with a dedicated application role. Set `SPRING_FLYWAY_ENABLED=false` for a runtime that connects to an already migrated database using a role without schema ownership. Published catalog changes are visible to visitors once they are committed to the shared database.

Instances sharing the password setup queue use the same `PASSWORD_SETUP_ENCRYPTION_KEY`. Set `QARYATI_PASSWORD_EMAIL_WORKER_ENABLED=false` on the free Render service and run the worker on an instance with SMTP access to deliver setup and reset emails.

## Run on local Kubernetes

Enable **Kubernetes** in Docker Desktop and create a **Kubeadm** cluster. The [manifest](Kubernetes/qaryati.yaml) runs the locally built image as one Deployment replica and exposes its frontend and API through a ClusterIP Service. It connects to the same already migrated Neon database as the public deployment. Flyway and the password email worker are disabled in this local Deployment.

Run the following in PowerShell from the repository root.

```powershell
kubectl --context docker-desktop get nodes
docker build -t qaryati:k8s-local .
kubectl --context docker-desktop create namespace qaryati-local --dry-run=client -o yaml |
    kubectl --context docker-desktop apply -f -
```

Provide the project's TLS-enabled Neon JDBC URL and authorized database credentials when prompted. Use a JDBC URL with `sslmode=require` or stricter verification and enter the credentials separately. Run the credential setup once per namespace. The database password is entered without echo. The generated application keys are suitable for a local demo. Use the team's existing `PASSWORD_SETUP_ENCRYPTION_KEY` in place of the generated setup key when exercising features that queue password setup or reset emails in the shared database.

```powershell
$credential = Get-Credential -Message 'Enter your authorized Qaryati Neon database credentials'
$jdbcUrl = Read-Host 'Neon JDBC URL'

$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$key = New-Object byte[] 32
$rng.GetBytes($key)
$jwtKey = [Convert]::ToBase64String($key)
$rng.GetBytes($key)
$setupKey = [Convert]::ToBase64String($key)
$rng.Dispose()

function New-QaryatiSecret($Name, $Values) {
    $encoded = @{}
    foreach ($entry in $Values.GetEnumerator()) {
        $encoded[$entry.Key] = [Convert]::ToBase64String(
            [Text.Encoding]::UTF8.GetBytes($entry.Value))
    }
    @{
        apiVersion = 'v1'
        kind = 'Secret'
        metadata = @{ name = $Name }
        type = 'Opaque'
        data = $encoded
    } | ConvertTo-Json -Depth 5 -Compress |
        kubectl --context docker-desktop -n qaryati-local create -f -
}

New-QaryatiSecret 'qaryati-neon-db' @{
    DB_URL = $jdbcUrl
    DB_USERNAME = $credential.UserName
    DB_PASSWORD = $credential.GetNetworkCredential().Password
}
New-QaryatiSecret 'qaryati-app-config' @{
    JWT_SECRET = $jwtKey
    PASSWORD_SETUP_ENCRYPTION_KEY = $setupKey
}
Remove-Variable credential, jdbcUrl, jwtKey, setupKey, key
```

Apply the manifest, wait for the governorates endpoint to pass its readiness probe, and keep the port-forward running.

```powershell
kubectl --context docker-desktop -n qaryati-local apply -f Kubernetes/qaryati.yaml
kubectl --context docker-desktop -n qaryati-local rollout status deployment/qaryati-app --timeout=180s
kubectl --context docker-desktop -n qaryati-local port-forward service/qaryati-web 8083:8081
```

Open [the local site](http://localhost:8083) or [the villages API](http://localhost:8083/api/v1/geography/villages). Data changes made with authorized accounts use the shared Neon database. After rebuilding the image with the same tag, run `kubectl --context docker-desktop -n qaryati-local rollout restart deployment/qaryati-app` and reopen the port-forward when the new Pod is ready.

## API at a glance

| Request | Purpose |
| --- | --- |
| `GET /api/v1/geography/governorates` | List governorates for the directory. |
| `GET /api/v1/geography/villages` | Browse, search, and paginate published villages. |
| `GET /api/v1/geography/villages/{villageId}` | Read a published village profile. |
| `GET /api/v1/geography/villages/{villageId}/timeline` | Read its historical events. |
| `GET /api/v1/geography/villages/nearby` | Find published villages inside a search radius. |
| `POST /api/v1/contribution/visitor-suggestions/new-village` | Send a village proposal for review. |
| `POST /api/v1/contribution/visitor-suggestions/correction` | Suggest a correction to an existing record. |
| `POST /api/v1/auth/login` | Sign in as a staff member and obtain an access token. |
| `GET /api/v1/editor/submissions` | Page through the active editor's own submitted requests. |
| `GET /api/v1/editor/submissions/{submissionId}/review` | Read the current disposition and preserved review feedback. |
| `POST /api/v1/editor/submissions/{submissionId}/resubmit` | Send a corrected rejected submission back for review using its current version. |
| `POST /api/v1/editor/submissions/{submissionId}/withdraw` | Withdraw a still-open review with a reason and current version. |
| `GET /api/v1/audit-logs` | List audit events visible to the signed-in employee. |
| `GET /api/v1/audit-logs/export` | Download those filtered events as an Excel workbook. |

Try a name search and a nearby search from PowerShell after starting the application.

```powershell
Invoke-RestMethod 'http://localhost:8081/api/v1/geography/villages?name=Battir&page=0&size=8'
Invoke-RestMethod 'http://localhost:8081/api/v1/geography/villages/nearby?latitude=31.73&longitude=35.14&radiusKm=10'
```

On the website, open **Nearby**, choose a published village or enter latitude and longitude, then set the radius in kilometres. The village profile also offers a shortcut that uses that village as the search center. For direct API calls, send `villageId` or both `latitude` and `longitude` along with `radiusKm`.

Staff requests use a Bearer token from login, and the server checks the account's role. Responses include HATEOAS links where applicable, including navigation from a village to its timeline and nearby search.

In the **Qaryati API** Apidog project, use the local base URL for disposable development data or the public domain for published read checks. The [editor API verification notes](Backend/docs/editor/EDT07_EDT08_EDT09_APIDOG_VERIFICATION.md) describe the review, resubmit, and withdraw requests. A passing mock checks the documented responses. The HTTP integration tests exercise the application, permissions, and database.

### REST conventions and error model

Controllers validate feature-specific request DTOs. Services enforce business rules and ownership, and mappers expose API response DTOs. List endpoints use bounded pagination and documented filters and ordering. Public catalog reads use `GET` and new contributions use `POST`. Responses link to available follow-up actions through `_links` where supported.

The shared [error representation](Backend/src/main/java/ps/qaryati/api/shared/error/QaryatiProblem.java) provides the HTTP status, an application error code, detail, and a correlation ID. Validation can include field errors. The API returns `401` for missing or invalid staff credentials, `403` for insufficient permission, and `409` for incompatible resource state or stale versions.

## Project structure

| Path | Contents |
| --- | --- |
| [Backend](Backend) | Java 25 and Spring Boot application, Maven build, and backend tests. |
| [Backend domain packages](Backend/src/main/java/ps/qaryati/api) | Visitor, administrator, editor, and reviewer features with shared authentication, references, and audit support. |
| [Database migrations](Backend/src/main/resources/db/migration) | Flyway migrations for the PostgreSQL schema and initial data. |
| [Frontend](Frontend) | Browser entry point, shared UI, visitor atlas, staff workspaces, styles, and static assets. |
| [GitHub Actions workflow](.github/workflows/ci.yml) | Backend build, tests, and SonarQube Cloud analysis for changes to `develop`. |

The backend is a modular monolith. Each feature groups its API, application logic, domain, and persistence code. Spring MVC handles versioned JSON requests and validation. Spring Security checks JWTs, staff roles, and account status. Spring Data JPA persists domain records, and targeted native SQL supports review-cycle checks and draft action availability. The village query service ranks name matches and computes nearby distances. Selected public catalog reads use Caffeine, with revisions of visible data in their cache keys. Apache POI produces Excel audit exports.

The PostgreSQL review workflow stores a versioned snapshot when a draft is submitted. Review decisions and citation assessments remain associated with their original review cycle. The audit log provides a separate view of who performed supported actions and when.

### Architecture decisions

| Decision | Reason and trade-off |
| --- | --- |
| **ADR 1. Modular monolith with Package by Feature** | One Spring Boot runtime gives the team a simple deployment and local transactions. Feature controllers, services, domain types, and adapters stay cohesive. Features share a deployment and scale together. |
| **ADR 2. Relational data and versioned evidence** | PostgreSQL keeps village records and staff references queryable. Review snapshots preserve the submitted changes and citations that staff evaluated. Keeping snapshots adds storage and requires explicit lifecycle rules. |
| **ADR 3. Revision-keyed public caching** | Caffeine reuses frequently read public catalog data. Keys reflect visible database state so committed updates take effect on subsequent reads. Revision checks still read PostgreSQL, and staff data stays outside these caches. |

Java 25 and Spring Boot provide typed boundaries, integrated request validation and security, and a shared Maven build for local work and CI. Stateless requests support multiple application instances against the shared PostgreSQL database. Publish approval verifies and locks its records, checks pending changes against the submitted snapshot, and applies approved changes and their audit entry in one transaction. The [Flyway schema](Backend/src/main/resources/db/migration) includes indexes for public catalog filters, population history, and audit queries.

### Staff security and audit

Staff sign in to obtain an eight-hour bearer JWT. The API verifies token signature, issuer, expiry, and the account’s stored token version. Changes to staff roles, account status, or passwords revoke previous tokens through that version. Route policy and feature services enforce role and ownership. The web client uses same-origin requests and holds the token in tab memory. Deployment secrets are supplied at runtime.

The correlation ID is returned in the response header and shared with API errors and recorded audit events. Staff audit access is role-scoped and the Excel export uses the same selection.

### External API

The [village evidence provider interface](Backend/src/main/java/ps/qaryati/api/visitor/contribution/application/VillageEvidenceProvider.java) isolates Wikidata from the suggestion workflow. An optional Wikidata identifier triggers bounded, sequential reads. The adapter uses response size and time limits, one active lookup per instance, and a one-hour cache for validated responses. A failed or throttled lookup leaves a valid suggestion eligible for submission without enrichment. The final report describes coverage gaps, per-instance rate control, and current limitations related to `Retry-After`. The [Wikidata documentation](https://www.wikidata.org/wiki/Wikidata:Data_access) describes the provider interface.

## Verify a change

From `Backend`, run the same Maven verification goal used by GitHub Actions.

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean verify
```

```sh
./mvnw --batch-mode --no-transfer-progress clean verify
```

Unit tests isolate domain and controller behavior. PostgreSQL integration tests use a real database to check migrations, constraints, and workflows, with Testcontainers available for local execution. Local HTTP stubs exercise Wikidata failures without calling the external service. It generates JaCoCo coverage under `Backend/target/site/jacoco`. The CI workflow provisions PostgreSQL and runs SonarQube Cloud after the build and tests pass.

For a browser smoke check, open a published village, switch between Arabic and English, try both nearby search inputs, and verify the workspace with a staff account from the appropriate role.

The [k6 performance report](Performance/README.md) records catalog reads, authenticated draft writes, and the measured improvement to Excel audit exports. It also includes the steps and fixtures for reproducing the measurements against disposable PostgreSQL.

## Data and image credits

- The atlas uses [Leaflet](https://leafletjs.com/), label-free [EOxCloudless imagery](https://maps.eox.at/), and [Natural Earth map-unit boundaries](https://www.naturalearthdata.com/downloads/10m-cultural-vectors/10m-admin-0-details/) for the West Bank and Gaza Strip.
- Register new photographs by village ID in [the photo catalog](Frontend/ui/visitor/village-photos.mjs). Store licensed local images in [the media directory](Frontend/ui/assets/media) as WebP files with a content hash in the filename. Provide a small thumbnail for the directory and a larger image for the profile. The browser can cache each version for a year, and replacing an image produces a new filename.
- Village profiles link to the source and license of the photographs or archival material they display. Their population records distinguish census counts from estimates, and historical sites can be listed under their historical district. The directory loads archive photographs on demand as visitors approach their rows.
- When publishing a new village, add a verified, credited photograph to the [village photo catalog](Frontend/ui/visitor/village-photos.mjs). Use the village ID when available, and include both catalog names for independently seeded environments. For images licensed for reuse, provide a compressed WebP and a smaller directory thumbnail. Deploy the photo catalog with the site.

## License

The project code is released under the [MIT License](LICENSE). Third-party imagery and map data retain their respective terms.
