package ps.qaryati.api.visitor.geography.infrastructure;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;
import ps.qaryati.api.visitor.geography.village.domain.EconomicActivity;
import ps.qaryati.api.visitor.geography.village.domain.HeritageItem;
import ps.qaryati.api.visitor.geography.village.domain.HistoricalEvent;
import ps.qaryati.api.visitor.geography.village.domain.Landmark;
import ps.qaryati.api.visitor.geography.village.domain.PopulationRecord;
import ps.qaryati.api.visitor.geography.village.domain.PublicFacility;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/** Builds cache revisions from the same visible fields and database snapshot used by the public reads. */
@Repository
@RequiredArgsConstructor
public class PublicGeographyRevisionRepository
{
    private static final String ID = "id";
    private static final String STATUS = "status";
    private static final String ENGLISH_NAME = "englishName";
    private static final String ARABIC_NAME = "arabicName";
    private static final String GOVERNORATE_ID = "governorateId";
    private static final String LATITUDE = "latitude";
    private static final String LONGITUDE = "longitude";
    private static final String PUBLISHED = Village.AdministrativeStatus.PUBLISHED.name();

    private final EntityManager entityManager;
    private final VillageRepository villages;

    /**
     * Computes a fingerprint of the current governorate catalog.
     *
     * @return the governorates revision value
     */
    public String governoratesRevision()
    {
        var rows = revisionsOf(Governorate.class, ID, "code", ARABIC_NAME, ENGLISH_NAME);
        rows.query().orderBy(rows.ascending(ID));
        return String.join(",", entityManager.createQuery(rows.query()).getResultList());
    }

    /**
     * Computes a fingerprint of the ordered first page and the total published village count.
     *
     * @param pageSize the maximum number of items per page
     * @return the published village page revision value
     */
    public String publishedVillagePageRevision(int pageSize)
    {
        var rows = revisionsOf(Village.class, ID, ARABIC_NAME, ENGLISH_NAME, GOVERNORATE_ID, LATITUDE, LONGITUDE);
        rows.query().where(rows.equalTo(STATUS, PUBLISHED))
                .orderBy(rows.ascending(ENGLISH_NAME), rows.ascending(ID));
        var page = entityManager.createQuery(rows.query()).setMaxResults(pageSize).getResultList();
        return villages.countByStatus(PUBLISHED) + ":" + String.join(",", page);
    }

    /**
     * Computes a fingerprint of the public detail fields for a published village.
     *
     * @param villageId the village ID
     * @return the matching published village revision if present
     */
    public Optional<PublishedVillageRevision> findPublishedVillageRevision(UUID villageId)
    {
        var row = revisionsOf(Village.class, ID, GOVERNORATE_ID, ARABIC_NAME, ENGLISH_NAME, LATITUDE, LONGITUDE,
                "nameOrigin", "locationDescription", "elevationMeters", "landAreaDunams", "historicalOverview",
                "localAuthorityName", "localAuthorityType");
        row.query().where(row.equalTo(ID, villageId), row.equalTo(STATUS, PUBLISHED));
        String revision = entityManager.createQuery(row.query()).getSingleResultOrNull();
        return Optional.ofNullable(revision).map(value -> new PublishedVillageRevision(villageId, String.join(":",
                value, highlightRevision(Landmark.class, villageId), highlightRevision(HeritageItem.class, villageId),
                highlightRevision(EconomicActivity.class, villageId), highlightRevision(PublicFacility.class, villageId),
                villageChildRevision(PopulationRecord.class, villageId, ID, "populationValue", "referenceYear", "recordType"))));
    }

    /** Fingerprints the public entries of one profile section in a stable order. */
    private String highlightRevision(Class<?> entity, UUID villageId)
    {
        return villageChildRevision(entity, villageId, ID, ARABIC_NAME, ENGLISH_NAME, "type", "description");
    }

    /** Fingerprints the requested fields of records attached to one village. */
    private String villageChildRevision(Class<?> entity, UUID villageId, String... fields)
    {
        var rows = revisionsOf(entity, fields);
        rows.query().where(rows.equalTo("villageId", villageId)).orderBy(rows.ascending(ID));
        return String.join(",", entityManager.createQuery(rows.query()).getResultList());
    }

    /**
     * Computes a fingerprint of the historical events only when the village is published.
     *
     * @param villageId the village ID
     * @return the matching published village revision if present
     */
    public Optional<PublishedVillageRevision> findPublishedTimelineRevision(UUID villageId)
    {
        if (!villages.existsByIdAndStatus(villageId, PUBLISHED))
        {
            return Optional.empty();
        }

        var events = revisionsOf(HistoricalEvent.class, ID, "title", "description", "startYear", "endYear", "datePrecision");
        events.query().where(events.equalTo("villageId", villageId)).orderBy(events.ascending(ID));
        String revision = String.join(",", entityManager.createQuery(events.query()).getResultList());
        return Optional.of(new PublishedVillageRevision(villageId, revision));
    }

    /**
     * Builds a Criteria projection of a hash computed from the public fields of a record.
     *
     * @param <T> the value type used by this declaration
     * @param entity the entity supplied to this operation
     * @param fields the fields supplied to this operation
     * @return the resulting revision query
     */
    private <T> RevisionQuery<T> revisionsOf(Class<T> entity, String... fields)
    {
        var criteria = entityManager.getCriteriaBuilder();
        var query = criteria.createQuery(String.class);
        var row = query.from(entity);
        Expression<?>[] values = Arrays.stream(fields).map(row::get).toArray(Expression<?>[]::new);

        // Hash the visible values so a change is detected even when a writer leaves updatedAt untouched.
        var json = criteria.function("jsonb_build_array", String.class, values);
        var hash = criteria.function("digest", byte[].class, json.cast(String.class), criteria.literal("sha256"));
        query.select(criteria.function("encode", String.class, hash, criteria.literal("hex")));
        return new RevisionQuery<>(criteria, query, row);
    }

    /**
     * Criteria query that computes an ordered fingerprint from visible geography fields.
     *
     * @param <T> the value type used by this declaration
     * @param criteria the criteria builder used by this component
     * @param query the query supplied to this operation
     * @param row the database row to read
     */
    private record RevisionQuery<T>(CriteriaBuilder criteria, CriteriaQuery<String> query, Root<T> row)
    {
        /**
         * Builds an ascending sort expression for a fingerprint query field.
         *
         * @param attribute the attribute supplied to this operation
         * @return the resulting order
         */
        Order ascending(String attribute)
        {
            return criteria.asc(row.get(attribute));
        }

        /**
         * Builds an equality predicate on a fingerprint query field.
         *
         * @param attribute the attribute supplied to this operation
         * @param value the value to convert or validate
         * @return the resulting predicate
         */
        Predicate equalTo(String attribute, Object value)
        {
            return criteria.equal(row.get(attribute), value);
        }
    }

    /**
     * Village identity and content fingerprint used as the public cache key.
     *
     * @param villageId the village ID
     * @param revision the revision supplied to this operation
     */
    public record PublishedVillageRevision(UUID villageId, String revision) {}
}
