package ps.qaryati.api.audit.savedview;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewFilters;
import ps.qaryati.api.audit.savedview.api.dto.SaveAuditLogViewRequest;
import ps.qaryati.api.audit.savedview.application.AuditLogSavedViewException;
import ps.qaryati.api.audit.savedview.application.AuditLogSavedViewService;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class AuditLogSavedViewPostgresTest extends PostgresIntegrationTest
{
    @Autowired AuditLogSavedViewService service;
    @Autowired JdbcTemplate jdbc;

    @Test void persistsScopesUpdatesAndUniquelyNamesRevisorViews()
    {
        UUID owner = revisor();
        UUID other = revisor();
        var request = new SaveAuditLogViewRequest("My audit view",
                new AuditLogSavedViewFilters("REVIEW_APPROVED", UUID.randomUUID(), null, null));

        var created = service.create(owner, request);
        UUID createdId = created.id();
        var duplicateRequest = new SaveAuditLogViewRequest("my AUDIT view", request.filters());
        assertEquals(1, service.list(owner).content().size());
        assertEquals(0, service.list(other).content().size());
        assertEquals("REVIEW_APPROVED", jdbc.queryForObject(
                "select action from audit_log_saved_views where id=?", String.class, createdId));
        assertEquals("QRY-AUD-002", assertThrows(AuditLogSavedViewException.class,
                () -> service.update(other, createdId, request)).getCode());
        assertEquals("QRY-AUD-003", assertThrows(AuditLogSavedViewException.class,
                () -> service.create(owner, duplicateRequest)).getCode());

        var updated = service.update(owner, createdId,
                new SaveAuditLogViewRequest("Decisions", new AuditLogSavedViewFilters(null, null, null, null)));
        assertEquals("Decisions", updated.name());
        assertEquals(1, service.list(owner).content().size());
    }

    private UUID revisor()
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) "
                        + "values (?,?,?,?,'unused','REVISOR')",
                id, id, "Saved View Revisor", id + "@example.test");
        return id;
    }
}
