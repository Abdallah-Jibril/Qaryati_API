package ps.qaryati.api.reference.source.infrastructure;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies an upgrade from the official V12 schema without altering existing records. */
class CitationAssessmentHistoryMigrationTest
{
    @Test void upgradesExistingSchemaAndPreservesData()
    {
        try (var postgres = new PostgreSQLContainer<>("postgres:18-alpine"))
        {
            postgres.start();
            var dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(),
                    postgres.getUsername(), postgres.getPassword());
            Flyway.configure().dataSource(dataSource).target(MigrationVersion.fromVersion("12"))
                    .load().migrate();
            var jdbc = new JdbcTemplate(dataSource);
            UUID governorate = UUID.randomUUID();
            UUID village = UUID.randomUUID();
            jdbc.update("INSERT INTO governorates(id, arabic_name, english_name, code) VALUES (?, ?, ?, ?)",
                    governorate, "محافظة اختبار", "Test Governorate", "TST999");
            jdbc.update("INSERT INTO villages(id, governorate_id, arabic_name, english_name, status) "
                            + "VALUES (?, ?, ?, ?, 'PUBLISHED')",
                    village, governorate, "قرية اختبار", "Test Village");
            UUID editor = UUID.randomUUID();
            UUID revisor = UUID.randomUUID();
            UUID request = UUID.randomUUID();
            UUID cycle = UUID.randomUUID();
            jdbc.update("INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, role) "
                            + "VALUES (?, ?, 'Editor', ?, 'unused', 'EDITOR')",
                    editor, editor, editor + "@example.test");
            jdbc.update("INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, role) "
                            + "VALUES (?, ?, 'Revisor', ?, 'unused', 'REVISOR')",
                    revisor, editor, revisor + "@example.test");
            jdbc.update("INSERT INTO village_content_requests(id, village_id, created_by_staff_id, "
                            + "assigned_editor_id, type, status, current_review_cycle, title, submitted_at) "
                            + "VALUES (?, ?, ?, ?, 'UPDATE_VILLAGE', 'REJECTED', 1, 'Existing proposal', now())",
                    request, village, editor, editor);
            jdbc.update("INSERT INTO review_cycles(id, request_id, reviewer_id, cycle_number, status, "
                            + "submitted_at, decision, decision_reason, decided_at, content_snapshot, "
                            + "source_snapshot, snapshot_hash) VALUES (?, ?, ?, 1, 'REJECTED', now(), "
                            + "'REJECTED', 'Existing feedback', now(), '[]'::jsonb, '{}'::jsonb, 'old-hash')",
                    cycle, request, revisor);

            Flyway.configure().dataSource(dataSource).load().migrate();

            assertEquals(13, jdbc.queryForObject("SELECT MAX(installed_rank) FROM flyway_schema_history",
                    Integer.class));
            assertEquals("PUBLISHED", jdbc.queryForObject("SELECT status FROM villages WHERE id = ?",
                    String.class, village));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM review_cycle_citation_assessments",
                    Integer.class));
            assertFalse(jdbc.queryForObject("SELECT assessment_history_complete FROM review_cycles WHERE id = ?",
                    Boolean.class, cycle));
            assertEquals("Existing feedback", jdbc.queryForObject(
                    "SELECT decision_reason FROM review_cycles WHERE id = ?", String.class, cycle));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "UPDATE review_cycles SET assessment_history_complete = TRUE WHERE id = ?", cycle));

            UUID assessment = UUID.randomUUID();
            jdbc.update("INSERT INTO review_cycle_citation_assessments(id, review_cycle_id, citation_id, "
                            + "content_change_id, source_id, citation_snapshot, source_snapshot, "
                            + "evidence_status, assessed_by, assessed_at) VALUES (?, ?, ?, ?, ?, "
                            + "'{}'::jsonb, '{}'::jsonb, 'ACCEPTED', ?, now())",
                    assessment, cycle, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), revisor);
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "UPDATE review_cycle_citation_assessments SET evidence_status = 'REJECTED' WHERE id = ?",
                    assessment));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "DELETE FROM review_cycle_citation_assessments WHERE id = ?", assessment));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "DELETE FROM review_cycles WHERE id = ?", cycle));
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM review_cycle_citation_assessments WHERE id = ?",
                    Integer.class, assessment));
        }
    }
}
