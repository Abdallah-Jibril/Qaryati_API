package ps.qaryati.api.contribution.visitorsuggestion.domain;

import jakarta.persistence.Column;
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
import java.util.UUID;

@Getter
@Entity
@Table(name = "visitor_suggestions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VisitorSuggestion extends BaseEntity {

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
}