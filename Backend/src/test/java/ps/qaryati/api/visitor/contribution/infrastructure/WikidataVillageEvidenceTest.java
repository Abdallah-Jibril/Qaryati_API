package ps.qaryati.api.visitor.contribution.infrastructure;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ps.qaryati.api.visitor.contribution.application.VillageEvidenceProvider.Identity;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class WikidataVillageEvidenceTest {
    private static final String BATTIR = """
            {"entities":{"Q2915285":{"id":"Q2915285",
             "labels":{"ar":{"value":"بتير"},"en":{"value":"Battir"}},
             "aliases":{"en":[{"value":"Bittir"}]},
             "claims":{
               "P31":[{"mainsnak":{"datavalue":{"value":{"id":"Q3957"}}}}],
               "P131":[{"mainsnak":{"datavalue":{"value":{"id":"Q247037"}}}}],
               "P625":[{"mainsnak":{"datavalue":{"value":{"latitude":31.7247222,"longitude":35.1366667,
                 "globe":"http://www.wikidata.org/entity/Q2"}}}}],
               "P2044":[{"mainsnak":{"datavalue":{"value":{"amount":"+720","unit":"http://www.wikidata.org/entity/Q11573"}}}}],
               "P2046":[{"mainsnak":{"datavalue":{"value":{"amount":"+7.40","unit":"http://www.wikidata.org/entity/Q712226"}}}}],
               "P1082":[{"mainsnak":{"datavalue":{"value":{"amount":"+5000","unit":"1"}}},
                 "qualifiers":{"P585":[{"datavalue":{"value":{"precision":9,"time":"+2017-00-00T00:00:00Z"}}}]}}]
             }}}}
            """;
    private static final String GOVERNORATE = """
            {"entities":{"Q247037":{"id":"Q247037","labels":{
            "ar":{"value":"محافظة بيت لحم"},"en":{"value":"Bethlehem Governorate"}}}}}
            """;
    private static final Identity IDENTITY =
            new Identity("Q2915285", "بَتير", "Bittir", "بيت لحم", "Bethlehem", null, null);

    private HttpServer server;
    private WikidataClient client;
    private WikidataVillageEvidenceProvider provider;
    private final AtomicInteger requests = new AtomicInteger();
    private String village = BATTIR;
    private int status = 200;
    private volatile CountDownLatch holdResponse;
    private volatile String governorate = GOVERNORATE;
    private volatile boolean echoEntityId;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/w/api.php", exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                if (holdResponse != null) {
                    try {
                        holdResponse.await();
                    } catch (InterruptedException _) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
                String query = exchange.getRequestURI().getRawQuery();
                String payload = query.contains("ids=Q247037") ? governorate : village;
                if (echoEntityId) {
                    String id = query.split("ids=", 2)[1].split("&", 2)[0];
                    payload = "{\"entities\":{\"%s\":{\"id\":\"%s\"}}}".formatted(id, id);
                }
                byte[] body = payload.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Location", "/redirect-target");
                exchange.sendResponseHeaders(status, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.createContext("/redirect-target", exchange -> {
            requests.incrementAndGet();
            exchange.close();
        });
        server.start();
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/w/api.php");
        client = new WikidataClient(new JsonMapper(), uri);
        provider = new WikidataVillageEvidenceProvider(client);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void matchesNamesAliasesGovernorateAndSupportedUnits() {
        var evidence = provider.lookup(IDENTITY).orElseThrow();
        assertEquals("Q2915285", evidence.entityId());
        assertEquals("Q247037", evidence.governorateEntityId());
        assertEquals(new BigDecimal("31.724722"), evidence.latitude());
        assertEquals(new BigDecimal("35.136667"), evidence.longitude());
        assertEquals(new BigDecimal("720.00"), evidence.elevationMeters());
        assertEquals(new BigDecimal("7400.00"), evidence.landAreaDunams());
        assertEquals(5000L, evidence.population().value());
        assertEquals(2017, evidence.population().referenceYear());
        assertTrue(client.entity("Q2915285", true).isPresent());
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void rejectsWrongGovernorateOrDistantCoordinates() {
        var other = new Identity("Q2915285", "بتير", "Battir", "نابلس", "Nablus", null, null);
        assertTrue(provider.lookup(other).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void rejectsDistantVisitorCoordinates() {
        var distant = new Identity("Q2915285", "بتير", "Battir", "بيت لحم", "Bethlehem",
                new BigDecimal("32.2"), new BigDecimal("35.2"));
        assertTrue(provider.lookup(distant).isEmpty());
    }

    @Test
    void rejectsAmbiguousAdministrativeClaimsWithoutFetchingParents() {
        village = BATTIR.replace("{\"id\":\"Q247037\"}}}}]",
                "{\"id\":\"Q247037\"}}}},{\"mainsnak\":{\"datavalue\":{\"value\":{\"id\":\"Q2\"}}}}]");
        assertTrue(village.contains("\"id\":\"Q2\""));
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(1, requests.get());
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 429, 503})
    void providerErrorsAndRedirectsFallBackWithoutRetry(int code) {
        status = code;
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(1, requests.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Q1&redirects=yes", "https://127.0.0.1", "Q0003"})
    void unsafeIdentifiersNeverMakeAnHttpRequest(String identifier) {
        assertTrue(client.entity(identifier, true).isEmpty());
        assertEquals(0, requests.get());
    }

    @Test
    void oversizedBodyIsRejected() {
        village = " ".repeat(513 * 1024) + BATTIR;
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(1, requests.get());
    }

    @Test
    void malformedJsonIsRejected() {
        village = "{";
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(1, requests.get());
    }

    @Test
    void productionOriginIsPinnedToWikidataHttps() {
        assertEquals("https://www.wikidata.org/w/api.php", WikidataClient.WIKIDATA_API.toString());
    }

    @Test
    void blocksAnotherLookupWhileTheSlotIsHeldAndDuringCooldown() {
        assertTrue(client.startLookup());
        try {
            assertTrue(provider.lookup(IDENTITY).isEmpty());
        } finally {
            client.endLookup();
        }
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(0, requests.get());
    }

    @Test
    void stalledProviderFallsBackWithinTheRequestBudget() {
        holdResponse = new CountDownLatch(1);
        try {
            assertTimeout(Duration.ofSeconds(6), () -> assertTrue(provider.lookup(IDENTITY).isEmpty()));
        } finally {
            holdResponse.countDown();
        }
        assertEquals(1, requests.get());
    }

    @Test
    void rejectsNonSettlementBeforeLookingUpItsGovernorate() {
        village = BATTIR.replace("Q3957", "Q5");
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(1, requests.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"91", "\"31.72\""})
    void rejectsInvalidOrNonNumericEarthCoordinates(String latitude) {
        village = BATTIR.replace("31.7247222", latitude);
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void rejectsCoordinatesOnAnotherGlobe() {
        village = BATTIR.replace("/entity/Q2\"", "/entity/Q111\"");
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void omitsClaimsWithUnverifiedUnitsOrYear() {
        village = BATTIR.replace("Q11573", "Q828224").replace("Q712226", "Q25343")
                .replace("\"precision\":9", "\"precision\":8");
        var evidence = provider.lookup(IDENTITY).orElseThrow();
        assertAll(() -> assertNull(evidence.elevationMeters()),
                () -> assertNull(evidence.landAreaDunams()),
                () -> assertNull(evidence.population()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Q2", "", "Q2915285"})
    void rejectsMissingMismatchedOrTombstonedEntities(String returnedId) {
        village = switch (returnedId) {
            case "" -> "{\"entities\":{}}";
            case "Q2" -> "{\"entities\":{\"Q2915285\":{\"id\":\"Q2\"}}}";
            default -> "{\"entities\":{\"Q2915285\":{\"id\":\"Q2915285\",\"missing\":\"\"}}}";
        };
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(1, requests.get());
    }

    @Test
    void nullIdentifierDoesNotReachTheNetwork() {
        assertTrue(client.entity(null, true).isEmpty());
        assertEquals(0, requests.get());
    }

    @Test
    void cancellationPreservesInterruptAndRejectsEvidence() {
        Thread.currentThread().interrupt();
        try {
            assertTrue(provider.lookup(IDENTITY).isEmpty());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void refusedConnectionFailsClosed() {
        server.stop(0);
        assertTimeout(Duration.ofSeconds(6), () -> assertTrue(provider.lookup(IDENTITY).isEmpty()));
    }

    @ParameterizedTest
    @CsvSource({"غير مطابق,Bittir", "بتير,Battira", "ـ,Bittir"})
    void requiresBothNormalizedNames(String arabic, String english) {
        var identity = new Identity("Q2915285", arabic, english, "بيت لحم", "Bethlehem", null, null);
        assertTrue(provider.lookup(identity).isEmpty());
        assertEquals(1, requests.get());
    }

    @Test
    void rejectsMissingGovernorateEntity() {
        governorate = "{\"entities\":{}}";
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void oneMatchingGovernorateLanguageIsInsufficient() {
        governorate = GOVERNORATE.replace("Bethlehem Governorate", "Hebron Governorate");
        assertTrue(provider.lookup(IDENTITY).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void nearbyVisitorCoordinatesAndNormalizedNamesRetainIndependentEvidence() {
        var identity = new Identity("Q2915285", "بَـتِير", "  BÍTTIR  ", "بيت لحم", "BETHLEHEM",
                new BigDecimal("31.730000"), new BigDecimal("35.140000"));
        village = BATTIR.replace("http://www.wikidata.org", "https://www.wikidata.org");
        Instant before = Instant.now();
        var evidence = provider.lookup(identity).orElseThrow();
        assertEquals(new BigDecimal("31.724722"), evidence.latitude());
        assertEquals(new BigDecimal("35.136667"), evidence.longitude());
        assertEquals(new BigDecimal("7400.00"), evidence.landAreaDunams());
        assertFalse(evidence.retrievedAt().isBefore(before));
        assertEquals(2, requests.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "latitude-only", "different-longitude", "invalid-longitude"})
    void rejectsIncompleteOrInconsistentCoordinatePairs(String kind) {
        if ("missing".equals(kind)) village = BATTIR.replace("P625", "P9999");
        if ("invalid-longitude".equals(kind)) village = BATTIR.replace("35.1366667", "181");
        var identity = new Identity("Q2915285", "بتير", "Battir", "بيت لحم", "Bethlehem",
                new BigDecimal("31.724722"), "latitude-only".equals(kind) ? null : new BigDecimal("35.400000"));
        assertTrue(provider.lookup(identity).isEmpty());
        assertEquals(2, requests.get());
    }

    @Test
    void ignoresDeprecatedAndValuelessClaimsWhenCheckingGovernorate() {
        village = BATTIR.replace("\"P131\":[", """
                "P131":[
                {"rank":"deprecated","mainsnak":{"datavalue":{"value":{"id":"Q1"}}}},
                {"mainsnak":{"snaktype":"novalue"}},
                {"mainsnak":{"datavalue":{"value":{}}}},
                """);
        assertEquals("Q247037", provider.lookup(IDENTITY).orElseThrow().governorateEntityId());
        assertEquals(2, requests.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "-501", "+10001"})
    void omitsMalformedOrOutOfRangeElevation(String amount) {
        village = BATTIR.replace("+720", amount);
        var evidence = provider.lookup(IDENTITY).orElseThrow();
        assertNull(evidence.elevationMeters());
        assertEquals(new BigDecimal("7400.00"), evidence.landAreaDunams());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-2.00", "1000000000000"})
    void omitsZeroNegativeOrUnrepresentableArea(String amount) {
        village = BATTIR.replace("+7.40", amount);
        var evidence = provider.lookup(IDENTITY).orElseThrow();
        assertNull(evidence.landAreaDunams());
        assertEquals(new BigDecimal("720.00"), evidence.elevationMeters());
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing-claim", "missing-year", "bad-year", "low-year", "high-year",
            "wrong-unit", "fraction", "zero"})
    void leavesPopulationAbsentUnlessCountAndObservationYearAreValid(String kind) {
        village = switch (kind) {
            case "missing-claim" -> BATTIR.replace("P1082", "P9090");
            case "missing-year" -> BATTIR.replace("P585", "P9090");
            case "bad-year" -> BATTIR.replace("+2017-00", "2017");
            case "low-year" -> BATTIR.replace("+2017-", "+0999-");
            case "high-year" -> BATTIR.replace("+2017-", "+2201-");
            case "wrong-unit" -> BATTIR.replace("\"unit\":\"1\"", "\"unit\":\"Q1\"");
            case "fraction" -> BATTIR.replace("+5000", "+5000.5");
            default -> BATTIR.replace("+5000", "0");
        };
        var evidence = provider.lookup(IDENTITY).orElseThrow();
        assertNull(evidence.population());
        assertEquals("Q2915285", evidence.entityId());
    }

    @Test
    void cacheRetainsHitsAndEvictsWhenDistinctEntitiesExceedCapacity() {
        echoEntityId = true;
        assertTrue(client.entity("Q1", true).isPresent());
        assertTrue(client.entity("Q1", true).isPresent());
        assertEquals(1, requests.get());
        for (int id = 2; id <= 144; id++) {
            assertTrue(client.entity("Q" + id, true).isPresent());
        }
        assertEquals(144, requests.get());
        for (int id = 1; id <= 144 && requests.get() == 144; id++) {
            assertTrue(client.entity("Q" + id, true).isPresent());
        }
        assertEquals(145, requests.get());
    }
}
