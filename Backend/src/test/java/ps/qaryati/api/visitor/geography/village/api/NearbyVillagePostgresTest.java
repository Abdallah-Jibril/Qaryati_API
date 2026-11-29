package ps.qaryati.api.visitor.geography.village.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class NearbyVillagePostgresTest extends PostgresIntegrationTest
{
    private static final String VILLAGES = "/api/v1/geography/villages";
    private static final String NEARBY = VILLAGES + "/nearby";
    private static final String ORIGIN = "?latitude=0&longitude=0";
    private static final String PUBLISHED = "PUBLISHED";
    private static final String CONTENT = "$.content";
    private static final String TOTAL = "$.totalElements";
    private static final String NEXT = "$._links.next";
    private static final String PREV = "$._links.prev";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;

    private MockMvc mvc;
    private UUID governorateId;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class))
                .build();
        governorateId = jdbc.queryForObject("SELECT id FROM governorates ORDER BY id LIMIT 1", UUID.class);
    }

    @Test
    void returnsPublishedVillagesInDistanceOrderAndLinksToTheNextPage() throws Exception
    {
        UUID farther = village("Farther", "0", "0.02", PUBLISHED);
        UUID nearest = village("Nearest", "0", "0.01", PUBLISHED);
        village("Outside circle", "0.04", "0.04", PUBLISHED);
        village("Missing location", null, null, PUBLISHED);
        village("Unpublished", "0", "0.001", "DRAFT");
        village("Archived", "0", "0.002", "ARCHIVED");

        String result = mvc.perform(get(NEARBY + ORIGIN + "&radiusKm=5&size=1"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath(TOTAL).value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].id").value(nearest.toString()))
                .andExpect(jsonPath("$.content[0].distanceKm").value(1.112))
                .andExpect(jsonPath("$.content[0]._links.self.href").value(VILLAGES + "/" + nearest))
                .andExpect(jsonPath(PREV).doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String next = json.readTree(result).required("_links").required("next").required("href").asString();
        mvc.perform(get(URI.create(next)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content[0].id").value(farther.toString()))
                .andExpect(jsonPath(PREV + ".href").value(NEARBY + ORIGIN + "&radiusKm=5&page=0&size=1"))
                .andExpect(jsonPath(NEXT).doesNotExist());
    }

    @Test
    void usesDefaultRadiusAndFindsVillagesAcrossTheDateLine() throws Exception
    {
        UUID across = village("Across date line", "0", "-179.99", PUBLISHED);
        village("Past the default radius", "0", "-179.8", PUBLISHED);

        mvc.perform(get(NEARBY + "?latitude=0&longitude=180"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.content[0].id").value(across.toString()));
    }

    @Test
    void centersOnThePublishedVillageAndExcludesItFromTheResults() throws Exception
    {
        UUID origin = village("Origin", "0", "0", PUBLISHED);
        UUID nearest = village("First neighbor", "0", "0.01", PUBLISHED);
        UUID farther = village("Second neighbor", "0", "0.02", PUBLISHED);
        village("Past the radius", "0", "0.1", PUBLISHED);
        String filter = "?villageId=" + origin + "&radiusKm=5";

        String result = mvc.perform(get(NEARBY + filter + "&size=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(2))
                .andExpect(jsonPath("$.content[0].id").value(nearest.toString()))
                .andExpect(jsonPath("$.content[0].distanceKm").value(1.112))
                .andExpect(jsonPath("$._links.self.href").value(NEARBY + filter + "&page=0&size=1"))
                .andReturn().getResponse().getContentAsString();

        String next = json.readTree(result).required("_links").required("next").required("href").asString();
        mvc.perform(get(URI.create(next)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content[0].id").value(farther.toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "ARCHIVED"})
    void cannotSearchFromAnUnpublishedVillage(String state) throws Exception
    {
        UUID id = village("Private location", "0", "0", state);
        mvc.perform(get(NEARBY).param("villageId", id.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("QRY-RES-001"));
    }

    @Test
    void distinguishesAMissingVillageFromAPublishedVillageWithoutCoordinates() throws Exception
    {
        mvc.perform(get(NEARBY).param("villageId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
        UUID id = village("No coordinates", null, null, PUBLISHED);
        mvc.perform(get(NEARBY).param("villageId", id.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("QRY-VIL-004"));
    }

    @Test
    void returnsEmptyResultsForNoMatchesAndForPagesBeyondTheResults() throws Exception
    {
        mvc.perform(get(NEARBY + ORIGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath(CONTENT).isEmpty())
                .andExpect(jsonPath(TOTAL).value(0));

        village("Only village", "0", "0.01", PUBLISHED);
        mvc.perform(get(NEARBY + ORIGIN + "&page=2147483647&size=100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(CONTENT).isEmpty())
                .andExpect(jsonPath(TOTAL).value(1))
                .andExpect(jsonPath(NEXT).doesNotExist());
    }

    @Test
    void linksFromPublishedDetailsWhenCoordinatesAreAvailable() throws Exception
    {
        UUID located = village("Located", "0", "0.01", PUBLISHED);
        UUID unlocated = village("Unlocated", null, null, PUBLISHED);
        mvc.perform(get(VILLAGES + "/{id}", located))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.nearby.href")
                        .value(NEARBY + "?villageId=" + located + "&radiusKm=10&page=0&size=10"));
        mvc.perform(get(VILLAGES + "/{id}", unlocated))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.nearby").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "?radiusKm=5", "?latitude=91&longitude=0", "?latitude=0&longitude=-181",
            "?latitude=NaN&longitude=0", "?latitude=0&longitude=0&radiusKm=0",
            "?latitude=0&longitude=0&radiusKm=101", "?latitude=0&longitude=0&page=-1",
            "?latitude=0&longitude=0&size=0", "?latitude=0&longitude=0&size=101", "?villageId=invalid-id"
    })
    void returnsValidationProblemForInvalidParameters(String query) throws Exception
    {
        mvc.perform(get(NEARBY + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "?longitude=0", "?latitude=0",
            "?villageId=1ba71a14-d0b4-4a5c-afdc-132f0b339a67&latitude=0",
            "?villageId=1ba71a14-d0b4-4a5c-afdc-132f0b339a67&longitude=0",
            "?villageId=1ba71a14-d0b4-4a5c-afdc-132f0b339a67&latitude=0&longitude=0"
    })
    void requiresExactlyOneCompleteSearchCenter(String query) throws Exception
    {
        mvc.perform(get(NEARBY + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("searchCenterValid"));
    }

    private UUID village(String englishName, String latitude, String longitude, String state)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO villages (id, governorate_id, arabic_name, english_name, latitude, longitude, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, governorateId, "قرية " + id, englishName,
                latitude == null ? null : new BigDecimal(latitude), longitude == null ? null : new BigDecimal(longitude), state);
        return id;
    }
}
