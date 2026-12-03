package ps.qaryati.api.audit.domain;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AuditContextTest
{
    @Test void legacyEditorContextPreservesEditorRole()
    {
        UUID editor = UUID.randomUUID();
        AuditLog log = new AuditLog(new AuditContext(editor, UUID.randomUUID(), UUID.randomUUID(), "correlation"),
                new AuditEvent("CONTENT_REQUEST_UPDATED", "SOURCE_CITATION", UUID.randomUUID(), "UPDATED"),
                null, null, "{}");
        assertEquals("EDITOR", ReflectionTestUtils.getField(log, "actorRole"));
        assertEquals(editor, ReflectionTestUtils.getField(log, "actorUserId"));
    }

    @Test void explicitRevisorContextUsesRevisorRole()
    {
        UUID revisor = UUID.randomUUID();
        AuditLog log = new AuditLog(new AuditContext(revisor, "REVISOR", UUID.randomUUID(), UUID.randomUUID(),
                "correlation"), new AuditEvent("CONTENT_REQUEST_UPDATED", "SOURCE_CITATION", UUID.randomUUID(),
                "CITATION_ASSESSED"), null, null, "{}");
        assertEquals("REVISOR", ReflectionTestUtils.getField(log, "actorRole"));
    }
}
