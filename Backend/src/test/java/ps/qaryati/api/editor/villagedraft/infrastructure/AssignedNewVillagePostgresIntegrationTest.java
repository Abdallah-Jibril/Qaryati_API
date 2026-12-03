package ps.qaryati.api.editor.villagedraft.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.editor.villagedraft.api.dto.SaveVillageDraftRequest;
import ps.qaryati.api.editor.villagedraft.api.dto.VillageDraftSearchRequest;
import ps.qaryati.api.editor.villagedraft.application.AssignedNewVillageQueryService;
import ps.qaryati.api.editor.villagedraft.api.AssignedNewVillageController;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.editor.villagedraft.application.VillageDraftService;
import ps.qaryati.api.editor.villagedraft.application.VillageSubmissionService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import tools.jackson.databind.ObjectMapper;

import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class AssignedNewVillagePostgresIntegrationTest
{
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("edt10_isolated").withUsername("edt10_test").withPassword("edt10_test");
    @DynamicPropertySource static void isolatedDatasource(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.sql.init.mode", () -> "never");
        registry.add("JWT_SECRET", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("PASSWORD_SETUP_ENCRYPTION_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }
    @MockitoBean PasswordSetupEmailSender passwordSetupEmailSender;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired VillageDraftService drafts;
    @Autowired AssignedNewVillageQueryService queries;
    @Autowired AssignedNewVillageController controller;
    @Autowired VillageSubmissionService submissions;
    @Autowired ReviewCycleQueryService reviews;
    @Autowired WebApplicationContext webContext;

    @Test void assignedEditorProposesSourcedContentWithoutPublishing() throws Exception
    {
        UUID owner = staff(), other = staff(), revisor = staff("REVISOR"), governorate = UUID.randomUUID();
        String code = governorate.toString().substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "Governorate " + code, "Governorate " + code, code);
        UUID village = UUID.randomUUID(), request = UUID.randomUUID(), source = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status,location_description) "
                        + "values (?,?,?,?,'DRAFT',?)", village, governorate, "Draft Arabic", "Draft English", "West of Nablus");
        UUID suggestion = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO visitor_suggestions(id, governorate_id, type, status, source_type, source_value,
                    suggested_arabic_name, suggested_english_name, reviewed_at, visitor_details, wikidata_evidence)
                VALUES (?, ?, 'NEW_VILLAGE', 'ACCEPTED', 'BOOK', 'Original source',
                    'Suggested Arabic', 'Suggested English', CURRENT_TIMESTAMP,
                    '{"historicalOverview":"Visitor history"}'::jsonb,
                    '{"entityId":"Q2915285","elevationMeters":720,"retrievedAt":"2026-11-30T10:00:00Z"}'::jsonb)
                """, suggestion, governorate);
        jdbc.update("insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,title,origin_suggestion_id) "
                        + "values (?,?,?,?,'NEW_VILLAGE','DRAFT','Assigned village',?)",
                request, village, other, owner, suggestion);
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Evidence','UNKNOWN')", source);
        assertEquals(1, queries.list(owner, new VillageDraftSearchRequest(null, 0, 20)).content().stream()
                .filter(item -> request.equals(item.requestId())).count());
        assertTrue(queries.get(owner, request).changes().isEmpty());
        jdbc.update("update villages set status='ARCHIVED' where id=?", village);
        assertEquals("QRY-EDT-VILLAGE-NOT-EDITABLE", assertThrows(DraftException.class,
                () -> queries.get(owner, request)).getCode());
        jdbc.update("update villages set status='DRAFT' where id=?", village);
        assertThrows(DraftException.class, () -> queries.get(other, request));
        String body = "{\"expectedVersion\":0,\"changes\":[{\"targetType\":\"VILLAGE\",\"targetId\":\""
                + village + "\",\"fieldName\":\"historicalOverview\",\"newValue\":\"Documented history\","
                + "\"citations\":[{\"sourceId\":\"" + source + "\"}]}]}";
        SaveVillageDraftRequest input = json.readValue(body, SaveVillageDraftRequest.class);
        var result = drafts.saveAssignedNewVillage(owner, request, input, "edt10-test");
        assertEquals(1, result.version());
        assertEquals(1, result.changes().size());
        assertEquals(1, result.changes().getFirst().citations().size());
        assertEquals("DRAFT", jdbc.queryForObject("select status from villages where id=?", String.class, village));
        assertNull(jdbc.queryForObject("select historical_overview from villages where id=?", String.class, village));
        assertEquals("DRAFT", jdbc.queryForObject("select status from village_content_requests where id=?", String.class, request));
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? "
                + "and action='CONTENT_REQUEST_UPDATED' and entity_type='VILLAGE_CONTENT_REQUEST' "
                + "and actor_user_id=?", Long.class, request, owner));
        assertEquals("QRY-EDT-STALE-VERSION", assertThrows(DraftException.class,
                () -> drafts.saveAssignedNewVillage(owner, request, input, "edt10-test")).getCode());

        var mvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
        var editor = jwt().jwt(token -> token.subject(owner.toString()).claim("role", "EDITOR"))
                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
        var otherEditor = jwt().jwt(token -> token.subject(other.toString()).claim("role", "EDITOR"))
                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
        String path = "/api/v1/editor/new-village-assignments/" + request;
        mvc.perform(get(path).with(editor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.village.englishName").value("Draft English"))
                .andExpect(jsonPath("$.village.governorateId").value(governorate.toString()))
                .andExpect(jsonPath("$.village.locationDescription").value("West of Nablus"))
                .andExpect(jsonPath("$.suggestionEvidence.suggestionId").value(suggestion.toString()))
                .andExpect(jsonPath("$.suggestionEvidence.sourceValue").value("Original source"))
                .andExpect(jsonPath("$.suggestionEvidence.visitorDetails.historicalOverview").value("Visitor history"))
                .andExpect(jsonPath("$.suggestionEvidence.wikidataEvidence.entityId").value("Q2915285"))
                .andExpect(jsonPath("$.suggestionEvidence.wikidataEvidence.retrievedAt").value("2026-11-30T10:00:00Z"))
                .andExpect(jsonPath("$._links.update.method").value("PATCH"));
        jdbc.update("update visitor_suggestions set wikidata_evidence=null where id=?", suggestion);
        mvc.perform(get(path).with(editor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestionEvidence.visitorDetails.historicalOverview").value("Visitor history"))
                .andExpect(jsonPath("$.suggestionEvidence.wikidataEvidence").doesNotExist());
        jdbc.update("update visitor_suggestions set visitor_details=null, wikidata_evidence='{" +
                "\"entityId\":\"Q2915285\"}'::jsonb where id=?", suggestion);
        mvc.perform(get(path).with(editor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestionEvidence.visitorDetails").doesNotExist())
                .andExpect(jsonPath("$.suggestionEvidence.wikidataEvidence.entityId").value("Q2915285"));
        jdbc.update("update visitor_suggestions set wikidata_evidence=null where id=?", suggestion);
        mvc.perform(get(path).with(editor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestionEvidence.suggestionId").value(suggestion.toString()))
                .andExpect(jsonPath("$.suggestionEvidence.visitorDetails").doesNotExist());
        mvc.perform(get(path).with(otherEditor)).andExpect(status().isNotFound());
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/editor/new-village-assignments/" + UUID.randomUUID()).with(editor))
                .andExpect(status().isNotFound());
        var admin = jwt().jwt(token -> token.subject(other.toString()).claim("role", "ADMIN"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mvc.perform(get(path).with(admin)).andExpect(status().isForbidden());
        jdbc.update("update village_content_requests set origin_suggestion_id=null where id=?", request);
        mvc.perform(get(path).with(editor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestionEvidence").doesNotExist());
        mvc.perform(get("/api/v1/editor/new-village-assignments").with(editor))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].requestId").value(request.toString()))
                .andExpect(jsonPath("$.content[0].village.englishName").value("Draft English"))
                .andExpect(jsonPath("$.content[0].suggestionEvidence").doesNotExist());
        mvc.perform(patch(path).with(editor).contentType("application/json")
                        .content("{\"expectedVersion\":1,\"changes\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        mvc.perform(post(path + "/submit").with(otherEditor).contentType("application/json")
                        .content("{\"expectedVersion\":2,\"revisorId\":\"" + revisor + "\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post(path + "/submit").with(editor).contentType("application/json")
                        .content("{\"expectedVersion\":2,\"revisorId\":\"" + revisor + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
        assertEquals(1, reviews.queue(revisor, 0, 20, ReviewQueueSort.NEWEST).content().stream()
                .filter(item -> request.equals(item.requestId())).count());
        assertEquals("NEW_VILLAGE", reviews.detail(revisor, request).requestType());
        assertEquals("DRAFT", jdbc.queryForObject("select status from villages where id=?", String.class, village));

        jdbc.update("update sources set title=? where id=?", "Updated catalog title", source);
        var assignedReviewer = jwt().jwt(token -> token.subject(revisor.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_REVISOR"));
        String reviewPath = "/api/v1/revisor/new-village-drafts/" + village;
        mvc.perform(get("/api/v1/revisor/review-requests").with(assignedReviewer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0]._links.newVillageDraft.href").value(reviewPath));
        mvc.perform(get(reviewPath).with(assignedReviewer))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.requestId").value(request.toString()))
                .andExpect(jsonPath("$.villageId").value(village.toString()))
                .andExpect(jsonPath("$.preparedByEditorId").value(owner.toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.reviewStatus").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.contentSnapshot.changes[0].newValue").value("Documented history"))
                .andExpect(jsonPath("$.sources[0].sourceId").value(source.toString()))
                .andExpect(jsonPath("$.sources[0].title").value("Evidence"))
                .andExpect(jsonPath("$._links.self.href").value(reviewPath))
                .andExpect(jsonPath("$._links.approve.method").value("PUT"))
                .andExpect(jsonPath("$._links.reject.method").value("PATCH"));
        mvc.perform(get("/api/v1/geography/villages/{villageId}", village))
                .andExpect(status().isNotFound());
    }

    @Test void controllerRejectsMissingWrongRoleAndMalformedIdentityBeforeQuery()
    {
        UUID request = UUID.randomUUID();
        assertEquals("QRY-EDT-FORBIDDEN", assertThrows(DraftException.class,
                () -> controller.get(null, request)).getCode());
        Jwt admin = Jwt.withTokenValue("test").header("alg", "HS256")
                .subject(UUID.randomUUID().toString()).claim("role", "ADMIN").build();
        assertEquals("QRY-EDT-FORBIDDEN", assertThrows(DraftException.class,
                () -> controller.get(admin, request)).getCode());
        Jwt malformed = Jwt.withTokenValue("test").header("alg", "HS256")
                .subject("not-a-uuid").claim("role", "EDITOR").build();
        assertEquals("QRY-EDT-INVALID-IDENTITY", assertThrows(DraftException.class,
                () -> controller.get(malformed, request)).getCode());
        Jwt missingSubject = Jwt.withTokenValue("test").header("alg", "HS256")
                .claim("role", "EDITOR").build();
        assertEquals("QRY-EDT-INVALID-IDENTITY", assertThrows(DraftException.class,
                () -> controller.get(missingSubject, request)).getCode());
    }

    private UUID staff() { return staff("EDITOR"); }
    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) "
                        + "values (?,?,'Editor',?,'unused',?)", id, id, id + "@example.test", role);
        return id;
    }
}
