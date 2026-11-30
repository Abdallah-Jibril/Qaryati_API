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

@Component
class WikidataVillageEvidenceProvider implements VillageEvidenceProvider {
    private static final Set<String> SETTLEMENT_TYPES = Set.of("Q532", "Q3957", "Q486972");
    private static final BigDecimal COORDINATE_TOLERANCE = new BigDecimal("0.025");
    private static final String DATA_VALUE = "datavalue";
    private static final String VALUE = "value";
    private final WikidataClient client;

    WikidataVillageEvidenceProvider(WikidataClient client) {
        this.client = client;
    }

    @Override
    public Optional<WikidataEvidence> lookup(Identity identity) {
        if (!client.startLookup()) return Optional.empty();
        try {
            return client.entity(identity.entityId(), true).flatMap(entity -> match(identity, entity));
        } finally {
            client.endLookup();
        }
    }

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

    private static boolean compatibleCoordinates(Identity identity, BigDecimal lat, BigDecimal lon) {
        return identity.latitude() == null || (identity.longitude() != null
                && identity.latitude().subtract(lat).abs().compareTo(COORDINATE_TOLERANCE) <= 0
                && identity.longitude().subtract(lon).abs().compareTo(COORDINATE_TOLERANCE) <= 0);
    }

    private static boolean matchesGovernorate(JsonNode entity, Identity identity) {
        String arabic = normalize(label(entity, "ar")).replaceFirst("^محافظ[هة] ", "");
        String english = normalize(label(entity, "en")).replaceFirst(" governorate$", "");
        return arabic.equals(normalize(identity.governorateArabicName()))
                && english.equals(normalize(identity.governorateEnglishName()));
    }

    private static boolean matchesName(JsonNode entity, String language, String name) {
        String normalized = normalize(name);
        if (normalized.isEmpty()) return false;
        if (normalized.equals(normalize(label(entity, language)))) return true;
        for (JsonNode alias : entity.path("aliases").path(language)) {
            if (normalized.equals(normalize(alias.path(VALUE).asText()))) return true;
        }
        return false;
    }

    private static String label(JsonNode entity, String language) {
        return entity.path("labels").path(language).path(VALUE).asText();
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT)
                .replaceAll("[\\p{M}ـ]", "").replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    private static List<String> itemIds(JsonNode entity, String property) {
        return values(entity, property).stream().map(node -> node.path("id").asText())
                .filter(id -> !id.isEmpty()).distinct().toList();
    }

    private static List<JsonNode> validClaims(JsonNode entity, String property) {
        List<JsonNode> claims = new ArrayList<>();
        for (JsonNode claim : entity.path("claims").path(property)) {
            if (!"deprecated".equals(claim.path("rank").asText())
                    && claim.path("mainsnak").path(DATA_VALUE).has(VALUE)) claims.add(claim);
        }
        return claims;
    }

    private static List<JsonNode> values(JsonNode entity, String property) {
        return validClaims(entity, property).stream().map(WikidataVillageEvidenceProvider::value).distinct().toList();
    }

    private static JsonNode value(JsonNode claim) {
        return claim.path("mainsnak").path(DATA_VALUE).path(VALUE);
    }

    private static Optional<JsonNode> uniqueValue(JsonNode entity, String property) {
        List<JsonNode> values = values(entity, property);
        return values.size() == 1 ? Optional.of(values.getFirst()) : Optional.empty();
    }

    private static boolean unit(JsonNode node, String field, String id) {
        String v = node.path(field).asText();
        return v.equals("http://www.wikidata.org/entity/" + id)
                || v.equals("https://www.wikidata.org/entity/" + id);
    }

    private static BigDecimal coordinate(JsonNode value, int limit) {
        if (!value.isNumber()) return null;
        double numeric = value.asDouble();
        return Double.isFinite(numeric) && Math.abs(numeric) <= limit
                ? BigDecimal.valueOf(numeric).setScale(6, RoundingMode.HALF_UP) : null;
    }

    private static Optional<BigDecimal> amount(JsonNode value) {
        String text = value.path("amount").asText();
        return text.matches("[+-]?\\d{1,18}(\\.\\d{1,8})?") ? Optional.of(new BigDecimal(text)) : Optional.empty();
    }

    private static BigDecimal elevation(JsonNode entity) {
        return uniqueValue(entity, "P2044").filter(value -> unit(value, "unit", "Q11573"))
                .flatMap(WikidataVillageEvidenceProvider::amount)
                .filter(value -> value.compareTo(BigDecimal.valueOf(-500)) >= 0
                        && value.compareTo(BigDecimal.valueOf(10000)) <= 0)
                .map(value -> value.setScale(2, RoundingMode.HALF_UP)).orElse(null);
    }

    private static BigDecimal landArea(JsonNode entity) {
        return uniqueValue(entity, "P2046").filter(value -> unit(value, "unit", "Q712226"))
                .flatMap(WikidataVillageEvidenceProvider::amount)
                .map(value -> value.movePointRight(3).setScale(2, RoundingMode.HALF_UP))
                .filter(value -> value.signum() > 0 && value.precision() <= 14).orElse(null);
    }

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
