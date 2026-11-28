package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.application.*;
import ps.qaryati.api.editorial.contentrequest.domain.TargetType;
import ps.qaryati.api.geography.village.application.VillageQueryService;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verifies EDT-04 against the migrated, isolated PostgreSQL database. */
@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "JWT_SECRET=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "PASSWORD_SETUP_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "logging.level.ps.qaryati.api.shared.error.GlobalExceptionHandler=OFF"
})
class VillageDraftPostgresIntegrationTest
{
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("edt04_isolated").withUsername("edt04_test").withPassword("edt04_test");

    @DynamicPropertySource
    static void isolatedDatasource(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", () ->
        {
            if (!POSTGRES.isRunning()) throw new IllegalStateException("Isolated PostgreSQL is required.");
            return POSTGRES.getJdbcUrl();
        });
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.sql.init.mode", () -> "never");
    }

    @MockitoBean PasswordSetupEmailSender passwordSetupEmailSender;
    @Autowired VillageDraftService commands;
    @Autowired VillageDraftQueryService queries;
    @Autowired DraftLinkPolicy linkPolicy;

    @Autowired VillageQueryService publicQueries;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired WebApplicationContext webContext;
    @MockitoSpyBean AuditLogRepository audit;
    private UUID owner, other, village, governorate, source1, source2;

    @BeforeEach void seed()
    {
        owner = staff(); other = staff(); governorate = UUID.randomUUID(); village = UUID.randomUUID();
        jdbc.update("insert into governorates(id, arabic_name, english_name, code) values (?, ?, ?, ?)",
                governorate, "G" + governorate.toString().substring(0, 8), "G" + governorate.toString().substring(0, 8),
                governorate.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        jdbc.update("""
                insert into villages(id, governorate_id, arabic_name, english_name, status, historical_overview)
                values (?, ?, 'Published Arabic', 'Published English', 'PUBLISHED', 'Published history')
                """, village, governorate);
        source1 = source(); source2 = source();
    }
    private UUID staff()
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into staff_users(id, created_by_admin_id, full_name, email, password_hash, role)
                values (?, ?, 'Test Editor', ?, 'test-only-unused-hash', 'EDITOR')
                """, id, id, id + "@example.test");
        return id;
    }
    private UUID source()
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into sources(id,type,title,authority_type) values (?, 'BOOK', 'Test Source', 'UNKNOWN')", id);
        return id;
    }
    private VillageDraftResponse save(UUID editor, UUID request, Long version, String changes)
    {
        String body = "{\"changes\":" + changes + (request == null ? "" :
                ",\"requestId\":\"" + request + "\",\"expectedVersion\":" + version) + "}";
        return commands.save(editor, village, json.readValue(body, SaveVillageDraftRequest.class), "edt04-integration").draft();
    }
    private VillageDraftResponse create(String changes) { return save(owner, null, null, changes); }
    private VillageDraftResponse update(VillageDraftResponse draft, String changes)
    { return save(owner, draft.requestId(), draft.version(), changes); }
    private String field(String name, String value)
    { return change(TargetType.VILLAGE, village, name, value); }
    private String change(TargetType type, UUID id, String name, String value)
    {
        return "{\"targetType\":\"" + type + "\",\"targetId\":\"" + id + "\",\"fieldName\":\"" +
                name + "\",\"newValue\":" + value + "}";
    }
    private String add(TargetType type, UUID id, String value)
    {
        return "{\"operation\":\"ADD\",\"targetType\":\"" + type +
                "\",\"targetId\":\"" + id + "\",\"newValue\":" + value + "}";
    }
    private String refs(UUID... sources)
    {
        return "[" + String.join(",", Arrays.stream(sources)
                .map(id -> "{\"sourceId\":\"" + id + "\"}").toList()) + "]";
    }
    private String withRefs(String change, String citations)
    { return change.substring(0, change.length() - 1) + ",\"citations\":" + citations + "}"; }
    private long count(String table, UUID request)
    { return jdbc.queryForObject("select count(*) from " + table + " where request_id = ?", Long.class, request); }

    @Test void hypermediaFollowsRealRemovalAndPreservesAuditCitationsAndPublishedData() throws Exception
    {
        var mvc = MockMvcBuilders.webAppContextSetup(webContext)
                .apply(springSecurity()).build();
        var auth = jwt()
                .jwt(jwt -> jwt.subject(owner.toString()).claim("role", "EDITOR"))
                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
        String publicBefore = json.writeValueAsString(publicQueries.getPublishedVillageById(village));
        String creationBody = "{\"changes\":[" + withRefs(field("historicalOverview", "\"Proposal\""), refs(source1)) + "," +
                field("englishName", "\"Temporary\"") + "]}";
        String created = mvc.perform(patch("/api/v1/editor/villages/" + village).with(auth)
                        .contentType("application/json").content(creationBody))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var creation = json.readTree(created);
        assertCreationLinks(creation);
        UUID requestId = UUID.fromString(creation.path("requestId").asText());
        String updateBody = "{\"requestId\":\"" + requestId + "\",\"expectedVersion\":0,\"changes\":[" +
                field("englishName", "\"Temporary revised\"") + "]}";
        String updated = mvc.perform(patch(creation.path("_links").path("update").path("href").asText()).with(auth)
                        .contentType("application/json").content(updateBody))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var update = json.readTree(updated);
        assertUpdateLinks(update);
        var root = queries.get(owner, requestId);
        String base = "/api/v1/editor/drafts/" + root.requestId();
        var retrieved = mvc.perform(get(base).with(auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var body = json.readTree(retrieved);
        assertEquals(base, body.path("_links").path("self").path("href").asText());
        var temporary = body.path("changes").get(1);
        String href = temporary.path("_links").path("removeChange").path("href").asText();
        assertTrue(href.endsWith("?expectedVersion=" + root.version()));
        String removed = mvc.perform(delete(href).with(auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var after = json.readTree(removed);
        assertRemovalPreservesCitations(root.version(), after, removed, temporary);
        String remainingHref = after.path("changes").get(0).path("_links").path("removeChange").path("href").asText();
        assertTrue(remainingHref.endsWith("?expectedVersion=" + (root.version() + 1)));
        mvc.perform(delete(remainingHref
                        .replace("expectedVersion=" + (root.version() + 1), "expectedVersion=" + root.version())).with(auth))
                .andExpect(status().isConflict());
        String empty = mvc.perform(delete(remainingHref).with(auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertDraftAndAuditAfterRemoval(empty, root.requestId(), publicBefore);
        jdbc.update("update villages set status='ARCHIVED' where id=?", village);
        String archived = mvc.perform(get(base).with(auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertArchivedLinks(archived);
        var otherAuth = jwt()
                .jwt(jwt -> jwt.subject(other.toString()).claim("role", "EDITOR"))
                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
        mvc.perform(get(base).with(otherAuth))
                .andExpect(status().isNotFound());
    }

    private void assertCreationLinks(JsonNode creation)
    {
        assertEquals("PATCH", creation.path("_links").path("update").path("method").asText());
        assertEquals(2, creation.path("changes").size());
        assertTrue(creation.path("changes").get(0).path("_links").path("removeChange").path("href").asText()
                .endsWith("expectedVersion=0"));
    }

    private void assertUpdateLinks(JsonNode update)
    {
        assertEquals(1, update.path("version").asLong());
        assertTrue(update.path("changes").get(0).path("_links").path("removeChange").path("href").asText()
                .endsWith("expectedVersion=1"));
    }

    private void assertRemovalPreservesCitations(long previousVersion, JsonNode after, String removed, JsonNode temporary)
    {
        assertEquals(previousVersion + 1, after.path("version").asLong());
        assertEquals(1, after.path("changes").size());
        assertEquals(1, after.path("changes").get(0).path("citations").size());
        assertFalse(removed.contains(temporary.path("changeId").asText()));
    }

    private void assertDraftAndAuditAfterRemoval(String empty, UUID requestId, String publicBefore)
    {
        assertTrue(json.readTree(empty).path("changes").isEmpty());
        assertEquals("DRAFT", queries.get(owner, requestId).status());
        assertEquals(publicBefore, json.writeValueAsString(publicQueries.getPublishedVillageById(village)));
        assertTrue(count("audit_logs", requestId) > 0);
        String snapshots = jdbc.queryForObject("select string_agg(after_data::text, '') from audit_logs where request_id=?",
                String.class, requestId);
        assertFalse(snapshots.contains("_links"));
    }

    private void assertArchivedLinks(String archived)
    {
        assertFalse(json.readTree(archived).path("_links").has("update"));
        assertFalse(json.readTree(archived).path("_links").has("village"));
    }

    @Test void linkEligibilityQueryScopesOwnerStatusVersionAndAppliedChanges()
    {
        var draft = create("[" + field("englishName", "\"Proposal\"") + "]");
        var ids = List.of(draft.requestId());
        assertTrue(linkPolicy.load(other, ids).isEmpty());
        var available = linkPolicy.load(owner, ids).get(draft.requestId());
        assertTrue(available.updatable(village, draft.version()));
        assertFalse(available.editable(village, draft.version() + 1));
        UUID changeId = draft.changes().getFirst().changeId();
        jdbc.update("update content_changes set applied_at=now() where id=?", changeId);
        available = linkPolicy.load(owner, ids).get(draft.requestId());
        assertEquals(Set.of(changeId), available.appliedChanges());
        assertFalse(available.updatable(village, draft.version()));
        jdbc.update("update villages set status='ARCHIVED' where id=?", village);
        assertFalse(linkPolicy.load(owner, ids).get(draft.requestId()).published());
        jdbc.update("update village_content_requests set status='CLOSED',closed_at=now() where id=?", draft.requestId());
        assertTrue(linkPolicy.load(owner, ids).isEmpty());
    }


    private long citationCount(UUID request)
    { return jdbc.queryForObject("select count(*) from source_citations sc join content_changes cc on cc.id = sc.content_change_id where cc.request_id = ?", Long.class, request); }

    @Test void deletesEmptyDraft()
    {
        assertEquals(9L, jdbc.queryForObject("select count(*) from flyway_schema_history where success and version in ('1','2','3','4','5','6','7','8','9')", Long.class));
        var draft = create("[]");
        assertEquals(draft.version(), linkPolicy.load(owner, List.of(draft.requestId())).get(draft.requestId()).version());
        commands.deleteDraft(owner, draft.requestId(), draft.version(), "edt05-empty");
        assertEquals(0L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?", Long.class, draft.requestId()));
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where action = 'CONTENT_REQUEST_DELETED' and entity_id = ?", Long.class, draft.requestId()));
    }

    @Test void deletesDraftAndCascadesOnlyItsChangesAndCitations()
    {
        var draft = create("[" + withRefs(field("historicalOverview", "\"Proposed\""), refs(source1)) + "]");
        var otherDraft = save(other, null, null, "[" + withRefs(field("englishName", "\"Other proposal\""), refs(source2)) + "]");
        long otherChanges = count("content_changes", otherDraft.requestId());
        long otherCitations = citationCount(otherDraft.requestId());
        String publishedBefore = json.writeValueAsString(publicQueries.getPublishedVillageById(village));
        assertEquals(1, count("content_changes", draft.requestId()));
        assertEquals(1, citationCount(draft.requestId()));
        commands.deleteDraft(owner, draft.requestId(), draft.version(), "edt05-delete");
        assertEquals(0L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?", Long.class, draft.requestId()));
        assertEquals(0, count("content_changes", draft.requestId()));
        assertEquals(0, citationCount(draft.requestId()));
        assertEquals(0L, jdbc.queryForObject("select count(*) from source_citations where source_id = ?", Long.class, source1));
        assertEquals(1L, jdbc.queryForObject("select count(*) from sources where id = ?", Long.class, source1));
        assertEquals(1L, jdbc.queryForObject("select count(*) from sources where id = ?", Long.class, source2));
        assertEquals(publishedBefore, json.writeValueAsString(publicQueries.getPublishedVillageById(village)));
        assertEquals(1L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?", Long.class, otherDraft.requestId()));
        assertEquals(otherChanges, count("content_changes", otherDraft.requestId()));
        assertEquals(otherCitations, citationCount(otherDraft.requestId()));
        assertEquals(1L, jdbc.queryForObject("select count(*) from source_citations where source_id = ?", Long.class, source2));
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where action = 'CONTENT_REQUEST_DELETED' and entity_id = ? and actor_user_id = ? and actor_role = 'EDITOR' and correlation_id = 'edt05-delete' and before_data is not null", Long.class, draft.requestId(), owner));
        assertEquals(0L, jdbc.queryForObject("select count(*) from audit_logs where entity_id = ? and request_id is not null", Long.class, draft.requestId()));
        assertTrue(jdbc.queryForObject("select count(*) from audit_logs where entity_id = ?", Long.class, draft.requestId()) >= 2);
        UUID requestId = draft.requestId();
        long version = draft.version();
        assertEquals("QRY-EDT-404", assertThrows(DraftException.class,
                () -> commands.deleteDraft(owner, requestId, version, "again")).getCode());
    }

    @Test void deleteRejectsOtherOwnerStaleVersionAndReviewCycleCounter()
    {
        var draft = create("[]");
        UUID requestId = draft.requestId();
        assertTrue(linkPolicy.load(other, List.of(draft.requestId())).isEmpty());
        assertEquals(403, assertThrows(DraftException.class,
                () -> commands.deleteDraft(other, requestId, 0, "other")).getStatus().value());
        assertEquals("QRY-EDT-STALE-VERSION", assertThrows(DraftException.class,
                () -> commands.deleteDraft(owner, requestId, 1, "stale")).getCode());
        jdbc.update("update village_content_requests set current_review_cycle = 1 where id = ?", draft.requestId());
        assertTrue(!linkPolicy.load(owner, List.of(draft.requestId())).get(draft.requestId()).deletable(draft.version()));
        assertEquals("QRY-EDT-REVIEW-HISTORY", assertThrows(DraftException.class,
                () -> commands.deleteDraft(owner, requestId, 0, "history")).getCode());
        assertEquals(1L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?", Long.class, draft.requestId()));
    }

    @Test void deleteRejectsReviewCycleRowsEvenWhenCounterIsZero()
    {
        var draft = create("[]");
        UUID requestId = draft.requestId();
        long version = draft.version();
        jdbc.update("insert into review_cycles(request_id, reviewer_id, cycle_number, submitted_at, content_snapshot, source_snapshot, snapshot_hash) values (?, ?, 1, CURRENT_TIMESTAMP, '{}'::jsonb, '[]'::jsonb, 'test-hash')", draft.requestId(), other);
        assertTrue(!linkPolicy.load(owner, List.of(draft.requestId())).get(draft.requestId()).deletable(draft.version()));
        assertEquals(0, jdbc.queryForObject("select current_review_cycle from village_content_requests where id = ?", Integer.class, draft.requestId()));
        assertEquals("QRY-EDT-REVIEW-HISTORY", assertThrows(DraftException.class,
                () -> commands.deleteDraft(owner, requestId, version, "history-row")).getCode());
        assertEquals(1, count("review_cycles", draft.requestId()));
    }

    @Test void deleteRejectsAppliedChanges()
    {
        var draft = create("[" + field("historicalOverview", "\"Proposal\"") + "]");
        UUID requestId = draft.requestId();
        long version = draft.version();
        jdbc.update("update content_changes set applied_at = CURRENT_TIMESTAMP where request_id = ?", draft.requestId());
        assertTrue(!linkPolicy.load(owner, List.of(draft.requestId())).get(draft.requestId()).deletable(draft.version()));
        assertEquals("QRY-EDT-CHANGE-APPLIED", assertThrows(DraftException.class,
                () -> commands.deleteDraft(owner, requestId, version, "applied")).getCode());
        assertEquals(1L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?", Long.class, draft.requestId()));
        assertEquals(1, count("content_changes", draft.requestId()));
    }

    @Test void deleteRejectsAdminCreatedUpdateDraft()
    {
        var draft = create("[]");
        UUID requestId = draft.requestId();
        long version = draft.version();
        jdbc.update("update village_content_requests set created_by_staff_id = ? where id = ?", other, draft.requestId());
        assertTrue(!linkPolicy.load(owner, List.of(draft.requestId())).get(draft.requestId()).deletable(draft.version()));
        assertEquals("QRY-EDT-NOT-DRAFT", assertThrows(DraftException.class,
                () -> commands.deleteDraft(owner, requestId, version, "admin-created")).getCode());
        assertEquals(1L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?", Long.class, draft.requestId()));
    }

    @Test void auditFailureRollsBackDeletion()
    {
        var draft = create("[" + withRefs(field("historicalOverview", "\"Proposal\""), refs(source1)) + "]");
        UUID requestId = draft.requestId();
        long version = draft.version();
        long beforeVersion = jdbc.queryForObject("select version from village_content_requests where id = ?", Long.class, draft.requestId());
        String beforeChanges = json.writeValueAsString(queries.get(owner, draft.requestId()).changes());
        long beforeCitations = citationCount(draft.requestId());
        doThrow(new IllegalStateException("audit unavailable")).when(audit).insert(any());
        try
        {
            assertThrows(RuntimeException.class,
                    () -> commands.deleteDraft(owner, requestId, version, "rollback"));
            assertEquals(1L, jdbc.queryForObject("select count(*) from village_content_requests where id = ?",
                    Long.class, draft.requestId()));
            assertEquals(beforeVersion, jdbc.queryForObject("select version from village_content_requests where id = ?", Long.class, draft.requestId()));
            assertEquals(beforeChanges, json.writeValueAsString(queries.get(owner, draft.requestId()).changes()));
            assertEquals(beforeCitations, citationCount(draft.requestId()));
            assertEquals(1L, jdbc.queryForObject("select count(*) from source_citations where source_id = ?", Long.class, source1));
        }
        finally { reset(audit); }
    }

    @Test void concurrentUpdateAndDeleteCannotBothSucceed() throws Exception
    {
        var draft = create("[]");
        var results = race(() -> update(draft, "[" + field("englishName", "\"Concurrent\"") + "]"),
                () -> { commands.deleteDraft(owner, draft.requestId(), draft.version(), "race"); return "deleted"; });
        assertEquals(1, results.stream().filter(r -> r instanceof VillageDraftResponse || "deleted".equals(r)).count());
        assertEquals(1, results.stream().filter(DraftException.class::isInstance).count());
    }



    @Test void createsResumesAndRetainsPublishedSnapshot()
    {
        String before = json.writeValueAsString(publicQueries.getPublishedVillageById(village));
        var first = create("[" + field("historicalOverview", "\"Proposal\"") + "]");
        assertEquals(0, first.version());
        assertNull(first.changes().getFirst().changeReason());
        var second = update(first, "[" + field("historicalOverview", "\"Revision\"") + "," +
                field("englishName", "\"New name\"") + "]");
        assertEquals(first.requestId(), second.requestId());
        assertEquals(first.changes().getFirst().changeId(), second.changes().getFirst().changeId());
        assertEquals(1, second.version());
        assertEquals("Published history", second.changes().getFirst().oldValue().asText());
        assertEquals(2, queries.get(owner, first.requestId()).changes().size());
        assertEquals(before, json.writeValueAsString(publicQueries.getPublishedVillageById(village)));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from flyway_schema_history where version = ? and success", Integer.class, "5"));
    }

    @ParameterizedTest @EnumSource(value = TargetType.class, names = "VILLAGE", mode = EnumSource.Mode.EXCLUDE)
    void addsPartialRecordsWithoutInsertingPublishedChildren(TargetType type)
    {
        String table = table(type);
        long before = jdbc.queryForObject("select count(*) from " + table, Long.class);
        UUID target = UUID.randomUUID();
        var first = create("[" + add(type, target, "{}") + "]");
        var second = update(first, "[" + add(type, target,
                type == TargetType.VILLAGE_NAME ? "{\"note\":\"partial\"}" : "{\"notes\":\"partial\"}") + "]");
        assertEquals(first.changes().getFirst().changeId(), second.changes().getFirst().changeId());
        assertEquals(before, jdbc.queryForObject("select count(*) from " + table, Long.class));
        assertTrue(second.changes().getFirst().newValue().isObject());
    }

    @ParameterizedTest @EnumSource(TargetType.class)
    void updatesAllSupportedTargets(TargetType type)
    {
        UUID target = type == TargetType.VILLAGE ? village : seedChild(type);
        String field = type == TargetType.VILLAGE ? "historicalOverview" :
                type == TargetType.VILLAGE_NAME ? "note" : "notes";
        String before = jdbc.queryForObject("select row_to_json(t)::text from " + table(type) + " t where id = ?", String.class, target);
        var first = create("[" + change(type, target, field, "\"Draft notes\"") + "]");
        var detail = queries.get(owner, first.requestId()).changes().getFirst();
        assertEquals("Draft notes", detail.newValue().asText());
        if (type != TargetType.VILLAGE)
        {
            assertTrue(detail.oldValue().isNull());
            assertEquals("null", jdbc.queryForObject("select old_value::text from content_changes where id = ?", String.class, detail.changeId()));
        }
        assertEquals(before, jdbc.queryForObject("select row_to_json(t)::text from " + table(type) + " t where id = ?", String.class, target));
    }
    private String table(TargetType type)
    {
        return switch (type)
        {
            case VILLAGE -> "villages"; case VILLAGE_NAME -> "village_names";
            case POPULATION_RECORD -> "population_records"; case HISTORICAL_EVENT -> "historical_events";
            case LANDMARK -> "landmarks"; case HERITAGE_ITEM -> "heritage_items";
            case ECONOMIC_ACTIVITY -> "economic_activities"; case PUBLIC_FACILITY -> "public_facilities";
        };
    }
    private UUID seedChild(TargetType type)
    {
        UUID id = UUID.randomUUID();
        String sql = switch (type)
        {
            case VILLAGE_NAME -> "insert into village_names(id,village_id,name,language,type) values (?,?,'Name','AR','FORMER')";
            case POPULATION_RECORD -> "insert into population_records(id,village_id,population_value,reference_year,record_type) values (?,?,100,2017,'CENSUS')";
            case HISTORICAL_EVENT -> "insert into historical_events(id,village_id,title,description,start_year,date_precision) values (?,?,'Event','Description',1900,'EXACT_YEAR')";
            case LANDMARK -> "insert into landmarks(id,village_id,arabic_name,type,description) values (?,?,'Landmark','SPRING','Description')";
            case HERITAGE_ITEM -> "insert into heritage_items(id,village_id,arabic_name,type,description) values (?,?,'Heritage','ORAL_HERITAGE','Description')";
            case ECONOMIC_ACTIVITY -> "insert into economic_activities(id,village_id,arabic_name,type,description) values (?,?,'Economic','TRADE','Description')";
            case PUBLIC_FACILITY -> "insert into public_facilities(id,village_id,arabic_name,type) values (?,?,'Facility','SCHOOL')";
            default -> throw new IllegalArgumentException();
        };
        jdbc.update(sql, id, village);
        return id;
    }

    @Test void attachesReplacesAndRemovesCitationsWithStableMatchingIds()
    {
        String change = field("historicalOverview", "\"Draft\"");
        var first = create("[" + withRefs(change, refs(source1, source2)) + "]");
        assertEquals(2, first.changes().getFirst().citations().size());
        assertNull(first.changes().getFirst().citations().getFirst().referenceNote());
        var retained = first.changes().getFirst().citations().stream().filter(c -> c.sourceId().equals(source2)).findFirst().orElseThrow();
        var unchanged = update(first, "[" + change + "]");
        assertEquals(2, unchanged.changes().getFirst().citations().size());
        var replaced = update(unchanged, "[" + withRefs(change, refs(source2)) + "]");
        assertEquals(retained.citationId(), replaced.changes().getFirst().citations().getFirst().citationId());
        var removed = update(replaced, "[" + withRefs(change, "[]") + "]");
        assertTrue(removed.changes().getFirst().citations().isEmpty());
        assertEquals(3, removed.version());
        assertEquals(2, jdbc.queryForObject("select count(*) from sources where id in (?,?)", Long.class, source1, source2));
        assertTrue(jdbc.queryForObject("select count(*) from audit_logs where request_id=? and entity_type='SOURCE_CITATION'",
                Long.class, first.requestId()) >= 4);
    }

    @Test void supportsMetadataOnlySaveAndExplicitNullReason()
    {
        String original = field("historicalOverview", "\"Draft\"");
        original = original.substring(0, original.length() - 1) + ",\"changeReason\":\"Reason\"}";
        var first = create("[" + original + "]");
        String metadata = "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\",\"fieldName\":\"historicalOverview\",\"changeReason\":null,\"citations\":" + refs(source1) + "}";
        var second = update(first, "[" + metadata + "]");
        assertNull(second.changes().getFirst().changeReason());
        assertEquals("Draft", second.changes().getFirst().newValue().asText());
        assertEquals(1, second.version());
    }

    @Test void removesRedundantChangeAndKeepsEmptyDraft()
    {
        var first = create("[" + withRefs(field("historicalOverview", "\"Draft\""), refs(source1)) + "]");
        var second = update(first, "[" + field("historicalOverview", "\"Published history\"") + "]");
        assertEquals(first.requestId(), second.requestId());
        assertTrue(second.changes().isEmpty());
        assertEquals(0, count("content_changes", first.requestId()));
        assertTrue(jdbc.queryForObject("select count(*) from audit_logs where request_id=? and metadata->>'eventKind'='EQUALS_PUBLISHED'",
                Long.class, first.requestId()) > 0);
    }

    @Test void deletesOnlyOwnProposalWithVersion()
    {
        var first = create("[" + withRefs(field("historicalOverview", "\"Draft\""), refs(source1)) + "]");
        var second = commands.remove(owner, first.requestId(), first.changes().getFirst().changeId(), 0, "test");
        assertTrue(second.changes().isEmpty());
        assertEquals(1, second.version());
        assertEquals("Published history", jdbc.queryForObject("select historical_overview from villages where id=?", String.class, village));
    }

    @Test void rejectsOwnershipCrossVillageAndNonDraftAndAllowsIndependentEditors()
    {
        var first = create("[]");
        UUID requestId = first.requestId();
        assertEquals(404, assertThrows(DraftException.class, () -> queries.get(other, requestId)).getStatus().value());
        assertEquals(404, assertThrows(DraftException.class, () -> save(other, requestId, 0L, "[]")).getStatus().value());
        var independent = save(other, null, null, "[]");
        assertNotEquals(first.requestId(), independent.requestId());
        var wrongTarget = update(first, "[]");
        String wrongTargetChanges = "[" + change(TargetType.VILLAGE, UUID.randomUUID(), "englishName", "\"Wrong\"") + "]";
        assertEquals(400, assertThrows(DraftException.class, () -> update(wrongTarget,
                wrongTargetChanges)).getStatus().value());
        jdbc.update("update village_content_requests set status='CLOSED',closed_at=now() where id=?", first.requestId());
        assertEquals(409, assertThrows(DraftException.class, () -> update(wrongTarget, "[]")).getStatus().value());
    }

    @Test void rejectsArchivedVillageButRetainsPrivateReadAccess()
    {
        var first = create("[]");
        jdbc.update("update villages set status='ARCHIVED' where id=?", village);
        assertEquals(first.requestId(), queries.get(owner, first.requestId()).requestId());
        assertEquals(409, assertThrows(DraftException.class, () -> update(first, "[]")).getStatus().value());
    }

    @Test void invalidBatchRollsBackVersionChangesAndAudit()
    {
        var first = create("[]");
        long audits = count("audit_logs", first.requestId());
        String invalidChanges = "[" + field("englishName", "\"Valid\"") + "," +
                field("historicalOverview", "null") + "]";
        assertThrows(DraftException.class, () -> update(first, invalidChanges));
        assertEquals(0, queries.get(owner, first.requestId()).version());
        assertEquals(0, count("content_changes", first.requestId()));
        assertEquals(audits, count("audit_logs", first.requestId()));
    }

    @Test void auditFailureRollsBackWholeSave()
    {
        var first = create("[]");
        long audits = count("audit_logs", first.requestId());
        try
        {
            doThrow(new IllegalStateException("simulated audit failure")).when(audit).insert(any());
            String validChanges = "[" + field("englishName", "\"Valid\"") + "]";
            var failure = assertThrows(RuntimeException.class, () -> update(first, validChanges));
            assertTrue(failure.getMessage().contains("simulated audit failure"));
        }
        finally { reset(audit); }
        assertEquals(0, queries.get(owner, first.requestId()).version());
        assertEquals(0, count("content_changes", first.requestId()));
        assertEquals(audits, count("audit_logs", first.requestId()));
    }

    @Test void oneOfTwoConcurrentSavesWinsAndLoserIsStale() throws Exception
    {
        var first = create("[]");
        List<Object> results = race(() -> update(first, "[" + field("englishName", "\"A\"") + "]"),
                () -> update(first, "[" + field("englishName", "\"B\"") + "]"));
        assertEquals(1, results.stream().filter(VillageDraftResponse.class::isInstance).count());
        assertEquals(1, results.stream().filter(r -> r instanceof DraftException e && e.getStatus().value() == 409).count());
        assertEquals(1, queries.get(owner, first.requestId()).version());
        assertEquals(1, count("content_changes", first.requestId()));
    }

    @Test void concurrentCreationNeverCreatesTwoDrafts() throws Exception
    {
        List<Object> results = race(() -> create("[]"), () -> create("[]"));
        assertEquals(1, results.stream().filter(VillageDraftResponse.class::isInstance).count());
        assertEquals(1, jdbc.queryForObject("select count(*) from village_content_requests where assigned_editor_id=? and village_id=?",
                Long.class, owner, village));
        assertEquals(1, results.stream().filter(Throwable.class::isInstance).count());
    }

    @Test void duplicateChangesAndCitationsAreRejectedWithoutPartialWrites()
    {
        var first = create("[]");
        String field = field("englishName", "\"New\"");
        assertEquals(400, assertThrows(DraftException.class, () -> update(first, "[" + field + "," + field + "]")).getStatus().value());
        String duplicateCitations = "[" + withRefs(field, refs(source1, source1)) + "]";
        assertEquals(400, assertThrows(DraftException.class, () -> update(first,
                duplicateCitations)).getStatus().value());
        assertEquals(0, queries.get(owner, first.requestId()).version());
    }

    @Test void auditsContainActorCorrelationAndBothVersions()
    {
        var first = create("[]");
        update(first, "[" + field("englishName", "\"Proposed\"") + "]");
        var row = jdbc.queryForMap("""
                select actor_user_id,actor_role,correlation_id,before_data->>'version' as before_version,
                       after_data->>'version' as after_version
                from audit_logs where request_id=? and entity_type='VILLAGE_CONTENT_REQUEST'
                and action='CONTENT_REQUEST_UPDATED'
                """, first.requestId());
        assertEquals(owner, row.get("actor_user_id"));
        assertEquals("EDITOR", row.get("actor_role"));
        assertEquals("edt04-integration", row.get("correlation_id"));
        assertEquals("0", row.get("before_version"));
        assertEquals("1", row.get("after_version"));
    }

    @Test void draftListFiltersByOwnerVillageAndStatus()
    {
        var first = create("[]");
        save(other, null, null, "[]");
        var page = queries.list(owner, new VillageDraftSearchRequest(village, 0, 20));
        assertEquals(1, page.totalElements());
        assertEquals(first.requestId(), page.content().getFirst().requestId());
        assertTrue(queries.list(owner, new VillageDraftSearchRequest(UUID.randomUUID(), 0, 20)).content().isEmpty());
    }

    @Test void citationOnlyUpdateCompetesWithChangeRemovalThroughSameVersion()
            throws Exception
    {
        var first = create("[" + field("englishName", "\"Proposed\"") + "]");
        String citationOnly = "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\",\"fieldName\":\"englishName\",\"citations\":" + refs(source1) + "}";
        var results = race(() -> update(first, "[" + citationOnly + "]"),
                () -> commands.remove(owner, first.requestId(), first.changes().getFirst().changeId(), 0, "test"));
        assertEquals(1, results.stream().filter(VillageDraftResponse.class::isInstance).count());
        assertEquals(1, results.stream().filter(r -> r instanceof DraftException e && e.getStatus().value() == 409).count());
        assertEquals(1, queries.get(owner, first.requestId()).version());
    }

    @Test void retainsOriginalBaselineWhenPublishedContentChangesLater()
    {
        var first = create("[" + field("historicalOverview", "\"Draft\"") + "]");
        // Simulates a later authorized approval by another workflow, solely in this container.
        jdbc.update("update villages set historical_overview='Later published' where id=?", village);
        var second = update(first, "[" + field("historicalOverview", "\"Revised draft\"") + "]");
        assertEquals("Published history", second.changes().getFirst().oldValue().asText());
        var noOp = update(second, "[" + field("historicalOverview", "\"Later published\"") + "]");
        assertTrue(noOp.changes().isEmpty());
    }

    @Test void suppliedInvalidSourcesRollbackCreation()
    {
        String change = withRefs(field("englishName", "\"Proposed\""), refs(UUID.randomUUID()));
        assertEquals(400, assertThrows(DraftException.class, () -> create("[" + change + "]")).getStatus().value());
        assertEquals(0, jdbc.queryForObject("select count(*) from village_content_requests where assigned_editor_id=?",
                Long.class, owner));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs where actor_user_id=?", Long.class, owner));
    }

    private List<Object> race(Supplier<?> a, Supplier<?> b) throws Exception
    {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(2))
        {
            List<Future<Object>> futures = new ArrayList<>();
            for (Supplier<?> task : List.of(a, b))
                futures.add(workers.submit(() ->
                {
                    start.await();
                    try { return task.get(); } catch (RuntimeException failure) { return failure; }
                }));
            start.countDown();
            return List.of(futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));
        }
    }
}
