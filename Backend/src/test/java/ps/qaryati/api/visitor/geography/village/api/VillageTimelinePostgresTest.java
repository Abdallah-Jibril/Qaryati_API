package ps.qaryati.api.visitor.geography.village.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.visitor.geography.village.infrastructure.HistoricalEventRepository;

import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class VillageTimelinePostgresTest extends PostgresIntegrationTest
{
    private static final String VILLAGES = "/api/v1/geography/villages/";
    private static final String ROUTE = VILLAGES + "{villageId}/timeline";
    private static final String PUBLISHED = "PUBLISHED";
    private static final String EXACT_YEAR = "EXACT_YEAR";
    private static final String ERROR_CODE = "$.errorCode";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @MockitoSpyBean private HistoricalEventRepository historicalEvents;
    private MockMvc mvc;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void returnsOnlyTheSelectedVillagesEventsInChronologicalOrderWithNavigation() throws Exception
    {
        UUID villageId = village(PUBLISHED);
        String rangeTitle = "Restoration project";
        event(villageId, UUID.fromString("00000000-0000-4000-8000-000000000003"), rangeTitle,
                2014, 2018, "YEAR_RANGE");
        event(villageId, UUID.fromString("00000000-0000-4000-8000-000000000002"), "First village clinic",
                2014, null, EXACT_YEAR);
        event(villageId, UUID.randomUUID(), "School established", 1930, null, "APPROXIMATE_YEAR");
        event(village(PUBLISHED), UUID.randomUUID(), "Another village's event", 1920, null, EXACT_YEAR);

        mvc.perform(get(ROUTE, villageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.villageId").value(villageId.toString()))
                .andExpect(jsonPath("$.events.length()").value(3))
                .andExpect(jsonPath("$.events[0].title").value("School established"))
                .andExpect(jsonPath("$.events[0].startYear").value(1930))
                .andExpect(jsonPath("$.events[0].datePrecision").value("APPROXIMATE_YEAR"))
                .andExpect(jsonPath("$.events[1].title").value("First village clinic"))
                .andExpect(jsonPath("$.events[1].endYear").isEmpty())
                .andExpect(jsonPath("$.events[2].title").value(rangeTitle))
                .andExpect(jsonPath("$.events[2].description").value("Historical event recorded for the village."))
                .andExpect(jsonPath("$.events[2].endYear").value(2018))
                .andExpect(jsonPath("$.events[2].datePrecision").value("YEAR_RANGE"))
                .andExpect(jsonPath("$.events[2].notes").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value(VILLAGES + villageId + "/timeline"))
                .andExpect(jsonPath("$._links.self.method").value("GET"))
                .andExpect(jsonPath("$._links.village.href").value(VILLAGES + villageId))
                .andExpect(jsonPath("$._links.village.method").value("GET"));

        mvc.perform(get(ROUTE, villageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events.length()").value(3));
        verify(historicalEvents).findAllByVillageIdOrderByStartYearAscIdAsc(villageId);
    }

    @Test
    void returnsAnEmptyTimelineForAPublishedVillageWithoutEvents() throws Exception
    {
        UUID villageId = village(PUBLISHED);

        mvc.perform(get(ROUTE, villageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events").isEmpty())
                .andExpect(jsonPath("$.villageId").value(villageId.toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "ARCHIVED"})
    void hidesEventsForUnpublishedVillages(String state) throws Exception
    {
        UUID villageId = village(state);
        event(villageId, UUID.randomUUID(), "Unpublished event", 1990, null, EXACT_YEAR);

        mvc.perform(get(ROUTE, villageId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-RES-001"))
                .andExpect(jsonPath("$.events").doesNotExist());
    }

    @Test
    void returnsNotFoundForAMissingVillage() throws Exception
    {
        mvc.perform(get(ROUTE, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-RES-001"));
    }

    @Test
    void rejectsAMalformedVillageId() throws Exception
    {
        mvc.perform(get(ROUTE, "invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    private UUID village(String state)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO villages (id, governorate_id, arabic_name, english_name, status)
                SELECT ?, id, ?, ?, ? FROM governorates ORDER BY id LIMIT 1
                """, id, "قرية " + id, "Village " + id, state);
        return id;
    }

    private void event(UUID villageId, UUID id, String title, int startYear, Integer endYear, String precision)
    {
        jdbc.update("""
                INSERT INTO historical_events (id, village_id, title, description, start_year, end_year, date_precision, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, villageId, title, "Historical event recorded for the village.",
                startYear, endYear, precision, "Internal note");
    }
}
