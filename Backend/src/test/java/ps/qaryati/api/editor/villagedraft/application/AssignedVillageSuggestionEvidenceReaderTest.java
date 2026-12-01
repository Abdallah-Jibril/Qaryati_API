package ps.qaryati.api.editor.villagedraft.application;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;
import ps.qaryati.api.visitor.contribution.domain.VisitorSuggestion;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssignedVillageSuggestionEvidenceReaderTest {
    private final VisitorSuggestionRepository repository = mock(VisitorSuggestionRepository.class);
    private final AssignedVillageSuggestionEvidenceReader reader = new AssignedVillageSuggestionEvidenceReader(repository);

    @Test void missingReferenceNeverQueriesRepository() {
        assertTrue(reader.find(null).isEmpty());
        verifyNoInteractions(repository);
    }

    @Test void missingOrUnacceptedSuggestionIsOmitted() {
        UUID id = UUID.randomUUID();
        assertTrue(reader.find(id).isEmpty());
        var suggestion = VisitorSuggestion.createNewVillage(UUID.randomUUID(), "Arabic", "English",
                SuggestionSourceType.BOOK, "Book", null, null, null, null, null);
        when(repository.findById(id)).thenReturn(Optional.of(suggestion));
        assertTrue(reader.find(id).isEmpty());
        suggestion.accept(Instant.parse("2026-11-30T10:00:00Z"));
        var result = reader.find(id).orElseThrow();
        assertEquals("Arabic", result.arabicName());
        assertEquals("Book", result.sourceValue());
        assertNull(result.visitorDetails());
        assertNull(result.wikidataEvidence());
    }

    @Test void persistenceCorruptionIsNotReportedAsMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenThrow(new IllegalStateException("Malformed stored JSON"));
        assertThrows(IllegalStateException.class, () -> reader.find(id));
    }

    @Test void acceptedCorrectionCannotSupplyNewVillageEvidence() {
        UUID id = UUID.randomUUID();
        var correction = VisitorSuggestion.createCorrection(UUID.randomUUID(), "arabicName", "Other",
                SuggestionSourceType.BOOK, "Book", null, null);
        correction.accept(Instant.parse("2026-11-30T10:00:00Z"));
        when(repository.findById(id)).thenReturn(Optional.of(correction));
        assertTrue(reader.find(id).isEmpty());
    }
}
