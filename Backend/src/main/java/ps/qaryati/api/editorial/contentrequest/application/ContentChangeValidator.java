package ps.qaryati.api.editorial.contentrequest.application;

import org.springframework.stereotype.Component;
import ps.qaryati.api.editorial.contentrequest.domain.TargetType;
import ps.qaryati.api.shared.error.FieldViolation;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.*;

/** Save-time validation only. Missing values in ADD objects are deliberately allowed. */
@Component
public class ContentChangeValidator
{
    private static final String NOTES_FIELD = "notes";
    /** Supported data types for proposed field values. */
    private enum Kind { TEXT, INTEGER, LONG, DECIMAL, UUID, ENUM }
    /**
     * Field-specific bounds and choices for validating a proposed value.
     *
     * @param kind the kind supplied to this operation
     * @param length the length supplied to this operation
     * @param min the permitted lower bound
     * @param max the permitted upper bound
     * @param precision the precision supplied to this operation
     * @param scale the scale supplied to this operation
     * @param choices the choices included in this operation
     */
    private record Rule(Kind kind, int length, BigDecimal min, BigDecimal max,
                        int precision, int scale, Set<String> choices) {}
    private static final Map<TargetType, Map<String, Rule>> FIELDS = new EnumMap<>(TargetType.class);
    static
    {
        for (TargetType type : TargetType.values()) FIELDS.put(type, new LinkedHashMap<>());
        text(TargetType.VILLAGE, 50, "arabicName", "englishName", "localAuthorityName");
        text(TargetType.VILLAGE, 0, "nameOrigin", "locationDescription", "historicalOverview");
        put(TargetType.VILLAGE, "governorateId", new Rule(Kind.UUID, 0, null, null, 0, 0, Set.of()));
        choice(TargetType.VILLAGE, "localAuthorityType", "VILLAGE_COUNCIL MUNICIPALITY JOINT_COUNCIL OTHER");
        decimal(TargetType.VILLAGE, "elevationMeters", "-500", "10000", 8, 2);
        decimal(TargetType.VILLAGE, "landAreaDunams", "0", null, 14, 2);
        for (TargetType type : List.of(TargetType.VILLAGE, TargetType.LANDMARK))
        {
            decimal(type, "latitude", "-90", "90", 9, 6);
            decimal(type, "longitude", "-180", "180", 9, 6);
        }
        text(TargetType.VILLAGE_NAME, 50, "name");
        text(TargetType.VILLAGE_NAME, 0, "note");
        choice(TargetType.VILLAGE_NAME, "language", "AR EN");
        choice(TargetType.VILLAGE_NAME, "type", "ALTERNATIVE HISTORICAL FORMER TRANSLITERATION");
        integer(TargetType.VILLAGE_NAME, "fromYear", "toYear");
        put(TargetType.POPULATION_RECORD, "populationValue",
                new Rule(Kind.LONG, 0, BigDecimal.ONE, null, 0, 0, Set.of()));
        put(TargetType.POPULATION_RECORD, "referenceYear",
                new Rule(Kind.INTEGER, 0, new BigDecimal("1000"), new BigDecimal("2200"), 0, 0, Set.of()));
        choice(TargetType.POPULATION_RECORD, "recordType", "CENSUS OFFICIAL_ESTIMATE RESEARCH_ESTIMATE OTHER");
        text(TargetType.POPULATION_RECORD, 0, NOTES_FIELD);
        text(TargetType.HISTORICAL_EVENT, 100, "title");
        text(TargetType.HISTORICAL_EVENT, 0, "description", NOTES_FIELD);
        integer(TargetType.HISTORICAL_EVENT, "startYear", "endYear");
        choice(TargetType.HISTORICAL_EVENT, "datePrecision", "EXACT_YEAR APPROXIMATE_YEAR YEAR_RANGE UNKNOWN");
        for (TargetType type : List.of(TargetType.LANDMARK, TargetType.HERITAGE_ITEM,
                TargetType.ECONOMIC_ACTIVITY, TargetType.PUBLIC_FACILITY))
        {
            text(type, type == TargetType.ECONOMIC_ACTIVITY ? 100 : 70, "arabicName", "englishName");
            text(type, 0, "description", NOTES_FIELD);
        }
        integer(TargetType.LANDMARK, "establishedYear");
        integer(TargetType.PUBLIC_FACILITY, "establishedYear");
        text(TargetType.HERITAGE_ITEM, 150, "historicalPeriod");
        choice(TargetType.LANDMARK, "type", "ARCHAEOLOGICAL_SITE HERITAGE_SITE RELIGIOUS_SITE TRADITIONAL_BUILDING SPRING VIEWPOINT NATURAL_SITE OTHER");
        choice(TargetType.HERITAGE_ITEM, "type", "TRADITIONAL_CRAFT TRADITIONAL_FOOD TRADITIONAL_CLOTHING AGRICULTURAL_PRACTICE CUSTOM_OR_TRADITION ORAL_HERITAGE FESTIVAL_OR_CELEBRATION OTHER");
        choice(TargetType.ECONOMIC_ACTIVITY, "type", "AGRICULTURE LIVESTOCK CRAFT INDUSTRY TRADE SERVICES TOURISM OTHER");
        choice(TargetType.PUBLIC_FACILITY, "type", "SCHOOL KINDERGARTEN CLINIC HOSPITAL MOSQUE CHURCH MUNICIPALITY VILLAGE_COUNCIL COMMUNITY_CENTER OTHER");
    }

