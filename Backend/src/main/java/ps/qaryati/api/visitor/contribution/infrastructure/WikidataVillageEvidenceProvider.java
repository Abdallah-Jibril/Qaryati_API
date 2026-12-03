package ps.qaryati.api.visitor.contribution.infrastructure;

import org.springframework.stereotype.Component;
import ps.qaryati.api.visitor.contribution.application.VillageEvidenceProvider;
import ps.qaryati.api.visitor.contribution.domain.VillageProposal;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Matches a Wikidata village to the visitor's identity and normalizes usable claims. */
@Component
class WikidataVillageEvidenceProvider implements VillageEvidenceProvider {
    private static final Set<String> SETTLEMENT_TYPES = Set.of("Q532", "Q3957", "Q486972");
    private static final BigDecimal COORDINATE_TOLERANCE = new BigDecimal("0.025");
    private static final String DATA_VALUE = "datavalue";
    private static final String VALUE = "value";
    private final WikidataClient client;

    /** Uses the Wikidata client for entity and governorate lookups. */
    WikidataVillageEvidenceProvider(WikidataClient client) {
        this.client = client;
    }

    /** Returns matched evidence when a lookup slot is available. */
    @Override
    public Optional<WikidataEvidence> lookup(Identity identity) {
        if (!client.startLookup()) return Optional.empty();
        try {
            return client.entity(identity.entityId(), true).flatMap(entity -> match(identity, entity));
        } finally {
            client.endLookup();
        }
    }

    /** Requires a matching settlement type, names, governorate, and a single usable Earth coordinate claim. */
    private Optional<WikidataEvidence> match(Identity identity, JsonNode entity) {
        if (itemIds(entity, "P31").stream().noneMatch(SETTLEMENT_TYPES::contains)
                || !matchesName(entity, "ar", identity.arabicName())
                || !matchesName(entity, "en", identity.englishName())) return Optional.empty();

        List<String> governorates = itemIds(entity, "P131");
        if (governorates.size() != 1) return Optional.empty();
        String governorate = governorates.getFirst();
        var area = client.entity(governorate, false);
        if (area.isEmpty() || !matchesGovernorate(area.get(), identity)) return Optional.empty();

        JsonNode coordinates = uniqueValue(entity, "P625").orElse(null);
        if (coordinates == null || !unit(coordinates, "globe", "Q2")) return Optional.empty();
        BigDecimal latitude = coordinate(coordinates.path("latitude"), 90);
        BigDecimal longitude = coordinate(coordinates.path("longitude"), 180);
        if (latitude == null || longitude == null || !compatibleCoordinates(identity, latitude, longitude)) {
            return Optional.empty();
        }
        return Optional.of(new WikidataEvidence(identity.entityId(), governorate, Instant.now(), latitude, longitude,
                elevation(entity), landArea(entity), population(entity)));
    }

    /** Accepts omitted coordinates or a supplied pair within the matching tolerance. */
    private static boolean compatibleCoordinates(Identity identity, BigDecimal lat, BigDecimal lon) {
        return identity.latitude() == null || (identity.longitude() != null
                && identity.latitude().subtract(lat).abs().compareTo(COORDINATE_TOLERANCE) <= 0
                && identity.longitude().subtract(lon).abs().compareTo(COORDINATE_TOLERANCE) <= 0);
    }

    /** Compares the direct administrative parent to the local governorate in both languages. */
    private static boolean matchesGovernorate(JsonNode entity, Identity identity) {
        String arabic = normalize(label(entity, "ar")).replaceFirst("^محافظ[هة] ", "");
        String english = normalize(label(entity, "en")).replaceFirst(" governorate$", "");
        return arabic.equals(normalize(identity.governorateArabicName()))
                && english.equals(normalize(identity.governorateEnglishName()));
    }

    /** Matches the submitted name against the entity's label and aliases in one language. */
    private static boolean matchesName(JsonNode entity, String language, String name) {
        String normalized = normalize(name);
        if (normalized.isEmpty()) return false;
        if (normalized.equals(normalize(label(entity, language)))) return true;
        for (JsonNode alias : entity.path("aliases").path(language)) {
            if (normalized.equals(normalize(alias.path(VALUE).asText()))) return true;
        }
        return false;
    }

    /** Reads the entity label for one language. */
    private static String label(JsonNode entity, String language) {
        return entity.path("labels").path(language).path(VALUE).asText();
    }

