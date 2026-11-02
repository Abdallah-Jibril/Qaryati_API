package ps.qaryati.api.contribution.visitorsuggestion.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;

import java.math.BigDecimal;
import java.util.UUID;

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

        String explanation

) {
    @jakarta.validation.constraints.AssertTrue(
            message = "Latitude and longitude must be provided together"
    )
    public boolean isCoordinatesValid() {
        return (latitude == null) == (longitude == null);
    }
}