package ps.qaryati.api.geography.village.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.util.List;
import java.util.UUID;

@Service
public class VillageQueryService {

    private final VillageRepository villageRepository;

    public VillageQueryService(VillageRepository villageRepository) {
        this.villageRepository = villageRepository;
    }

    public List<VillageSummaryResponse> listPublishedVillages() {
        return villageRepository
                .findAllByStatusOrderByEnglishNameAsc("PUBLISHED")
                .stream()
                .map(VillageMapper::toSummary)
                .toList();
    }

    public Page<VillageSummaryResponse> searchPublishedVillages(
            String name,
            UUID governorateId,
            int page,
            int size
    ) {

        // Use an empty string instead of null to avoid LOWER(bytea)
        String normalizedName =
                name == null || name.isBlank() ? "" : name.trim();

        // Sort villages by English name, then ID for stable pagination
        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.asc("englishName"),
                        Sort.Order.asc("id")
                )
        );

        return villageRepository
                .searchPublishedVillages(
                        "PUBLISHED",
                        governorateId,
                        normalizedName,
                        pageable
                )
                .map(VillageMapper::toSummary);
    }
}