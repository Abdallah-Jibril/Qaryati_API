package ps.qaryati.api.editorial.contentrequest.application;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import ps.qaryati.api.editorial.contentrequest.domain.TargetType;
import ps.qaryati.api.shared.error.FieldViolation;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

class ContentChangeValidatorTest
{
    private final ContentChangeValidator validator = new ContentChangeValidator();
    private final JsonMapper json = JsonMapper.builder().build();

    static Stream<Arguments> values()
    {
        return Stream.of(
                Arguments.of(TargetType.VILLAGE, "elevationMeters", "-500", true),
                Arguments.of(TargetType.VILLAGE, "landAreaDunams", "0", false),
                Arguments.of(TargetType.VILLAGE, "latitude", "90", true),
                Arguments.of(TargetType.VILLAGE, "latitude", "90.000001", false),
                Arguments.of(TargetType.VILLAGE, "longitude", "-181", false),
                Arguments.of(TargetType.VILLAGE, "elevationMeters", "1.001", false),
                Arguments.of(TargetType.VILLAGE, "governorateId", "\"bad\"", false),
                Arguments.of(TargetType.VILLAGE_NAME, "language", "\"AR\"", true),
                Arguments.of(TargetType.VILLAGE_NAME, "language", "\"FR\"", false),
                Arguments.of(TargetType.POPULATION_RECORD, "populationValue", "5350", true),
                Arguments.of(TargetType.POPULATION_RECORD, "populationValue", "1.5", false),
                Arguments.of(TargetType.POPULATION_RECORD, "populationValue", "9223372036854775808", false),
                Arguments.of(TargetType.POPULATION_RECORD, "referenceYear", "999", false),
                Arguments.of(TargetType.POPULATION_RECORD, "referenceYear", "\"2017\"", false),
                Arguments.of(TargetType.HISTORICAL_EVENT, "startYear", "-100", true),
                Arguments.of(TargetType.HISTORICAL_EVENT, "datePrecision", "\"UNKNOWN\"", true),
                Arguments.of(TargetType.LANDMARK, "type", "\"SPRING\"", true),
                Arguments.of(TargetType.HERITAGE_ITEM, "type", "\"ORAL_HERITAGE\"", true),
                Arguments.of(TargetType.ECONOMIC_ACTIVITY, "type", "\"AGRICULTURE\"", true),
                Arguments.of(TargetType.PUBLIC_FACILITY, "establishedYear", "2020", true),
                Arguments.of(TargetType.PUBLIC_FACILITY, "establishedYear", "2147483648", false));
    }

    @ParameterizedTest @MethodSource("values")
    void validatesTypedValues(TargetType type, String field, String value, boolean valid)
    {
        List<FieldViolation> errors = new ArrayList<>();
        validator.validateValue(type, field, json.readTree(value), false, "changes[0]", errors);
        assertEquals(valid, errors.isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = {"null", "\"\"", "\"  \""})
    void rejectsErasingPublishedValuesButAllowsAddPlaceholders(String value)
    {
        List<FieldViolation> errors = new ArrayList<>();
        validator.validateValue(TargetType.VILLAGE_NAME, "name", json.readTree(value), false, "value", errors);
        assertEquals(1, errors.size());
        errors.clear();
        validator.validateValue(TargetType.VILLAGE_NAME, "name", json.readTree(value), true, "value", errors);
        assertTrue(errors.isEmpty());
    }

    @Test void rejectsUnknownAndInternalFields()
    {
        List<FieldViolation> errors = new ArrayList<>();
        for (TargetType type : TargetType.values())
            validator.validateValue(type, "villageId", json.readTree("\"x\""), true, "value", errors);
        assertEquals(8, errors.size());
    }

    @Test void allowsIncompleteRecordsButChecksAvailableYearPairs()
    {
        List<FieldViolation> errors = new ArrayList<>();
        var record = json.createObjectNode().put("datePrecision", "YEAR_RANGE");
        validator.validateEffective(TargetType.HISTORICAL_EVENT, record, "record", errors);
        assertTrue(errors.isEmpty());
        record.put("startYear", 2000).put("endYear", 1900);
        validator.validateEffective(TargetType.HISTORICAL_EVENT, record, "record", errors);
        assertEquals(1, errors.size());
    }

    @Test void rejectsTextBeyondSchemaLength()
    {
        List<FieldViolation> errors = new ArrayList<>();
        validator.validateValue(TargetType.VILLAGE, "arabicName", json.valueToTree("a".repeat(51)), false, "value", errors);
        assertEquals(1, errors.size());
    }

    @Test void numericBaselineEqualityIgnoresScale()
    {
        assertTrue(VillageDraftService.equalValue(json.readTree("1"), json.readTree("1.00")));
        assertFalse(VillageDraftService.equalValue(json.readTree("1"), json.readTree("\"1\"")));
    }
}
