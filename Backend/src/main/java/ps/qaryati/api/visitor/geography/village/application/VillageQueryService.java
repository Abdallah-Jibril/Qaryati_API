package ps.qaryati.api.visitor.geography.village.application;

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

import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository;
import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository.PublishedVillageRevision;
import ps.qaryati.api.visitor.geography.village.api.dto.NearbyVillageRequest;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageNameRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Resolves public village reads using published rows. A page revision and its content share one database snapshot. */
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
    private final VillageHighlightsReader highlights;
    private final Cache<String, Page<VillageSummaryResponse>> publishedPageCache = Caffeine.newBuilder()
            .maximumSize(1)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();
    private final Cache<PublishedVillageRevision, VillageDetailsResponse> detailsCache = Caffeine.newBuilder()
            .maximumSize(512)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    /**
     * Creates a village query service with its required collaborators or values.
     *
     * @param villageRepository the village repository used by this component
     * @param villageNames the village name repository used by this component
     * @param revisions the public geography revision repository used by this component
     * @param highlights reads the public sections of a village profile
     */
    public VillageQueryService(VillageRepository villageRepository, VillageNameRepository villageNames,
                               PublicGeographyRevisionRepository revisions, VillageHighlightsReader highlights) {
        this.villageRepository = villageRepository;
        this.villageNames = villageNames;
        this.revisions = revisions;
        this.highlights = highlights;
    }

    // =========================================================
    // 1. List All Published Villages
    // =========================================================

    /**
     * Returns the list published villages for this village.
     *
     * @return the matching results in response order
     */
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

    /**
     * Reads a published catalog page or ranks the villages matching a normalized name search.
     *
     * @param name the name used for lookup or display
     * @param governorateId the governorate ID used to scope the operation
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @return the requested page and its pagination totals
     */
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

    /**
     * Reads published details and reuses a cached response while the visible fields match.
     *
     * @param id the identifier of the requested record
     * @return the resulting village details response
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public VillageDetailsResponse getPublishedVillageById(UUID id) {
        PublishedVillageRevision revision = revisions.findPublishedVillageRevision(id)
                .orElseThrow(VillageQueryService::villageNotFound);
        return detailsCache.get(revision, version -> VillageMapper.toDetails(requirePublishedVillage(id), highlights.read(id)));
    }

    /**
     * Requires published village before continuing the village operation.
     *
     * @param id the identifier of the requested record
     * @return the resulting village
     */
    private Village requirePublishedVillage(UUID id) {
        return villageRepository
                .findByIdAndStatus(id, PUBLISHED_STATUS)
                .orElseThrow(VillageQueryService::villageNotFound);
    }

    /**
     * Returns the village not found for this village.
     *
     * @return the resulting response status exception
     */
    private static ResponseStatusException villageNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Village not found");
    }

    /**
     * Finds nearby villages for the village operation.
     *
     * @param request the request values validated before applying the operation
     * @return the requested page and its pagination totals
     */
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

    /**
     * Resolves a coordinate pair or the location of a published starting village.
     *
     * @param request the request values validated before applying the operation
     * @return the resulting coordinates
     */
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

    /**
     * Calculates the straight-line distance in kilometers using the haversine formula.
     *
     * @param center the center supplied to this operation
     * @param village the village supplied to this operation
     * @return the resulting double
     */
    private static double distanceKm(Coordinates center, Village village) {
        double originLatitude = Math.toRadians(center.latitude());
        double targetLatitude = Math.toRadians(village.getLatitude().doubleValue());
        double halfLatitudeDelta = Math.sin((targetLatitude - originLatitude) / 2);
        double halfLongitudeDelta = Math.sin(Math.toRadians(village.getLongitude().doubleValue() - center.longitude()) / 2);
        double haversine = halfLatitudeDelta * halfLatitudeDelta
                + Math.cos(originLatitude) * Math.cos(targetLatitude) * halfLongitudeDelta * halfLongitudeDelta;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.min(1, haversine)));
    }

    /**
     * Published village paired with its distance from the search center.
     *
     * @param village the village supplied to this operation
     * @param distanceKm the distance kilometers supplied to this operation
     */
    public record NearbyVillage(Village village, double distanceKm) {
    }

    /**
     * Latitude and longitude of the selected search center.
     *
     * @param latitude the latitude in decimal degrees
     * @param longitude the longitude in decimal degrees
     */
    private record Coordinates(double latitude, double longitude) {
    }
}
