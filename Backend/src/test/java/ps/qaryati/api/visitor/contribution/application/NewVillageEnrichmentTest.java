package ps.qaryati.api.visitor.contribution.application;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.visitor.contribution.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;
import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.application.GovernorateQueryService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewVillageEnrichmentTest {
    private final GovernorateQueryService governorates = mock(GovernorateQueryService.class);
    private final VillageEvidenceProvider provider = mock(VillageEvidenceProvider.class);
    private final NewVillageEnrichment enrichment = new NewVillageEnrichment(governorates, provider);
    private final UUID id = UUID.randomUUID();

    @Test
    void usesOnlyNamesAndContextFromTheSelectedGovernorate() {
        when(governorates.listGovernorates()).thenReturn(List.of(
                new GovernorateSummaryResponse(UUID.randomUUID(), "NBS", "نابلس", "Nablus"),
                new GovernorateSummaryResponse(id, "BTL", "بيت لحم", "Bethlehem")));
        var identity = new VillageEvidenceProvider.Identity("Q2915285", "بتير", "Battir",
                "بيت لحم", "Bethlehem", null, null);
        var evidence = new WikidataEvidence("Q2915285", "Q247037", Instant.EPOCH,
                new BigDecimal("31.724722"), new BigDecimal("35.136667"), null, null, null);
        when(provider.lookup(identity)).thenReturn(Optional.of(evidence));
        assertEquals(evidence, enrichment.find(request()).orElseThrow());
        verify(provider).lookup(identity);
    }

    @Test
    void unknownGovernorateDoesNotSpendProviderBudget() {
        when(governorates.listGovernorates()).thenReturn(List.of());
        assertTrue(enrichment.find(request()).isEmpty());
        verifyNoInteractions(provider);
    }

    private NewVillageSuggestionRequest request() {
        return new NewVillageSuggestionRequest(id, "بتير", "Battir", SuggestionSourceType.BOOK,
                "QA source", null, null, null, null, null, null, "Q2915285");
    }
}