    /**
     * Registers field validation rules for an editable target type.
     *
     * @param type the type supplied to this operation
     * @param name the name used for lookup or display
     * @param rule the rule supplied to this operation
     */
    private static void put(TargetType type, String name, Rule rule) { FIELDS.get(type).put(name, rule); }
    /**
     * Defines a rule for a text value and its permitted length.
     *
     * @param type the type supplied to this operation
     * @param length the length supplied to this operation
     * @param names the names supplied to this operation
     */
    private static void text(TargetType type, int length, String... names)
    {
        for (String name : names) put(type, name, new Rule(Kind.TEXT, length, null, null, 0, 0, Set.of()));
    }
    /**
     * Defines the allowed range of an integer field.
     *
     * @param type the type supplied to this operation
     * @param names the names supplied to this operation
     */
    private static void integer(TargetType type, String... names)
    {
        for (String name : names) put(type, name, new Rule(Kind.INTEGER, 0, null, null, 0, 0, Set.of()));
    }
    /**
     * Defines the allowed values of an enumerated field.
     *
     * @param type the type supplied to this operation
     * @param name the name used for lookup or display
     * @param choices the choices supplied to this operation
     */
    private static void choice(TargetType type, String name, String choices)
    {
        put(type, name, new Rule(Kind.ENUM, 0, null, null, 0, 0, Set.of(choices.split(" "))));
    }
    /**
     * Defines the precision and bounds of a decimal field.
     *
     * @param type the type supplied to this operation
     * @param name the name used for lookup or display
     * @param min the permitted lower bound
     * @param max the permitted upper bound
     * @param precision the precision supplied to this operation
     * @param scale the scale supplied to this operation
     */
    private static void decimal(TargetType type, String name, String min, String max, int precision, int scale)
    {
        put(type, name, new Rule(Kind.DECIMAL, 0, new BigDecimal(min),
                max == null ? null : new BigDecimal(max), precision, scale, Set.of()));
    }

    /**
     * Returns the editable field rules for the supplied target type.
     *
     * @param type the type supplied to this operation
     * @return the resulting set
     */
    public Set<String> fields(TargetType type) { return Collections.unmodifiableSet(FIELDS.get(type).keySet()); }

