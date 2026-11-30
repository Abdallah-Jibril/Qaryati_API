package ps.qaryati.api.visitor.contribution.application;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.visitor.contribution.api.VisitorSuggestionController;
import ps.qaryati.api.visitor.contribution.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.visitor.contribution.api.dto.VillageProposalRequest;
import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionAuditRepository;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@SpringBootTest
class VisitorSuggestionRollbackIntegrationTest extends PostgresIntegrationTest {

    private static final String TEST_CORRELATION_ID =
            "rollback-test-correlation";

    @Autowired
    private VisitorSuggestionCommandService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private VisitorSuggestionController controller;

    @Autowired
    private VisitorSuggestionRepository suggestions;

    @MockitoBean
    private VillageEvidenceProvider provider;

    @MockitoBean
    private VisitorSuggestionAuditRepository auditRepository;

    @Test
    void fetchesEvidenceBeforeTheWriteTransactionAndPersistsBothSourcesIndependently() {
        UUID governorate = jdbcTemplate.queryForObject(
                "SELECT id FROM governorates WHERE english_name = 'Bethlehem'", UUID.class);
        var evidence = new WikidataEvidence("Q2915285", "Q247037", Instant.parse("2026-11-30T10:00:00Z"),
                new BigDecimal("31.724722"), new BigDecimal("35.136667"), new BigDecimal("720"), null, null);
        when(provider.lookup(any())).thenAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "Outbound provider calls must not run in the persistence transaction");
            VillageEvidenceProvider.Identity identity = invocation.getArgument(0);
            assertEquals("Bethlehem", identity.governorateEnglishName());
            return Optional.of(evidence);
        });
        doAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(),
                    "Suggestion audit must share the write transaction");
            UUID suggestion = invocation.getArgument(0);
            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM visitor_suggestions WHERE id = ?", Integer.class, suggestion));
            return null;
        }).when(auditRepository).recordSubmission(any(), any());

        var details = new VillageProposalRequest(null, new BigDecimal("701"), null, null, null, null, null);
        var request = new NewVillageSuggestionRequest(governorate, "بتير", "Battir", SuggestionSourceType.BOOK,
                "QA fixture", null, null, new BigDecimal("31.725000"), new BigDecimal("35.137000"),
                null, details, "Q2915285");
        var result = controller.submitNewVillage(request, new MockHttpServletRequest()).getBody();
        assertNotNull(result);
        try {
            assertEquals(SuggestionStatus.SUBMITTED, result.status());
            var saved = suggestions.findById(result.id()).orElseThrow();
            assertEquals(request.latitude(), saved.getLatitude());
            assertEquals(request.longitude(), saved.getLongitude());
            assertEquals(details.toProposal(), saved.getVisitorDetails());
            assertEquals(evidence, saved.getWikidataEvidence());
        } finally {
            suggestions.deleteById(result.id());
        }
    }

    @Test
    void shouldRollbackSuggestionWhenAuditFails() {

        UUID governorateId = jdbcTemplate.queryForObject(
                "SELECT id FROM governorates LIMIT 1",
                UUID.class
        );

        assertNotNull(governorateId);

        String uniqueName =
                "Rollback Test " + UUID.randomUUID();

        NewVillageSuggestionRequest request =
                new NewVillageSuggestionRequest(
                        governorateId,
                        "قرية اختبار",
                        uniqueName,
                        SuggestionSourceType.URL,
                        "https://example.org/rollback-test",
                        "Rollback Test Source",
                        "Test location",
                        null,
                        null,
                        "Testing transaction rollback"
                );

        doThrow(
                new DataIntegrityViolationException(
                        "Simulated audit failure"
                )
        )
                .when(auditRepository)
                .recordSubmission(
                        any(UUID.class),
                        any(String.class)
                );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> service.submitNewVillage(
                        request,
                        TEST_CORRELATION_ID
                )
        );

        Integer savedCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM visitor_suggestions
                WHERE suggested_english_name = ?
                """,
                Integer.class,
                uniqueName
        );

        assertEquals(
                0,
                savedCount,
                "Suggestion must be rolled back when audit fails"
        );
    }
}
