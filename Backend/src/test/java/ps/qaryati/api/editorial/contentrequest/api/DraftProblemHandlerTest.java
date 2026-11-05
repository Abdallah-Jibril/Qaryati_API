package ps.qaryati.api.editorial.contentrequest.api;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import ps.qaryati.api.editorial.contentrequest.application.DraftException;
import ps.qaryati.api.editorial.contentrequest.domain.VillageContentRequest;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import java.sql.SQLException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class DraftProblemHandlerTest
{
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/v1/editor/villages/test");

    @Test void mapsKnownUniqueConstraintsToConflict()
    {
        for (String name : new String[] {"uq_content_requests_editor_village_draft",
                "uq_content_changes_unapplied_field", "uq_source_citations_reference"})
        {
            var cause = new ConstraintViolationException("duplicate", new SQLException(), name);
            var response = handler.handleDataIntegrityViolation(new DataIntegrityViolationException("duplicate", cause), request);
            assertEquals(409, response.getStatusCode().value());
            assertEquals("QRY-EDT-DUPLICATE", response.getBody().errorCode());
        }
    }
    @Test void doesNotMaskUnknownIntegrityFailuresAsConflict()
    {
        var response = handler.handleDataIntegrityViolation(new DataIntegrityViolationException("unknown failure"), request);
        assertEquals(500, response.getStatusCode().value());
    }
    @Test void mapsOptimisticLockToConflict()
    {
        var response = handler.handleOptimisticLock(
                new ObjectOptimisticLockingFailureException(VillageContentRequest.class, UUID.randomUUID()), request);
        assertEquals(409, response.getStatusCode().value());
    }
    @Test void preservesAggregatedFieldErrorLocations()
    {
        var response = handler.handleDraft(DraftException.invalid("changes[0].newValue", "Invalid value"), request);
        assertEquals(400, response.getStatusCode().value());
        assertEquals("changes[0].newValue", response.getBody().fieldErrors().getFirst().field());
        assertNotNull(response.getBody().correlationId());
    }
}
