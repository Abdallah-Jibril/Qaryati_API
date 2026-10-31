package ps.qaryati.api.contribution.visitorsuggestion.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.contribution.visitorsuggestion.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionAuditRepository;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.geography.governorate.infrastructure.GovernorateRepository;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VisitorSuggestionCommandServiceTest {

    private static final String CORRELATION_ID = "test-correlation-123";

    @Mock
    private VisitorSuggestionRepository suggestionRepository;

    @Mock
    private GovernorateRepository governorateRepository;

    @Mock
    private VisitorSuggestionAuditRepository auditRepository;

    @InjectMocks
    private VisitorSuggestionCommandService service;

    private UUID governorateId;
    private NewVillageSuggestionRequest request;

    @BeforeEach
    void setUp() {

        governorateId = UUID.randomUUID();

        request = new NewVillageSuggestionRequest(
                governorateId,
                "قرية اختبار",
                "Test Village",
                SuggestionSourceType.URL,
                "https://example.org/source",
                "Test Source",
                "Test location",
                new BigDecimal("31.705400"),
                new BigDecimal("35.202400"),
                "Test explanation"
        );
    }

    @Test
    void shouldSaveSuggestionAndRecordAudit() {

        UUID suggestionId = UUID.randomUUID();

        when(governorateRepository.existsById(governorateId))
                .thenReturn(true);

        mockSavedSuggestion(suggestionId);

        UUID result = service.submitNewVillage(
                request,
                CORRELATION_ID
        );

        assertEquals(suggestionId, result);

        verify(governorateRepository).existsById(governorateId);

        verify(suggestionRepository).saveAndFlush(
                argThat(suggestion ->
                        suggestion.getStatus() == SuggestionStatus.SUBMITTED
                                && suggestion.getSuggestedEnglishName()
                                .equals("Test Village")
                )
        );

        verify(auditRepository).recordSubmission(
                suggestionId,
                CORRELATION_ID
        );

        var inOrder = inOrder(suggestionRepository, auditRepository);

        inOrder.verify(suggestionRepository)
                .saveAndFlush(any(VisitorSuggestion.class));

        inOrder.verify(auditRepository)
                .recordSubmission(suggestionId, CORRELATION_ID);
    }

    @Test
    void shouldRejectUnknownGovernorateWithoutSavingOrAudit() {

        when(governorateRepository.existsById(governorateId))
                .thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.submitNewVillage(request, CORRELATION_ID)
        );

        assertEquals(404, exception.getStatusCode().value());

        verify(suggestionRepository, never()).saveAndFlush(any());

        verifyNoInteractions(auditRepository);
    }

    @Test
    void shouldPropagateAuditFailure() {

        UUID suggestionId = UUID.randomUUID();

        when(governorateRepository.existsById(governorateId))
                .thenReturn(true);

        mockSavedSuggestion(suggestionId);

        doThrow(new DataIntegrityViolationException("Audit insert failed"))
                .when(auditRepository)
                .recordSubmission(
                        eq(suggestionId),
                        eq(CORRELATION_ID)
                );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> service.submitNewVillage(request, CORRELATION_ID)
        );

        verify(suggestionRepository).saveAndFlush(
                any(VisitorSuggestion.class)
        );

        verify(auditRepository).recordSubmission(
                suggestionId,
                CORRELATION_ID
        );
    }

    private void mockSavedSuggestion(UUID suggestionId) {

        when(suggestionRepository.saveAndFlush(
                any(VisitorSuggestion.class)
        )).thenAnswer(invocation -> {

            VisitorSuggestion suggestion = invocation.getArgument(0);

            org.springframework.test.util.ReflectionTestUtils.setField(
                    suggestion,
                    "id",
                    suggestionId
            );

            return suggestion;
        });
    }
}