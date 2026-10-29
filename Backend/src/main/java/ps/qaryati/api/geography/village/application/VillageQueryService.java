package ps.qaryati.api.geography.village.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class VillageQueryService {

    private static final String PUBLISHED_STATUS = "PUBLISHED";

    private final VillageRepository villageRepository;

    public VillageQueryService(VillageRepository villageRepository) {
        this.villageRepository = villageRepository;
    }

    // =========================================================
    // 1. List All Published Villages
    // =========================================================

    public List<VillageSummaryResponse> listPublishedVillages() {

        return villageRepository
                .findAllByStatusOrderByEnglishNameAsc(PUBLISHED_STATUS)
                .stream()
                .map(VillageMapper::toSummary)
                .toList();
    }

    // =========================================================
    // 2. Search, Filter and Paginate Published Villages
    // PR #8
    // =========================================================

    public Page<VillageSummaryResponse> searchPublishedVillages(
            String name,
            UUID governorateId,
            int page,
            int size
    ) {

        // Normalize the search term to avoid PostgreSQL LOWER(bytea) errors
        String normalizedName =
                name == null || name.isBlank() ? "" : name.trim();

        // Stable pagination: sort by English name, then ID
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
                        PUBLISHED_STATUS,
                        governorateId,
                        normalizedName,
                        pageable
                )
                .map(VillageMapper::toSummary);
    }

    // =========================================================
    // 3. Get Published Village Details by ID
    // PR #10
    // =========================================================

    public VillageDetailsResponse getPublishedVillageById(UUID id) {

        Village village = villageRepository
                .findByIdAndStatus(id, PUBLISHED_STATUS)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Village not found"
                ));

        return VillageMapper.toDetails(village);
    }
}