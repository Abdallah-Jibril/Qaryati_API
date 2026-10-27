package ps.qaryati.api.geography.village.application;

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

    // Existing API: Get all published villages
    public List<VillageSummaryResponse> listPublishedVillages() {

        return villageRepository
                .findAllByStatusOrderByEnglishNameAsc(PUBLISHED_STATUS)
                .stream()
                .map(VillageMapper::toSummary)
                .toList();
    }

    // New API: Get published village details by ID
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