package ps.qaryati.api.visitor.contribution.application;

import org.springframework.stereotype.Service;
import ps.qaryati.api.visitor.contribution.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;
import ps.qaryati.api.visitor.geography.governorate.application.GovernorateQueryService;

import java.util.Optional;

/** Looks up evidence before the suggestion persistence transaction. */
@Service
public class NewVillageEnrichment {
    private final GovernorateQueryService governorates;
    private final VillageEvidenceProvider provider;

    /** Connects the local governorate catalog to the external evidence provider. */
    public NewVillageEnrichment(GovernorateQueryService governorates, VillageEvidenceProvider provider) {
        this.governorates = governorates;
        this.provider = provider;
    }

    /** Looks up evidence using the official names of the request's governorate. */
    public Optional<WikidataEvidence> find(NewVillageSuggestionRequest request) {
        return governorates.listGovernorates().stream()
                .filter(governorate -> governorate.id().equals(request.governorateId()))
                .findFirst()
                .flatMap(governorate -> provider.lookup(new VillageEvidenceProvider.Identity(
                        request.wikidataId(), request.suggestedArabicName(), request.suggestedEnglishName(),
                        governorate.arabicName(), governorate.englishName(),
                        request.latitude(), request.longitude())));
    }
}
