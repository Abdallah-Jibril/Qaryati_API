package ps.qaryati.api.editor.reviewfeedback.infrastructure;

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
import ps.qaryati.api.editor.reviewfeedback.application.EditorReviewFeedbackService;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class EditorReviewFeedbackPostgresTest
{
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("edt07_isolated").withUsername("edt07_test").withPassword("edt07_test");

    @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry)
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
    @Autowired EditorReviewFeedbackService feedback;

    @Test void readsHistoricalCyclesWithoutChangingDatabase()
    {
        UUID editor = staff("EDITOR"), other = staff("EDITOR"), revisor = staff("REVISOR");
        UUID governorate = jdbc.queryForObject("select id from governorates limit 1", UUID.class);
        UUID village = UUID.randomUUID(), request = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,'Village AR','Village EN','PUBLISHED')",
                village, governorate);
        jdbc.update("""
                insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,
                  current_review_cycle,title,submitted_at)
                values (?,?,?,?,'UPDATE_VILLAGE','REJECTED',2,'Proposal',CURRENT_TIMESTAMP)
                """, request, village, editor, editor);
        UUID old = cycle(request, revisor, 1, "First reason");
        UUID current = cycle(request, revisor, 2, "Second reason");
        UUID citation = UUID.randomUUID(), source = UUID.randomUUID();
        jdbc.update("""
                insert into review_cycle_citation_assessments(review_cycle_id,citation_id,content_change_id,
                  source_id,citation_snapshot,source_snapshot,evidence_status,assessment_note,assessed_by,assessed_at)
                values (?,?,?,?,'{"referenceNote":"page 12"}'::jsonb,'{"title":"Book"}'::jsonb,
                  'REJECTED','Source is unreliable',?,CURRENT_TIMESTAMP)
                """, current, citation, UUID.randomUUID(), source, revisor);

        var result = feedback.get(editor, request);
        assertEquals("REJECTED", result.status());
        assertEquals(2, result.reviewCycles().size());
        assertEquals(current, result.reviewCycles().getFirst().reviewCycleId());
        assertEquals(old, result.reviewCycles().get(1).reviewCycleId());
        assertEquals("Second reason", result.reviewCycles().getFirst().reviewComment());
        assertEquals("Revisor", result.reviewCycles().getFirst().reviewer().fullName());
        assertTrue(result.reviewCycles().getFirst().assessmentHistoryComplete());
        assertFalse(result.reviewCycles().get(1).assessmentHistoryComplete());
        assertEquals(1, result.reviewCycles().getFirst().citationAssessments().size());
        var assessment = result.reviewCycles().getFirst().citationAssessments().getFirst();
        assertEquals(citation, assessment.citationId());
        assertEquals(source, assessment.sourceId());
        assertEquals("Source is unreliable", assessment.assessmentNote());
        assertEquals("page 12", assessment.citationSnapshot().get("referenceNote").asText());
        assertEquals("Book", assessment.sourceSnapshot().get("title").asText());
        assertTrue(result.reviewCycles().get(1).citationAssessments().isEmpty());
        assertEquals(404, assertThrows(DraftException.class, () -> feedback.get(other, request)).getStatus().value());
        assertEquals(2L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, request));
        assertEquals(0L, jdbc.queryForObject("select count(*) from audit_logs where request_id=?", Long.class, request));

        UUID pending = UUID.randomUUID();
        jdbc.update("""
                insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,
                  current_review_cycle,title,submitted_at)
                values (?,?,?,?,'UPDATE_VILLAGE','PENDING_REVIEW',1,'Pending',CURRENT_TIMESTAMP)
                """, pending, village, editor, editor);
        jdbc.update("""
                insert into review_cycles(request_id,reviewer_id,cycle_number,status,submitted_at,
                  content_snapshot,source_snapshot,snapshot_hash)
                values (?,?,1,'IN_REVIEW',CURRENT_TIMESTAMP,'[]'::jsonb,'[]'::jsonb,'test-hash')
                """, pending, revisor);
        var pendingCycle = feedback.get(editor, pending).reviewCycles().getFirst();
        assertNull(pendingCycle.reviewedAt());
        assertNull(pendingCycle.reviewComment());
        assertNull(pendingCycle.withdrawnAt());

        jdbc.update("update village_content_requests set status='DRAFT' where id=?", pending);
        jdbc.update("update review_cycles set status='WITHDRAWN', withdrawn_at=CURRENT_TIMESTAMP where request_id=?",
                pending);
        var withdrawnCycle = feedback.get(editor, pending).reviewCycles().getFirst();
        assertEquals("WITHDRAWN", withdrawnCycle.status());
        assertNotNull(withdrawnCycle.withdrawnAt());
        assertNull(withdrawnCycle.reviewedAt());
    }

    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) values (?,?,?,?,'unused',?)",
                id, id, "REVISOR".equals(role) ? "Revisor" : "Editor", id + "@example.test", role);
        return id;
    }

    private UUID cycle(UUID request, UUID revisor, int number, String reason)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into review_cycles(id,request_id,reviewer_id,cycle_number,status,submitted_at,decision,
                  decision_reason,decided_at,content_snapshot,source_snapshot,snapshot_hash,assessment_history_complete)
                values (?,?,?,?,'REJECTED',CURRENT_TIMESTAMP,'REJECTED',?,CURRENT_TIMESTAMP,'[]'::jsonb,
                  '[]'::jsonb,'test-hash',?)
                """, id, request, revisor, number, reason, number == 2);
        return id;
    }
}
