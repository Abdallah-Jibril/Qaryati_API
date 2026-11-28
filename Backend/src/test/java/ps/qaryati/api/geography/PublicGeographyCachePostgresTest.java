package ps.qaryati.api.geography;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;

import java.util.Locale;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class PublicGeographyCachePostgresTest extends PostgresIntegrationTest
{
    private static final String GOVERNORATES = "/api/v1/geography/governorates";
    private static final String DETAILS = "/api/v1/geography/villages/{id}";
    private static final String TIMELINE = DETAILS + "/timeline";
    private static final String EVENTS = "$.events";
    private static final String EVENT_TITLE = EVENTS + "[0].title";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void refreshesGovernoratesAfterCommittedInsertsUpdatesAndDeletes() throws Exception
    {
        UUID id = UUID.randomUUID();
        String code = id.toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String originalName = "Test governorate " + code;
        String updatedName = "Updated governorate " + code;
        String namePath = "$[?(@.id == '%s')].englishName".formatted(id);

        mvc.perform(get(GOVERNORATES)).andExpect(status().isOk()).andExpect(jsonPath(namePath).isEmpty());
        jdbc.update("INSERT INTO governorates (id, code, english_name, arabic_name) VALUES (?, ?, ?, ?)",
                id, code, originalName, "محافظة " + code);
        try
        {
            mvc.perform(get(GOVERNORATES)).andExpect(jsonPath(namePath).value(contains(originalName)));
            jdbc.update("UPDATE governorates SET english_name = ? WHERE id = ?", updatedName, id);
            mvc.perform(get(GOVERNORATES)).andExpect(jsonPath(namePath).value(contains(updatedName)));
        }
        finally
        {
            jdbc.update("DELETE FROM governorates WHERE id = ?", id);
        }
        mvc.perform(get(GOVERNORATES)).andExpect(jsonPath(namePath).isEmpty());
    }

    @Test
    void refreshesPublishedVillageDetailsAndHistoryAfterCommittedChanges() throws Exception
    {
        UUID villageId = UUID.randomUUID();
        String overviewPath = "$.historicalOverview";
        String originalOverview = "Village overview";
        String updatedOverview = "Revised village overview";
        String originalTitle = "School opening";
        String updatedTitle = "First school opened";
        jdbc.update("""
                INSERT INTO villages (id, governorate_id, english_name, arabic_name, status, historical_overview)
                SELECT ?, id, ?, ?, 'PUBLISHED', ? FROM governorates ORDER BY code LIMIT 1
                """, villageId, "Village " + villageId, "قرية " + villageId, originalOverview);
        try
        {
            mvc.perform(get(DETAILS, villageId)).andExpect(jsonPath(overviewPath).value(originalOverview));
            jdbc.update("UPDATE villages SET historical_overview = ? WHERE id = ?", updatedOverview, villageId);
            mvc.perform(get(DETAILS, villageId)).andExpect(jsonPath(overviewPath).value(updatedOverview));

            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENTS).isEmpty());
            jdbc.update("""
                    INSERT INTO historical_events (village_id, title, description, start_year, date_precision)
                    VALUES (?, ?, 'The first school opened in the village', 1930, 'EXACT_YEAR')
                    """, villageId, originalTitle);
            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENT_TITLE).value(originalTitle));
            jdbc.update("UPDATE historical_events SET title = ? WHERE village_id = ?", updatedTitle, villageId);
            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENT_TITLE).value(updatedTitle));
            jdbc.update("DELETE FROM historical_events WHERE village_id = ?", villageId);
            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENTS).isEmpty());
        }
        finally
        {
            jdbc.update("DELETE FROM villages WHERE id = ?", villageId);
        }
    }
}
