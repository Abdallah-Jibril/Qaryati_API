package ps.qaryati.api.revisor.citationassessment.infrastructure;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.revisor.citationassessment.api.dto.AssessCitationRequest;
import ps.qaryati.api.revisor.citationassessment.application.*;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class CitationAssessmentPostgresIntegrationTest extends PostgresIntegrationTest
{
    private static final String CITATIONS_PATH = "/api/v1/revisor/source-citations";

    @Autowired JdbcTemplate jdbc;
    @Autowired CitationAssessmentQueryRepository queries;
    @Autowired CitationAssessmentCommandService commands;
    @Autowired WebApplicationContext webContext;
    private UUID revisor, otherRevisor, citation, request;

    @BeforeEach void seed()
    {
        revisor = staff("REVISOR");
        otherRevisor = staff("REVISOR");
        UUID governorate = UUID.randomUUID(), village = UUID.randomUUID(), source = UUID.randomUUID();
        request = UUID.randomUUID();
        UUID change = UUID.randomUUID();
        citation = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "A" + shortId(governorate), "E" + shortId(governorate), shortId(governorate).toUpperCase());
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,?,?,'PUBLISHED')",
                village, governorate, "Village A", "Village E");
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK',?,'ACADEMIC')",
                source, "Assessment source " + shortId(source));
        jdbc.update("""
                insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,
                    current_review_cycle,title,submitted_at)
                values (?,?,?,?, 'UPDATE_VILLAGE','PENDING_REVIEW',1,'Review request',CURRENT_TIMESTAMP)
                """, request, village, revisor, revisor);
        jdbc.update("""
                insert into content_changes(id,request_id,operation,target_type,target_record_id,field_name,
                    old_value,new_value,change_reason,conflict_key)
                values (?,?,'UPDATE','VILLAGE',?,'historicalOverview','"Old"'::jsonb,'"New"'::jsonb,
                    'Correction','VILLAGE:test:historicalOverview')
                """, change, request, village);
        jdbc.update("""
                insert into review_cycles(request_id,reviewer_id,cycle_number,status,submitted_at,
                    content_snapshot,source_snapshot,snapshot_hash,assessment_history_complete)
                values (?,?,1,'IN_REVIEW',CURRENT_TIMESTAMP,'{}'::jsonb,
                    jsonb_build_object('schemaVersion',1,'citations',jsonb_build_array(
                        jsonb_build_object('citationId',?::text,'contentChangeId',?::text,
                            'sourceId',?::text,'sourceType','BOOK','title','Source',
                            'authorityType','UNKNOWN','referenceNote','Page supports the proposed value.'))),
                    ?,TRUE)
                """, request, revisor, citation, change, source, UUID.randomUUID().toString());
        jdbc.update("insert into source_citations(id,source_id,content_change_id,reference_note) values (?,?,?,?)",
                citation, source, change, "Page supports the proposed value.");
    }

    @Test void queueContainsOnlyCitationsForEditorSelectedActiveCycleRevisorAndFiltersStatus()
    {
        assertAll(
                () -> assertEquals(1, queries.findAssigned(revisor, EvidenceStatus.PENDING, 0, 20).getTotalElements()),
                () -> assertEquals(0, queries.findAssigned(otherRevisor, EvidenceStatus.PENDING, 0, 20).getTotalElements()),
                () -> assertEquals(0, queries.findAssigned(revisor, EvidenceStatus.ACCEPTED, 0, 20).getTotalElements()));
        assertEquals("Assessment source", queries.findAssignedById(revisor, citation).orElseThrow()
                .sourceTitle().substring(0, 17));
    }

    @Test void assessmentPersistsMetadataAndAuditIdentity()
    {
        commands.assess(revisor, citation,
                new AssessCitationRequest(EvidenceStatus.REJECTED, "  It does not support the value.  "), "integration");
        Map<String, Object> row = jdbc.queryForMap(
                "select evidence_status, assessed_by, assessed_at, assessment_note from source_citations where id=?", citation);
        assertAll(() -> assertEquals("REJECTED", row.get("evidence_status")),
                () -> assertEquals(revisor, row.get("assessed_by")),
                () -> assertNotNull(row.get("assessed_at")),
                () -> assertEquals("It does not support the value.", row.get("assessment_note")),
                () -> assertEquals("REVISOR", jdbc.queryForObject(
                        "select actor_role from audit_logs where entity_id=?", String.class, citation)));
    }

    @Test void assignedRevisorCanReadTheQueueAndAnAddedRecordsCitation() throws Exception
    {
        jdbc.update("""
                update content_changes
                set operation = 'ADD', target_type = 'HISTORICAL_EVENT', target_record_id = null,
                    field_name = null, old_value = null, new_value = '{"title":"Recorded event"}'::jsonb
                where request_id = ?
                """, request);
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
        var identity = jwt().jwt(token -> token.subject(revisor.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_REVISOR"));

        mvc.perform(get(CITATIONS_PATH).with(identity))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].citationId").value(citation.toString()))
                .andExpect(jsonPath("$.content[0]._links.self.href").value(CITATIONS_PATH + "/" + citation))
                .andExpect(jsonPath("$.content[0].evidenceStatus").value("PENDING"))
                .andExpect(jsonPath("$.content[0].source.type").value("BOOK"));

        mvc.perform(get(CITATIONS_PATH + "/{citationId}", citation).with(identity))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citationId").value(citation.toString()))
                .andExpect(jsonPath("$.operation").value("ADD"))
                .andExpect(jsonPath("$.oldValue").isEmpty())
                .andExpect(jsonPath("$.newValue.title").value("Recorded event"))
                .andExpect(jsonPath("$._links.assess.method").value("PUT"));

        commands.assess(revisor, citation, new AssessCitationRequest(EvidenceStatus.ACCEPTED, null), "citation-navigation");
        mvc.perform(get(CITATIONS_PATH + "/{citationId}", citation).with(identity))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.assess").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value(CITATIONS_PATH + "/" + citation));
    }

    @Test void databaseLifecycleConstraintRejectsIncompleteAssessment()
    {
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "update source_citations set evidence_status='ACCEPTED' where id=?", citation));
    }

    @Test void rowLockAllowsOnlyOneConcurrentAssessment() throws Exception
    {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Object> accepted = () -> assessAfter(start, EvidenceStatus.ACCEPTED, null);
        Callable<Object> rejected = () -> assessAfter(start, EvidenceStatus.REJECTED, "Unsupported.");
        Future<Object> first = executor.submit(accepted);
        Future<Object> second = executor.submit(rejected);
        start.countDown();
        List<Object> outcomes = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        executor.shutdownNow();
        assertEquals(1, outcomes.stream().filter(CitationAssessmentStateException.class::isInstance).count());
        assertNotEquals("PENDING", jdbc.queryForObject(
                "select evidence_status from source_citations where id=?", String.class, citation));
    }

    private Object assessAfter(CountDownLatch start, EvidenceStatus status, String note) throws InterruptedException
    {
        start.await();
        try { return commands.assess(revisor, citation, new AssessCitationRequest(status, note), "concurrent"); }
        catch (CitationAssessmentStateException exception) { return exception; }
    }

    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role)
                values (?,?,'Assessment Revisor',?,'unused',?)
                """, id, id, id + "@example.test", role);
        return id;
    }
    private static String shortId(UUID id) { return id.toString().substring(0, 8); }
}
