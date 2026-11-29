
package ps.qaryati.api.contribution.visitorsuggestion.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.util.UUID;

public record VillageCorrectionSuggestionRequest(

        @NotNull
        UUID villageId,

        @NotBlank
        @Size(max = 60)
        @Pattern(
                regexp = "arabicName|englishName|nameOrigin|locationDescription|elevationMeters|landAreaDunams|latitude|longitude",
                message = "Unsupported correction field"
        )
        String fieldName,

        @NotBlank
        @JsonDeserialize(using = ProposedValueDeserializer.class)
        String proposedValue,

        @NotNull
        SuggestionSourceType sourceType,

        @NotBlank
        String sourceValue,

        @Size(max = 100)
        String sourceTitle,

        String explanation

) {

        @AssertTrue(message = "Invalid correction value")
        public boolean isProposedValueValid() {

                if (fieldName == null || proposedValue == null
                        || proposedValue.isBlank()) {
                        return true;
                }

                String value = proposedValue.trim();

                if (fieldName.equals("arabicName") || fieldName.equals("englishName")) {
                        return value.length() <= 100;
                }

                if (!fieldName.equals("latitude")
                        && !fieldName.equals("longitude")
                        && !fieldName.equals("elevationMeters")
                        && !fieldName.equals("landAreaDunams")) {
                        return true;
                }

                try {
                        BigDecimal number = new BigDecimal(value)
                                .stripTrailingZeros();

                        return switch (fieldName) {
                                case "latitude" ->
                                        number.compareTo(BigDecimal.valueOf(-90)) >= 0
                                                && number.compareTo(BigDecimal.valueOf(90)) <= 0
                                                && number.scale() <= 6;

                                case "longitude" ->
                                        number.compareTo(BigDecimal.valueOf(-180)) >= 0
                                                && number.compareTo(BigDecimal.valueOf(180)) <= 0
                                                && number.scale() <= 6;

                                case "elevationMeters" ->
                                        number.scale() <= 2
                                                && number.abs().compareTo(
                                                new BigDecimal("999999.99")
                                        ) <= 0;

                                case "landAreaDunams" ->
                                        number.compareTo(BigDecimal.ZERO) > 0
                                                && number.scale() <= 2
                                                && number.compareTo(
                                                new BigDecimal("999999999999.99")
                                        ) <= 0;

                                default -> true;
                        };

                } catch (NumberFormatException exception) {
                        return false;
                }
        }

        static final class ProposedValueDeserializer extends ValueDeserializer<String> {
                @Override
                public String deserialize(JsonParser parser, DeserializationContext context) {
                        if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                                return context.reportInputMismatch(String.class, "proposedValue must be a JSON string");
                        }
                        return parser.getString();
                }
        }
}
