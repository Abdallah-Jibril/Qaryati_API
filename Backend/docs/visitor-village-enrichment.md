# Visitor village enrichment

The existing submission was limited to names, a source, location, and comments. It now accepts an optional typed record with name origin, historical overview, elevation, land area, local authority and dated population. Existing clients can send the same minimum request. The response remains 201 SUBMITTED with a catalog link.

The four local team guides were reviewed under their filenames without the “(3)” suffix. The current Visitor packages, migrations, and staff assignment code were used to resolve implementation details.

## Demo for Dr. Amjad

1. Get the Bethlehem UUID from GET /api/v1/geography/governorates on a disposable instance. Substitute it in the OpenAPI Battir example.
2. POST to /api/v1/contribution/visitor-suggestions/new-village with the Arabic name بتير, English name Battir, an existing source, and the Wikidata ID Q2915285. Confirm the 201, correlation header, and catalog link. Inspect the saved suggestion and separate evidence record on the disposable database.
3. Follow the catalog link. It goes to the published catalog. A submitted suggestion does not publish a village.
4. Run WikidataVillageEvidenceTest to simulate a provider 503. Run VisitorSuggestionControllerTest to show that valid submissions still receive 201 when evidence is unavailable.

In the live isolated run, the Battir request with visitor coordinates 31.725000, 35.137000 saved those values and a separate Wikidata snapshot with 31.724722, 35.136667, 720 m and 7400 dunams. A preceding opt-in request without coordinates received 201 without an evidence snapshot. The live fallback demonstrates that a successful submission does not depend on the provider. Eight accepted submissions had eight matching audit events.

```mermaid
flowchart LR
    Visitor --> Controller[Visitor contribution controller]
    Controller --> Enricher[Enrichment application service]
    Enricher --> Geography[Governorate query service]
    Enricher --> Provider[Village evidence port]
    Provider --> Wikidata[Fixed Wikidata HTTPS endpoint]
    Controller --> Command[Transactional suggestion service]
    Command --> Database[(Suggestion and audit)]
```

```mermaid
sequenceDiagram
    participant V as Visitor
    participant A as Contribution API
    participant W as Wikidata
    participant D as PostgreSQL
    V->>A: Validated submission
    opt Explicit item ID and known governorate
        A->>W: Fetch entity and direct governorate
        W-->>A: Candidate evidence or no match
    end
    A->>D: Persist visitor input, separate evidence and audit
    A-->>V: 201 SUBMITTED and catalog link
```

## Provider evidence, 30 November 2026

