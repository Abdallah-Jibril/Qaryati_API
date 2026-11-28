package ps.qaryati.api.geography.village.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.geography.infrastructure.PublicGeographyRevisionRepository;
import ps.qaryati.api.geography.infrastructure.PublicGeographyRevisionRepository.PublishedVillageRevision;
import ps.qaryati.api.geography.village.api.dto.NearbyVillageRequest;
import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageNameRepository;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class VillageQueryService {

    public static final String DEFAULT_PAGE_SIZE = "10";
    private static final String PUBLISHED_STATUS = "PUBLISHED";
    private static final Sort PUBLISHED_SORT = Sort.by("englishName", "id");
    private static final PageRequest DEFAULT_PUBLISHED_PAGE =
            PageRequest.of(0, Integer.parseInt(DEFAULT_PAGE_SIZE), PUBLISHED_SORT);
    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final int COORDINATE_SCALE = 6;

    private final VillageRepository villageRepository;
    private final VillageNameRepository villageNames;
    private final PublicGeographyRevisionRepository revisions;
    private final Cache<String, Page<VillageSummaryResponse>> publishedPageCache = Caffeine.newBuilder()
            .maximumSize(1)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();
    private final Cache<PublishedVillageRevision, VillageDetailsResponse> detailsCache = Caffeine.newBuilder()
            .maximumSize(512)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    public VillageQueryService(VillageRepository villageRepository, VillageNameRepository villageNames,
                               PublicGeographyRevisionRepository revisions) {
        this.villageRepository = villageRepository;
        this.villageNames = villageNames;
        this.revisions = revisions;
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

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page<VillageSummaryResponse> searchPublishedVillages(
            String name,
            UUID governorateId,
            int page,
            int size
    ) {

        if (name == null || name.isBlank()) {
            PageRequest pageable = PageRequest.of(page, size, PUBLISHED_SORT);
            if (governorateId == null && pageable.equals(DEFAULT_PUBLISHED_PAGE)) {
                return publishedPageCache.get(revisions.publishedVillagePageRevision(size),
                        revision -> villageRepository.findAllByStatus(PUBLISHED_STATUS, pageable)
                                .map(VillageMapper::toSummary));
            }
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

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public VillageDetailsResponse getPublishedVillageById(UUID id) {
        PublishedVillageRevision revision = revisions.findPublishedVillageRevision(id)
                .orElseThrow(VillageQueryService::villageNotFound);
        return detailsCache.get(revision, version -> VillageMapper.toDetails(requirePublishedVillage(version.villageId())));
    }

    private Village requirePublishedVillage(UUID id) {
        return villageRepository
                .findByIdAndStatus(id, PUBLISHED_STATUS)
                .orElseThrow(VillageQueryService::villageNotFound);
    }

    private static ResponseStatusException villageNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Village not found");
    }

    public Page<NearbyVillage> findNearbyVillages(NearbyVillageRequest request) {
        Coordinates center = searchCenter(request);
        double radiusKm = request.radiusKm().doubleValue();
        double latitudeRange = Math.toDegrees(radiusKm / EARTH_RADIUS_KM);
        BigDecimal south = BigDecimal.valueOf(center.latitude() - latitudeRange).setScale(COORDINATE_SCALE, RoundingMode.FLOOR);
        BigDecimal north = BigDecimal.valueOf(center.latitude() + latitudeRange).setScale(COORDINATE_SCALE, RoundingMode.CEILING);

        List<NearbyVillage> matches = villageRepository
                .findAllByStatusAndLatitudeBetween(PUBLISHED_STATUS, south, north)
                .stream()
                .filter(village -> !village.getId().equals(request.villageId()))
                .map(village -> new NearbyVillage(village, distanceKm(center, village)))
                .filter(village -> village.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyVillage::distanceKm)
                        .thenComparing(village -> village.village().getId()))
                .toList();

        PageRequest pageable = PageRequest.of(request.page(), request.size());
        int start = (int) Math.min(pageable.getOffset(), matches.size());
        int end = start + Math.min(pageable.getPageSize(), matches.size() - start);
        return new PageImpl<>(matches.subList(start, end), pageable, matches.size());
    }

    private Coordinates searchCenter(NearbyVillageRequest request) {
        if (request.villageId() == null) {
            return new Coordinates(request.latitude().doubleValue(), request.longitude().doubleValue());
        }
        Village village = requirePublishedVillage(request.villageId());
        if (village.getLatitude() == null) {
            throw new VillageLocationUnavailableException();
        }
        return new Coordinates(village.getLatitude().doubleValue(), village.getLongitude().doubleValue());
    }

    private static double distanceKm(Coordinates center, Village village) {
        double originLatitude = Math.toRadians(center.latitude());
        double targetLatitude = Math.toRadians(village.getLatitude().doubleValue());
        double halfLatitudeDelta = Math.sin((targetLatitude - originLatitude) / 2);
        double halfLongitudeDelta = Math.sin(Math.toRadians(village.getLongitude().doubleValue() - center.longitude()) / 2);
        double haversine = halfLatitudeDelta * halfLatitudeDelta
                + Math.cos(originLatitude) * Math.cos(targetLatitude) * halfLongitudeDelta * halfLongitudeDelta;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.min(1, haversine)));
    }

    public record NearbyVillage(Village village, double distanceKm) {
    }

    private record Coordinates(double latitude, double longitude) {
    }
}
