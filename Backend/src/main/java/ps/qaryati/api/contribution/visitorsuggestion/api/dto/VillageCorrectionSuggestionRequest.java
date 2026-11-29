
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

/**
 * Validated input for village correction suggestion.
 *
 * @param villageId the village ID
 * @param fieldName the field name supplied to this operation
 * @param proposedValue the proposed value supplied to this operation
 * @param sourceType the source type supplied to this operation
 * @param sourceValue the source value supplied to this operation
 * @param sourceTitle the source title supplied to this operation
 * @param explanation the explanation supplied to this operation
 */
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

        /**
         * Checks whether proposed value valid applies to the village correction suggestion.
         *
         * @return whether the stated condition holds
         */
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

        /** Requires the proposed correction to be a JSON string. */
        static final class ProposedValueDeserializer extends ValueDeserializer<String> {
                /**
                 * Reads a proposed value without coercing a number, boolean, or other JSON type.
                 *
                 * @param parser the parser positioned at the proposed value
                 * @param context the context used to report invalid input
                 * @return the proposed correction text
                 */
                @Override
                public String deserialize(JsonParser parser, DeserializationContext context) {
                        if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                                return context.reportInputMismatch(String.class, "proposedValue must be a JSON string");
                        }
                        return parser.getString();
                }
        }
}