| Provider | Observed status and latency | Actual data |
|---|---|---|
| Wikidata, Battir | Search 200 / 407 ms, entity 200 / 536 ms, governorate 200 / 431 ms | [Q2915285](https://www.wikidata.org/wiki/Q2915285) returned Arabic and English names and the English alias Bittir. [Q247037](https://www.wikidata.org/wiki/Q247037) identified Bethlehem Governorate. Claims gave 31.724722222222, 35.136666666667, elevation 720 m, and area 7.40 km², or 7400 dunams. No population observation was returned. |
| Wikidata, Beit Iba and Sebastia | Search 200 / 553 ms and 200 / 234 ms. Two-item lookup 200 / 564 ms. | Beit Iba Q2896649 returned both names, parent Q1074138, coordinates 32.23605, 35.209658333333, and elevation 363 m. Sebastia Q2918480 returned both names, the same parent, 4.80 km², and two distinct coordinate claims. The adapter rejects multiple coordinate claims. No dated population claims were returned. |
| Nominatim, Battir | Two HTTP 200 results, 545 ms and 367 ms | The query with Bethlehem returned a bus station. Name-only returned OSM village node 431635457, 31.7254314, 35.1354044, multilingual names, Q2915285, and a population tag of 4500 without a year. The address hierarchy did not confirm Bethlehem Governorate. |
| Overpass, Battir vicinity | Primary gateway error. Alternate instance timed out. | No verified named schools, landmarks, or public facilities. Counts are unknown. Radius hits would be nearby candidates, and village membership would remain unverified. |
| Palestinian GeoMOLG school layer, Battir vicinity | Metadata HTTP 200 / 259 ms. One capped bounding-envelope query HTTP 200 / 283 ms. | Four nearby points, including مدرسة بنات بتير الثانوية (1863), مدرسة بنات بتير الاساسية (1909), مدرسة ذكور حسن مصطفى الاساسية (1918), and مدرسة ذكور بتير الثانوية (1919). These are point candidates near Battir. The envelope does not establish formal village membership. The layer metadata did not provide reuse terms or an update date. |
| Wikidata heritage title, Battir | One tightly scoped search returned no match. The specific heritage title returned HTTP 200 / 398 ms. | Q18031707 identifies the Battir cultural landscape, corroborated by UNESCO listing 1492. This is a heritage landscape reference. It is not an individually verified facility inventory. |

Wikidata is the runtime provider. It provides data beyond coordinates with targeted requests and CC0 structured-data terms. Nominatim and Overpass are evaluation-only. OSM data shown above is attributed to OpenStreetMap contributors under ODbL. [Wikidata access](https://www.wikidata.org/wiki/Wikidata:Data_access) · [Wikimedia User-Agent policy](https://foundation.wikimedia.org/wiki/Policy:Wikimedia_Foundation_User-Agent_Policy) · [OSM attribution](https://www.openstreetmap.org/copyright) · [Nominatim policy](https://operations.osmfoundation.org/policies/nominatim/)

## Design, security, and supervisor questions

- **Why accept an item ID?** Search returned unrelated candidates, including a railway station and a different province. Runtime uses the submitted QID, checks both languages against exact normalized labels or aliases, checks settlement type and both governorate labels, and requires one Earth coordinate claim. Supplied coordinates must agree within 0.025 degrees on each axis.
- **Can visitor data be overwritten?** V11 stores typed visitor details and Wikidata evidence in separate nullable JSONB columns on the suggestion. The evidence has the two item IDs and retrieval timestamp. Neither visitor data nor provider claims are automatically published. Source and audit behavior remain in the existing write transaction.
- **Can visitors choose the URL?** The client accepts a short QID, uses a fixed HTTPS endpoint, rejects redirects, caps bytes, applies timeouts, and sends an identifying User-Agent. A bounded cache and one in-flight lookup with a two-second minimum start interval protect the upstream per process. Legacy requests trigger no provider traffic. A deployment with multiple instances would need a shared quota for larger traffic.
- **Why is facility import absent?** Overpass failed twice and was not retried. GeoMOLG returned nearby school points, but reuse terms, boundary membership, and the facility review contract remain unconfirmed. The heritage result represents a landscape. These lookups are evaluation evidence, and the runtime does not import them. [GeoMOLG school layer](https://orthophotos.geomolg.ps/adaptor/rest/services/Schools_02/MapServer/0) · [UNESCO Battir listing](https://whc.unesco.org/en/list/1492)
- **How does this fit the staff workflow?** The Admin list returns `visitorDetails` and `wikidataEvidence` as separate fields. Assignment still uses the original names, coordinates, and location description. The [Editor readback change](https://github.com/Abdallah-Jibril/Qaryati_API/pull/60) adds the original proposal and optional evidence to the assigned editor's existing detail response.
- **What was tested?** Provider HTTP tests cover identity, aliases, geography, units, redirects, remote errors, invalid IDs, and oversized response bodies. A live test on disposable PostgreSQL confirmed that the Admin list returned both the original proposal and the verified Battir evidence. An unrelated item and an omitted item ID still produced valid submissions without external evidence. [SonarCloud passed for the integration PR](https://sonarcloud.io/dashboard?id=Abdallah-Jibril_Qaryati_API&pullRequest=55) with 99.3% coverage on new code and zero new issues.
