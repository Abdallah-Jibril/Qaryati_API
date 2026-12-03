package ps.qaryati.api.visitor.contribution.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Validated input for new village suggestion.
 *
 * @param governorateId the governorate ID used to scope the operation
 * @param suggestedArabicName the suggested arabic name supplied to this operation
 * @param suggestedEnglishName the suggested english name supplied to this operation
 * @param sourceType the source type supplied to this operation
 * @param sourceValue the source value supplied to this operation
 * @param sourceTitle the source title supplied to this operation
 * @param locationDescription the location description supplied to this operation
 * @param latitude the latitude in decimal degrees
 * @param longitude the longitude in decimal degrees
 * @param explanation the explanation supplied to this operation
 * @param details optional village attributes reported by the visitor
 * @param wikidataId optional Wikidata item ID used to look up separate evidence
 */
public record NewVillageSuggestionRequest(

        @NotNull
        UUID governorateId,

        @NotBlank
        @Size(max = 100)
        String suggestedArabicName,

        @NotBlank
        @Size(max = 100)
        String suggestedEnglishName,

        @NotNull
        SuggestionSourceType sourceType,

        @NotBlank
        String sourceValue,

        @Size(max = 100)
        String sourceTitle,

        String locationDescription,

        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        @Digits(integer = 3, fraction = 6)
        BigDecimal latitude,

        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        @Digits(integer = 3, fraction = 6)
        BigDecimal longitude,

        String explanation,

        @Valid VillageProposalRequest details,

        @Pattern(regexp = "Q[1-9]\\d{0,11}") String wikidataId

) {
    /** Creates a suggestion request using the original fields without optional enrichment. */
    public NewVillageSuggestionRequest(UUID governorateId, String suggestedArabicName, String suggestedEnglishName,
                                      SuggestionSourceType sourceType, String sourceValue, String sourceTitle,
                                      String locationDescription, BigDecimal latitude, BigDecimal longitude,
                                      String explanation) {
        this(governorateId, suggestedArabicName, suggestedEnglishName, sourceType, sourceValue, sourceTitle,
                locationDescription, latitude, longitude, explanation, null, null);
    }
    /**
     * Checks whether coordinates valid applies to the new village suggestion.
     *
     * @return whether the stated condition holds
     */
    @jakarta.validation.constraints.AssertTrue(
            message = "Latitude and longitude must be provided together"
    )
    public boolean isCoordinatesValid() {
        return (latitude == null) == (longitude == null);
    }
}