    /** Normalizes Unicode spelling, diacritics, case, and punctuation for comparisons. */
    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT)
                .replaceAll("[\\p{M}ـ]", "").replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    /** Collects distinct Wikidata item identifiers for a property. */
    private static List<String> itemIds(JsonNode entity, String property) {
        return values(entity, property).stream().map(node -> node.path("id").asText())
                .filter(id -> !id.isEmpty()).distinct().toList();
    }

    /** Selects claims with a value and excludes deprecated claims. */
    private static List<JsonNode> validClaims(JsonNode entity, String property) {
        List<JsonNode> claims = new ArrayList<>();
        for (JsonNode claim : entity.path("claims").path(property)) {
            if (!"deprecated".equals(claim.path("rank").asText())
                    && claim.path("mainsnak").path(DATA_VALUE).has(VALUE)) claims.add(claim);
        }
        return claims;
    }

    /** Collects distinct values from usable claims for the property. */
    private static List<JsonNode> values(JsonNode entity, String property) {
        return validClaims(entity, property).stream().map(WikidataVillageEvidenceProvider::value).distinct().toList();
    }

    /** Reads the data value held by a Wikidata claim. */
    private static JsonNode value(JsonNode claim) {
        return claim.path("mainsnak").path(DATA_VALUE).path(VALUE);
    }

    /** Returns a property value only when the usable claims agree. */
    private static Optional<JsonNode> uniqueValue(JsonNode entity, String property) {
        List<JsonNode> values = values(entity, property);
        return values.size() == 1 ? Optional.of(values.getFirst()) : Optional.empty();
    }

    /** Checks whether the field references the expected Wikidata unit or globe. */
    private static boolean unit(JsonNode node, String field, String id) {
        String v = node.path(field).asText();
        return v.equals("http://www.wikidata.org/entity/" + id)
                || v.equals("https://www.wikidata.org/entity/" + id);
    }

    /** Validates and rounds a coordinate to six decimal places. */
    private static BigDecimal coordinate(JsonNode value, int limit) {
        if (!value.isNumber()) return null;
        double numeric = value.asDouble();
        return Double.isFinite(numeric) && Math.abs(numeric) <= limit
                ? BigDecimal.valueOf(numeric).setScale(6, RoundingMode.HALF_UP) : null;
    }

    /** Parses the bounded decimal representation of a Wikidata quantity. */
    private static Optional<BigDecimal> amount(JsonNode value) {
        String text = value.path("amount").asText();
        return text.matches("[+-]?\\d{1,18}(\\.\\d{1,8})?") ? Optional.of(new BigDecimal(text)) : Optional.empty();
    }

    /** Reads an elevation in metres within the allowed range. */
    private static BigDecimal elevation(JsonNode entity) {
        return uniqueValue(entity, "P2044").filter(value -> unit(value, "unit", "Q11573"))
                .flatMap(WikidataVillageEvidenceProvider::amount)
                .filter(value -> value.compareTo(BigDecimal.valueOf(-500)) >= 0
                        && value.compareTo(BigDecimal.valueOf(10000)) <= 0)
                .map(value -> value.setScale(2, RoundingMode.HALF_UP)).orElse(null);
    }

    /** Converts a valid area in square kilometres to dunams. */
    private static BigDecimal landArea(JsonNode entity) {
        return uniqueValue(entity, "P2046").filter(value -> unit(value, "unit", "Q712226"))
                .flatMap(WikidataVillageEvidenceProvider::amount)
                .map(value -> value.movePointRight(3).setScale(2, RoundingMode.HALF_UP))
                .filter(value -> value.signum() > 0 && value.precision() <= 14).orElse(null);
    }

    /** Reads a population count only when one usable claim has one dated observation. */
    private static VillageProposal.Population population(JsonNode entity) {
        List<JsonNode> claims = validClaims(entity, "P1082");
        if (claims.size() != 1) return null;
        JsonNode claim = claims.getFirst();
        JsonNode dates = claim.path("qualifiers").path("P585");
        if (dates.size() != 1) return null;
        JsonNode date = dates.path(0).path(DATA_VALUE).path(VALUE);
        String time = date.path("time").asText();
        JsonNode value = value(claim);
        String count = value.path("amount").asText();
        if (date.path("precision").asInt(0) < 9 || !time.matches("\\+\\d{4}-.*")
                || !"1".equals(value.path("unit").asText()) || !count.matches("\\+?\\d{1,18}")) return null;
        int year = Integer.parseInt(time.substring(1, 5));
        long residents = Long.parseLong(count);
        return year >= 1000 && year <= 2200 && residents > 0 ? new VillageProposal.Population(residents, year) : null;
    }
}
