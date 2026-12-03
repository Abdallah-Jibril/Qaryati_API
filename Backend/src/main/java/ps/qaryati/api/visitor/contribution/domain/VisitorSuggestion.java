
package ps.qaryati.api.visitor.contribution.domain;

import jakarta.persistence.Column;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Visitor proposal stored for administrator review before any published data changes. */
@Getter
@Entity
@Table(name = "visitor_suggestions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VisitorSuggestion extends BaseEntity {

    private static final String LATITUDE_FIELD = "latitude";
    private static final String LONGITUDE_FIELD = "longitude";
    private static final String ELEVATION_METERS_FIELD = "elevationMeters";
    private static final String LAND_AREA_DUNAMS_FIELD = "landAreaDunams";
    private static final Set<String> NUMERIC_CORRECTION_FIELDS = Set.of(
            LATITUDE_FIELD, LONGITUDE_FIELD, ELEVATION_METERS_FIELD, LAND_AREA_DUNAMS_FIELD);
    private static final Set<String> CORRECTION_FIELDS = Set.of(
            "arabicName", "englishName", "nameOrigin", "locationDescription",
            LATITUDE_FIELD, LONGITUDE_FIELD, ELEVATION_METERS_FIELD, LAND_AREA_DUNAMS_FIELD);

    @Column(name = "governorate_id")
    private UUID governorateId;

    @Column(name = "village_id")
    private UUID villageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private SuggestionType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SuggestionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private SuggestionSourceType sourceType;

    @Column(name = "source_value", nullable = false, columnDefinition = "TEXT")
    private String sourceValue;

    @Column(name = "source_title", length = 100)
    private String sourceTitle;

    @Column(name = "suggested_arabic_name", length = 100)
    private String suggestedArabicName;

    @Column(name = "suggested_english_name", length = 100)
    private String suggestedEnglishName;

    @Column(name = "location_description", columnDefinition = "TEXT")
    private String locationDescription;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "visitor_details")
    private VillageProposal visitorDetails;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "wikidata_evidence")
    private WikidataEvidence wikidataEvidence;

    /** Records the visitor details and independent provider evidence on a submitted new-village suggestion. */
    public void recordNewVillageDetails(VillageProposal details, WikidataEvidence evidence) {
        if (type != SuggestionType.NEW_VILLAGE || status != SuggestionStatus.SUBMITTED) {
            throw new IllegalStateException("Only submitted new-village suggestions can receive details");
        }
        if (visitorDetails != null || wikidataEvidence != null) {
            throw new IllegalStateException("Suggestion details are already recorded");
        }
        visitorDetails = details;
        wikidataEvidence = evidence;
    }

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "field_name", length = 60)
    private String fieldName;

    @Column(name = "proposed_value", columnDefinition = "TEXT")
    private String proposedValue;

    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    /**
     * Marks the submitted suggestion as accepted by the reviewing administrator.
     *
     * @param now the time used for expiry and state checks
     */
    public void accept(Instant now)
    {
        status = SuggestionStatus.ACCEPTED;
        reviewedAt = now;
    }

    /**
     * Rejects the selected item during the visitor suggestion operation.
     *
     * @param reason the reason recorded for the action
     * @param now the time used for expiry and state checks
     */
    public void reject(String reason, Instant now)
    {
        status = SuggestionStatus.REJECTED;
        rejectionReason = reason;
        reviewedAt = now;
    }

    /**
     * Creates a new village suggestion.
     * Every new suggestion starts with SUBMITTED status.
     */
    public static VisitorSuggestion createNewVillage(
            UUID governorateId,
            String arabicName,
            String englishName,
            SuggestionSourceType sourceType,
            String sourceValue,
            String sourceTitle,
            String locationDescription,
            BigDecimal latitude,
            BigDecimal longitude,
            String explanation
    ) {

        // Validate required fields
        if (governorateId == null) {
            throw new IllegalArgumentException("Governorate is required");
        }

        if (arabicName == null || arabicName.isBlank()) {
            throw new IllegalArgumentException("Arabic name is required");
        }

        if (englishName == null || englishName.isBlank()) {
            throw new IllegalArgumentException("English name is required");
        }

        if (sourceType == null) {
            throw new IllegalArgumentException("Source type is required");
        }

        if (sourceValue == null || sourceValue.isBlank()) {
            throw new IllegalArgumentException("Source value is required");
        }

        // Validate name and title lengths
        if (arabicName.trim().length() > 100) {
            throw new IllegalArgumentException(
                    "Arabic name must not exceed 100 characters"
            );
        }

        if (englishName.trim().length() > 100) {
            throw new IllegalArgumentException(
                    "English name must not exceed 100 characters"
            );
        }

        if (sourceTitle != null && sourceTitle.length() > 100) {
            throw new IllegalArgumentException(
                    "Source title must not exceed 100 characters"
            );
        }

        // Latitude and longitude must be provided together
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException(
                    "Latitude and longitude must be provided together"
            );
        }

        // Validate latitude range
        if (latitude != null &&
                (latitude.compareTo(BigDecimal.valueOf(-90)) < 0 ||
                        latitude.compareTo(BigDecimal.valueOf(90)) > 0)) {

            throw new IllegalArgumentException("Invalid latitude");
        }

        // Validate longitude range
        if (longitude != null &&
                (longitude.compareTo(BigDecimal.valueOf(-180)) < 0 ||
                        longitude.compareTo(BigDecimal.valueOf(180)) > 0)) {

            throw new IllegalArgumentException("Invalid longitude");
        }

        // Create suggestion
        VisitorSuggestion suggestion = new VisitorSuggestion();

        suggestion.governorateId = governorateId;
        suggestion.villageId = null;

        suggestion.type = SuggestionType.NEW_VILLAGE;
        suggestion.status = SuggestionStatus.SUBMITTED;

        suggestion.sourceType = sourceType;
        suggestion.sourceValue = sourceValue.trim();
        suggestion.sourceTitle = sourceTitle;

        suggestion.suggestedArabicName = arabicName.trim();
        suggestion.suggestedEnglishName = englishName.trim();

        suggestion.locationDescription = locationDescription;

        suggestion.latitude = latitude;
        suggestion.longitude = longitude;

        suggestion.fieldName = null;
        suggestion.proposedValue = null;

        suggestion.explanation = explanation;
        suggestion.rejectionReason = null;

        suggestion.submittedAt = Instant.now();
        suggestion.reviewedAt = null;

        return suggestion;
    }

    /**
     * Creates a correction suggestion for an existing village.
     * Does not modify the original village.
     * Every correction starts with SUBMITTED status.
     */
    public static VisitorSuggestion createCorrection(
            UUID villageId,
            String fieldName,
            String proposedValue,
            SuggestionSourceType sourceType,
            String sourceValue,
            String sourceTitle,
            String explanation
    ) {

        if (villageId == null) {
            throw new IllegalArgumentException("Village is required");
        }

        if (fieldName == null || fieldName.isBlank()) {
            throw new IllegalArgumentException("Field name is required");
        }

        String normalizedField = fieldName.trim();

        if (!supportsCorrectionField(normalizedField)) {
            throw new IllegalArgumentException(
                    "Unsupported correction field"
            );
        }

        if (proposedValue == null || proposedValue.isBlank()) {
            throw new IllegalArgumentException(
                    "Proposed value is required"
            );
        }

        String normalizedValue = proposedValue.trim();

        // Validate numeric correction fields
        validateCorrectionNumericValue(normalizedField, normalizedValue);

        if (("arabicName".equals(normalizedField)
                || "englishName".equals(normalizedField))
                && normalizedValue.length() > 100) {
            throw new IllegalArgumentException(
                    "Village name must not exceed 100 characters"
            );
        }

        if (sourceType == null) {
            throw new IllegalArgumentException("Source type is required");
        }

        if (sourceValue == null || sourceValue.isBlank()) {
            throw new IllegalArgumentException("Source value is required");
        }

        if (sourceTitle != null && sourceTitle.length() > 100) {
            throw new IllegalArgumentException(
                    "Source title must not exceed 100 characters"
            );
        }

        // Create correction suggestion
        VisitorSuggestion suggestion = new VisitorSuggestion();

        suggestion.governorateId = null;
        suggestion.villageId = villageId;

        suggestion.type = SuggestionType.CORRECTION;
        suggestion.status = SuggestionStatus.SUBMITTED;

        suggestion.fieldName = normalizedField;
        suggestion.proposedValue = normalizedValue;

        suggestion.sourceType = sourceType;
        suggestion.sourceValue = sourceValue.trim();
        suggestion.sourceTitle = sourceTitle;

        suggestion.suggestedArabicName = null;
        suggestion.suggestedEnglishName = null;
        suggestion.locationDescription = null;
        suggestion.latitude = null;
        suggestion.longitude = null;

        suggestion.explanation = explanation;
        suggestion.rejectionReason = null;

        suggestion.submittedAt = Instant.now();
        suggestion.reviewedAt = null;

        return suggestion;
    }

    /**
     * Checks whether a stored field is eligible for a visitor correction.
     *
     * @param field the name of the village field
     * @return whether the field supports visitor corrections
     */
    public static boolean supportsCorrectionField(String field)
    {
        return CORRECTION_FIELDS.contains(field);
    }

    /**
     * Checks whether an allowed correction field stores a decimal number.
     *
     * @param field the name of the village field
     * @return whether the proposal must be converted to a number
     */
    public static boolean isNumericCorrectionField(String field)
    {
        return NUMERIC_CORRECTION_FIELDS.contains(field);
    }

    /**
     * Validates numeric values proposed in village corrections.
     * Text correction fields are validated separately.
     */
    private static void validateCorrectionNumericValue(
            String fieldName,
            String proposedValue
    ) {
        if (!isNumericCorrectionField(fieldName)) {
            return;
        }

        final BigDecimal number;

        try {
            number = new BigDecimal(proposedValue);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Proposed value must be numeric",
                    exception
            );
        }

        BigDecimal normalized = number.stripTrailingZeros();

        boolean valid = switch (fieldName) {
            case LATITUDE_FIELD ->
                    normalized.compareTo(BigDecimal.valueOf(-90)) >= 0
                            && normalized.compareTo(BigDecimal.valueOf(90)) <= 0
                            && normalized.scale() <= 6;

            case LONGITUDE_FIELD ->
                    normalized.compareTo(BigDecimal.valueOf(-180)) >= 0
                            && normalized.compareTo(BigDecimal.valueOf(180)) <= 0
                            && normalized.scale() <= 6;

            case ELEVATION_METERS_FIELD ->
                    normalized.scale() <= 2
                            && normalized.abs().compareTo(
                            new BigDecimal("999999.99")
                    ) <= 0;

            case LAND_AREA_DUNAMS_FIELD ->
                    normalized.compareTo(BigDecimal.ZERO) > 0
                            && normalized.scale() <= 2
                            && normalized.compareTo(
                            new BigDecimal("999999999999.99")
                    ) <= 0;

            default -> true;
        };

        if (!valid) {
            throw new IllegalArgumentException(
                    "Invalid numeric correction value for " + fieldName
            );
        }
    }
}
