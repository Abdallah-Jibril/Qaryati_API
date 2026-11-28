package ps.qaryati.api.geography.village.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageNameRepository;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class VillageQueryService {

    private static final String PUBLISHED_STATUS = "PUBLISHED";

    private final VillageRepository villageRepository;
    private final VillageNameRepository villageNames;

    public VillageQueryService(VillageRepository villageRepository, VillageNameRepository villageNames) {
        this.villageRepository = villageRepository;
        this.villageNames = villageNames;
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

        if (name == null || name.isBlank()) {
            PageRequest pageable = PageRequest.of(page, size, Sort.by("englishName", "id"));
            Page<Village> result = governorateId == null
                    ? villageRepository.findAllByStatus(PUBLISHED_STATUS, pageable)
                    : villageRepository.findAllByStatusAndGovernorateId(PUBLISHED_STATUS, governorateId, pageable);
            return result.map(VillageMapper::toSummary);
        }

        PageRequest pageable = PageRequest.of(page, size);
        String query = VillageNameSearch.normalize(name);
        if (query.isEmpty()) {
            return Page.empty(pageable);
        }

        List<VillageSummaryResponse> candidates = governorateId == null
                ? villageRepository.findSummariesByStatus(PUBLISHED_STATUS)
                : villageRepository.findSummariesByStatusAndGovernorateId(PUBLISHED_STATUS, governorateId);
        if (candidates.isEmpty()) {
            return Page.empty(pageable);
        }

        List<UUID> ids = candidates.stream().map(VillageSummaryResponse::id).toList();
        Map<UUID, List<String>> alternativeNames = villageNames.findSearchNamesByVillageIdIn(ids).stream()
                .collect(Collectors.groupingBy(VillageNameRepository.SearchName::getVillageId,
                        Collectors.mapping(VillageNameRepository.SearchName::getName, Collectors.toList())));
        List<VillageSummaryResponse> results = VillageNameSearch.rank(query, candidates, alternativeNames);
        int start = (int) Math.min(pageable.getOffset(), results.size());
        int end = start + Math.min(size, results.size() - start);
        return new PageImpl<>(results.subList(start, end), pageable, results.size());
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