    /**
     * Checks value against the content change rules.
     *
     * @param type the type supplied to this operation
     * @param field the field supplied to this operation
     * @param value the value to convert or validate
     * @param addition the addition supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     */
    public void validateValue(TargetType type, String field, JsonNode value, boolean addition,
                              String path, List<FieldViolation> errors)
    {
        Rule rule = FIELDS.get(type).get(field);
        if (rule == null) { error(errors, path, "Field is not editable for this target."); return; }
        // ADD placeholders cannot erase published data and remain incomplete until submission.
        if (value == null || value.isNull() || (value.isTextual() && value.asText().isBlank()))
        {
            if (!addition) error(errors, path, "A proposed published value cannot be null or blank.");
            return;
        }
        boolean valid = switch (rule.kind())
        {
            case TEXT -> value.isTextual() && (rule.length() == 0
                    || value.asText().codePointCount(0, value.asText().length()) <= rule.length());
            case UUID -> value.isTextual() && validUuid(value.asText());
            case ENUM -> value.isTextual() && rule.choices().contains(value.asText());
            case INTEGER -> value.isIntegralNumber() && value.canConvertToInt() && inRange(value, rule);
            case LONG -> value.isIntegralNumber() && value.canConvertToLong() && inRange(value, rule);
            case DECIMAL -> value.isNumber() && validDecimal(value.decimalValue(), rule);
        };
        if (!valid) error(errors, path, "Invalid type, format, length, or range for " + field + ".");
    }

    /**
     * Checks that the proposed JSON value represents a valid UUID.
     *
     * @param value the value to convert or validate
     * @return whether the stated condition holds
     */
    private static boolean validUuid(String value)
    {
        try { return UUID.fromString(value).toString().equalsIgnoreCase(value); }
        catch (IllegalArgumentException _) { return false; }
    }
    /**
     * Checks whether a numeric value satisfies the configured bounds.
     *
     * @param value the value to convert or validate
     * @param rule the rule supplied to this operation
     * @return whether the stated condition holds
     */
    private static boolean inRange(JsonNode value, Rule rule)
    {
        BigDecimal number = value.decimalValue();
        return (rule.min() == null || number.compareTo(rule.min()) >= 0)
                && (rule.max() == null || number.compareTo(rule.max()) <= 0);
    }
    /**
     * Checks the numeric bounds and scale of a proposed decimal value.
     *
     * @param value the value to convert or validate
     * @param rule the rule supplied to this operation
     * @return whether the stated condition holds
     */
    private static boolean validDecimal(BigDecimal value, Rule rule)
    {
        BigDecimal normalized = value.stripTrailingZeros();
        return normalized.scale() <= rule.scale()
                && normalized.precision() - normalized.scale() <= rule.precision() - rule.scale()
                && value.compareTo(rule.min()) >= 0
                && (rule.max() == null || value.compareTo(rule.max()) <= 0)
                && (rule.max() != null || value.signum() > 0);
    }

    /**
     * Checks the composed record after applying the proposed field values.
     *
     * @param content the content supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     */
    public void validateEffective(ObjectNode content, String path, List<FieldViolation> errors)
    {
        ordered(content, "fromYear", "toYear", path, errors);
        ordered(content, "startYear", "endYear", path, errors);
        // Missing coordinate partners / range endpoints are completeness concerns for EDT-06.
        // Each supplied coordinate and each available pair is validated during draft saving.
    }
    /**
     * Checks that the paired values satisfy their required order.
     *
     * @param content the content supplied to this operation
     * @param from the inclusive lower bound
     * @param to the inclusive upper bound
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     */
    private static void ordered(ObjectNode content, String from, String to, String path, List<FieldViolation> errors)
    {
        JsonNode first = content.get(from);
        JsonNode last = content.get(to);
        if (first != null && last != null && first.isIntegralNumber() && last.isIntegralNumber()
                && first.decimalValue().compareTo(last.decimalValue()) > 0)
            error(errors, path, from + " must not exceed " + to + ".");
    }
    /**
     * Adds a field-level validation violation to the current list.
     *
     * @param errors the errors included in this operation
     * @param path the path supplied to this operation
     * @param message the message supplied to this operation
     */
    public static void error(List<FieldViolation> errors, String path, String message)
    {
        errors.add(new FieldViolation(path, message, "INVALID_VALUE"));
    }
    /**
     * Reads an optional textual value from the proposed record.
     *
     * @param value the value to convert or validate
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     * @return the optional text value
     */
    public static String optionalText(JsonNode value, String path, List<FieldViolation> errors)
    {
        if (value == null || value.isNull()) return null;
        if (!value.isTextual()) { error(errors, path, "Expected text or null."); return null; }
        return value.asText().isBlank() ? null : value.asText().trim();
    }
}
